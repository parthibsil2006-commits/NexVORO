package com.example.data.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.TimeUnit

data class ServerPingStatus(
    val checked: Boolean = false,
    val online: Boolean = false,
    val playersOnline: Int = 0,
    val playersMax: Int = 0,
    val versionName: String = "",
    val motd: String = "",
    val latencyMs: Long = -1L,
    val faviconBase64: String? = null,
    val verificationSource: String = "Unchecked", // Direct TCP SLP | mcsrvstat.us API | Unreachable
    val errorMessage: String? = null,
    val checkedAtEpochMs: Long = 0L
)

/**
 * Real Minecraft: Java Edition Server List Ping (SLP) TCP client implementing VarInt-framed
 * Handshake (0x00), Status Request (0x00), and Ping (0x01) packets, plus a real Minecraft
 * Source RCON TCP client for live remote server console administration.
 */
class MinecraftServerPinger {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    suspend fun pingJavaServer(host: String, port: Int = 25565): ServerPingStatus = withContext(Dispatchers.IO) {
        val cleanHost = host.trim()
        if (cleanHost.isBlank()) {
            return@withContext ServerPingStatus(
                checked = true,
                online = false,
                verificationSource = "Invalid Address",
                errorMessage = "Server address is empty",
                checkedAtEpochMs = System.currentTimeMillis()
            )
        }

        // Primary: Direct Minecraft Java TCP Server List Ping (SLP)
        val directResult = runCatching { directTcpSlpPing(cleanHost, port) }.getOrNull()
        if (directResult != null && directResult.online) {
            return@withContext directResult
        }

        // Secondary fallback: Official mcsrvstat.us v3 real-time status API (handles SRV DNS records & strict mobile NAT)
        val apiResult = runCatching { queryMcSrvStatApi(cleanHost, port) }.getOrNull()
        if (apiResult != null) {
            return@withContext apiResult
        }

        ServerPingStatus(
            checked = true,
            online = false,
            verificationSource = "Unreachable",
            errorMessage = directResult?.errorMessage ?: "Server did not respond to TCP SLP or status lookup.",
            checkedAtEpochMs = System.currentTimeMillis()
        )
    }

    private fun directTcpSlpPing(host: String, port: Int): ServerPingStatus {
        val startConnect = System.currentTimeMillis()
        Socket().use { socket ->
            socket.soTimeout = 4500
            socket.connect(InetSocketAddress(host, port), 4500)
            val out = DataOutputStream(socket.getOutputStream())
            val input = DataInputStream(socket.getInputStream())

            // 1. Handshake packet (Packet ID 0x00, Protocol 767, host, port, next state = 1 Status)
            val handshakeBuf = ByteArrayOutputStream()
            val handshakeData = DataOutputStream(handshakeBuf)
            writeVarInt(handshakeData, 0x00)
            writeVarInt(handshakeData, 767)
            val hostBytes = host.toByteArray(Charsets.UTF_8)
            writeVarInt(handshakeData, hostBytes.size)
            handshakeData.write(hostBytes)
            handshakeData.writeShort(port)
            writeVarInt(handshakeData, 1)

            val handshakeBytes = handshakeBuf.toByteArray()
            writeVarInt(out, handshakeBytes.size)
            out.write(handshakeBytes)

            // 2. Status Request packet (length 1, packet ID 0x00)
            writeVarInt(out, 1)
            writeVarInt(out, 0x00)
            out.flush()

            // 3. Read Status Response packet
            readVarInt(input) // total packet length
            val packetId = readVarInt(input)
            if (packetId != 0x00) {
                throw IllegalStateException("Unexpected SLP packet ID: $packetId")
            }
            val jsonLength = readVarInt(input)
            if (jsonLength <= 0 || jsonLength > 256_000) {
                throw IllegalStateException("Invalid SLP JSON payload length: $jsonLength")
            }
            val jsonBytes = ByteArray(jsonLength)
            input.readFully(jsonBytes)
            val statusJson = JSONObject(String(jsonBytes, Charsets.UTF_8))

            // 4. Send Ping packet (0x01 + 8-byte payload) to measure authentic RTT latency
            val pingStart = System.currentTimeMillis()
            val latencyMs = runCatching {
                val pingBuf = ByteArrayOutputStream()
                val pingData = DataOutputStream(pingBuf)
                writeVarInt(pingData, 0x01)
                pingData.writeLong(pingStart)
                val pb = pingBuf.toByteArray()
                writeVarInt(out, pb.size)
                out.write(pb)
                out.flush()

                readVarInt(input) // len
                val pongId = readVarInt(input)
                if (pongId == 0x01) {
                    input.readLong()
                    System.currentTimeMillis() - pingStart
                } else {
                    System.currentTimeMillis() - startConnect
                }
            }.getOrDefault(System.currentTimeMillis() - startConnect)

            val versionObj = statusJson.optJSONObject("version")
            val playersObj = statusJson.optJSONObject("players")
            val motd = extractMotd(statusJson.opt("description"))
            val favicon = statusJson.optString("favicon").takeIf { it.startsWith("data:image/") }

            return ServerPingStatus(
                checked = true,
                online = true,
                playersOnline = playersObj?.optInt("online", 0) ?: 0,
                playersMax = playersObj?.optInt("max", 0) ?: 0,
                versionName = versionObj?.optString("name", "Java").orEmpty(),
                motd = motd,
                latencyMs = latencyMs.coerceAtLeast(1L),
                faviconBase64 = favicon,
                verificationSource = "Direct TCP SLP",
                checkedAtEpochMs = System.currentTimeMillis()
            )
        }
    }

    private fun queryMcSrvStatApi(host: String, port: Int): ServerPingStatus {
        val target = if (port == 25565) host else "$host:$port"
        val start = System.currentTimeMillis()
        val req = Request.Builder()
            .url("https://api.mcsrvstat.us/3/$target")
            .header("User-Agent", "NexvoroLauncher/1.0 (Android)")
            .get()
            .build()
        httpClient.newCall(req).execute().use { resp ->
            val elapsed = System.currentTimeMillis() - start
            if (!resp.isSuccessful) {
                return ServerPingStatus(
                    checked = true,
                    online = false,
                    verificationSource = "mcsrvstat.us API",
                    errorMessage = "Status check failed (HTTP ${resp.code})",
                    checkedAtEpochMs = System.currentTimeMillis()
                )
            }
            val json = JSONObject(resp.body?.string().orEmpty())
            val isOnline = json.optBoolean("online", false)
            if (!isOnline) {
                return ServerPingStatus(
                    checked = true,
                    online = false,
                    verificationSource = "mcsrvstat.us API",
                    errorMessage = "Server reported offline",
                    checkedAtEpochMs = System.currentTimeMillis()
                )
            }
            val players = json.optJSONObject("players")
            val motdClean = json.optJSONObject("motd")?.optJSONArray("clean")
            val motdText = buildString {
                if (motdClean != null) {
                    for (i in 0 until motdClean.length()) {
                        if (i > 0) append(" ")
                        append(motdClean.optString(i).trim())
                    }
                }
            }.trim()
            val icon = json.optString("icon").takeIf { it.startsWith("data:image/") }
            return ServerPingStatus(
                checked = true,
                online = true,
                playersOnline = players?.optInt("online", 0) ?: 0,
                playersMax = players?.optInt("max", 0) ?: 0,
                versionName = json.optString("version", "Java"),
                motd = motdText.ifBlank { "Minecraft Java Server" },
                latencyMs = elapsed,
                faviconBase64 = icon,
                verificationSource = "mcsrvstat.us API",
                checkedAtEpochMs = System.currentTimeMillis()
            )
        }
    }

    private fun extractMotd(desc: Any?): String {
        val raw = when (desc) {
            is String -> desc
            is JSONObject -> {
                val sb = StringBuilder(desc.optString("text", ""))
                val extra = desc.optJSONArray("extra")
                if (extra != null) {
                    for (i in 0 until extra.length()) {
                        val item = extra.opt(i)
                        if (item is JSONObject) sb.append(item.optString("text", ""))
                        else if (item is String) sb.append(item)
                    }
                }
                sb.toString()
            }
            else -> ""
        }
        return raw.replace(Regex("§[0-9a-fk-orA-FK-OR]"), "").replace(Regex("\\s+"), " ").trim()
            .ifBlank { "Minecraft Java Server" }
    }

    private fun writeVarInt(out: DataOutputStream, value: Int) {
        var v = value
        while (true) {
            if ((v and 0x7F.inv()) == 0) {
                out.writeByte(v)
                return
            }
            out.writeByte((v and 0x7F) or 0x80)
            v = v ushr 7
        }
    }

    private fun readVarInt(input: DataInputStream): Int {
        var numRead = 0
        var result = 0
        var read: Int
        do {
            read = input.readUnsignedByte()
            val value = read and 0x7F
            result = result or (value shl (7 * numRead))
            numRead++
            if (numRead > 5) throw IllegalStateException("VarInt is too big")
        } while ((read and 0x80) != 0)
        return result
    }

    /**
     * Authentic Minecraft Source RCON binary protocol command executor.
     * Connects to a real Paper/Purpur/Fabric server with enable-rcon=true, authenticates (Type 3),
     * sends the command (Type 2), and returns the live server console output.
     */
    suspend fun executeRconCommand(
        host: String,
        port: Int,
        password: String,
        command: String
    ): Result<String> = withContext(Dispatchers.IO) {
        if (host.isBlank() || password.isBlank() || command.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Host, RCON password, and command are required."))
        }
        try {
            Socket().use { socket ->
                socket.soTimeout = 5000
                socket.connect(InetSocketAddress(host.trim(), port), 5000)
                val out = DataOutputStream(socket.getOutputStream())
                val input = DataInputStream(socket.getInputStream())

                // 1. Authenticate (Type 3)
                sendRconPacket(out, requestId = 101, type = 3, payload = password)
                val (authId, _, _) = readRconPacket(input)
                if (authId == -1) {
                    return@withContext Result.failure(SecurityException("RCON authentication rejected: invalid password."))
                }

                // 2. Execute Command (Type 2)
                sendRconPacket(out, requestId = 102, type = 2, payload = command.trim())
                val (_, _, responseText) = readRconPacket(input)
                val clean = responseText.replace(Regex("§[0-9a-fk-orA-FK-OR]"), "").trim()
                Result.success(clean.ifBlank { "(Command executed with empty output)" })
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun sendRconPacket(out: DataOutputStream, requestId: Int, type: Int, payload: String) {
        val payloadBytes = payload.toByteArray(Charsets.UTF_8)
        val bodyLength = 4 + 4 + payloadBytes.size + 2
        val buffer = ByteBuffer.allocate(4 + bodyLength).order(ByteOrder.LITTLE_ENDIAN)
        buffer.putInt(bodyLength)
        buffer.putInt(requestId)
        buffer.putInt(type)
        buffer.put(payloadBytes)
        buffer.put(0)
        buffer.put(0)
        out.write(buffer.array())
        out.flush()
    }

    private fun readRconPacket(input: DataInputStream): Triple<Int, Int, String> {
        val lenBytes = ByteArray(4)
        input.readFully(lenBytes)
        val length = ByteBuffer.wrap(lenBytes).order(ByteOrder.LITTLE_ENDIAN).int
        if (length < 10 || length > 65536) {
            throw IllegalStateException("Invalid RCON packet length: $length")
        }
        val body = ByteArray(length)
        input.readFully(body)
        val bb = ByteBuffer.wrap(body).order(ByteOrder.LITTLE_ENDIAN)
        val requestId = bb.int
        val type = bb.int
        val payloadLen = (length - 10).coerceAtLeast(0)
        val payloadBytes = ByteArray(payloadLen)
        bb.get(payloadBytes)
        return Triple(requestId, type, String(payloadBytes, Charsets.UTF_8))
    }
}
