package com.example.data.device

import android.app.ActivityManager
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Debug
import android.os.StatFs
import android.provider.OpenableColumns
import com.example.data.model.LauncherProfile
import com.example.data.model.SavedServer
import org.json.JSONArray
import org.json.JSONObject
import java.util.zip.ZipInputStream

data class DeviceTelemetry(
    val totalRamMb: Long,
    val availableRamMb: Long,
    val usedRamMb: Long,
    val appHeapMb: Long,
    val cpuCores: Int,
    val abiArchitecture: String,
    val totalStorageGb: Float,
    val freeStorageGb: Float,
    val androidVersion: String,
    val safeMaxLauncherRamMb: Long
)

data class ImportedPackEntry(
    val id: String,
    val fileName: String,
    val packType: String, // MOD | RESOURCE_PACK | SHADER_PACK
    val detectedLoader: String, // FABRIC | FORGE | NEOFORGE | PACK | SHADER | UNKNOWN
    val displayName: String,
    val detectedVersion: String,
    val targetMinecraftRange: String,
    val sizeKb: Long,
    val compatibilityWarning: String?
)

/**
 * Collects real Android device memory, CPU, and storage metrics via system APIs,
 * inspects imported mod/resource/shader archives via zero-permission SAF streams,
 * and serializes/deserializes launcher configuration backups.
 */
class DeviceTelemetryAndPackInspector(private val context: Context) {

    fun readRealTelemetry(): DeviceTelemetry {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)

        val totalRamMb = (memInfo.totalMem / (1024L * 1024L)).coerceAtLeast(1024L)
        val availRamMb = (memInfo.availMem / (1024L * 1024L)).coerceAtLeast(0L)
        val usedRamMb = (totalRamMb - availRamMb).coerceAtLeast(0L)
        val nativeHeapMb = Debug.getNativeHeapAllocatedSize() / (1024L * 1024L)

        val statFs = StatFs(context.filesDir.path)
        val totalStorageGb = (statFs.blockCountLong * statFs.blockSizeLong) / (1024f * 1024f * 1024f)
        val freeStorageGb = (statFs.availableBlocksLong * statFs.blockSizeLong) / (1024f * 1024f * 1024f)

        // Cap recommended launcher RAM to 55% of real physical RAM so Android OOM killer won't crash the app
        val safeCap = ((totalRamMb * 0.55).toLong() / 256L * 256L).coerceIn(1024L, 8192L)

        return DeviceTelemetry(
            totalRamMb = totalRamMb,
            availableRamMb = availRamMb,
            usedRamMb = usedRamMb,
            appHeapMb = nativeHeapMb,
            cpuCores = Runtime.getRuntime().availableProcessors(),
            abiArchitecture = Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64-v8a",
            totalStorageGb = totalStorageGb,
            freeStorageGb = freeStorageGb,
            androidVersion = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            safeMaxLauncherRamMb = safeCap
        )
    }

    fun inspectImportedArchive(
        uri: Uri,
        requestedPackType: String,
        activeProfile: LauncherProfile?
    ): Result<ImportedPackEntry> {
        return try {
            var fileName = "imported_pack.zip"
            var sizeBytes = 0L
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) fileName = cursor.getString(nameIdx) ?: fileName
                    if (sizeIdx >= 0) sizeBytes = cursor.getLong(sizeIdx)
                }
            }

            var detectedLoader = when (requestedPackType) {
                "RESOURCE_PACK" -> "PACK"
                "SHADER_PACK" -> "SHADER"
                else -> "UNKNOWN"
            }
            var displayName = fileName.substringBeforeLast(".")
            var detectedVersion = "Unknown"
            var targetMcRange = "Unspecified"
            var hasShadersDir = false
            var hasPackMcmeta = false

            context.contentResolver.openInputStream(uri)?.use { stream ->
                ZipInputStream(stream).use { zis ->
                    var entry = zis.nextEntry
                    var scannedEntries = 0
                    while (entry != null && scannedEntries < 300) {
                        scannedEntries++
                        val name = entry.name
                        when {
                            name == "fabric.mod.json" -> {
                                detectedLoader = "FABRIC"
                                val txt = zis.readBytes().toString(Charsets.UTF_8)
                                runCatching {
                                    val json = JSONObject(txt)
                                    displayName = json.optString("name", displayName)
                                    detectedVersion = json.optString("version", detectedVersion)
                                    val depends = json.optJSONObject("depends")
                                    targetMcRange = depends?.optString("minecraft", targetMcRange) ?: targetMcRange
                                }
                            }
                            name == "META-INF/neoforge.mods.toml" -> {
                                detectedLoader = "NEOFORGE"
                                val txt = zis.readBytes().toString(Charsets.UTF_8)
                                parseTomlMetadata(txt)?.let { (n, v) ->
                                    if (n.isNotBlank()) displayName = n
                                    if (v.isNotBlank()) detectedVersion = v
                                }
                            }
                            name == "META-INF/mods.toml" -> {
                                if (detectedLoader == "UNKNOWN") detectedLoader = "FORGE"
                                val txt = zis.readBytes().toString(Charsets.UTF_8)
                                parseTomlMetadata(txt)?.let { (n, v) ->
                                    if (n.isNotBlank()) displayName = n
                                    if (v.isNotBlank()) detectedVersion = v
                                }
                            }
                            name == "pack.mcmeta" -> {
                                hasPackMcmeta = true
                                val txt = zis.readBytes().toString(Charsets.UTF_8)
                                runCatching {
                                    val pack = JSONObject(txt).optJSONObject("pack")
                                    val format = pack?.optInt("pack_format", -1) ?: -1
                                    if (format > 0) targetMcRange = "pack_format $format"
                                }
                            }
                            name.startsWith("shaders/") -> {
                                hasShadersDir = true
                            }
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
            }

            if (requestedPackType == "SHADER_PACK" && hasShadersDir) {
                detectedLoader = "SHADER"
            } else if (requestedPackType == "RESOURCE_PACK" && hasPackMcmeta) {
                detectedLoader = "PACK"
            }

            val warning = evaluateCompatibilityWarning(
                packType = requestedPackType,
                detectedLoader = detectedLoader,
                targetMcRange = targetMcRange,
                hasShadersDir = hasShadersDir,
                hasPackMcmeta = hasPackMcmeta,
                activeProfile = activeProfile
            )

            Result.success(
                ImportedPackEntry(
                    id = "${System.currentTimeMillis()}_${fileName.hashCode()}",
                    fileName = fileName,
                    packType = requestedPackType,
                    detectedLoader = detectedLoader,
                    displayName = displayName.take(60),
                    detectedVersion = detectedVersion.take(32),
                    targetMinecraftRange = targetMcRange.take(40),
                    sizeKb = (sizeBytes / 1024L).coerceAtLeast(1L),
                    compatibilityWarning = warning
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun parseTomlMetadata(toml: String): Pair<String, String>? {
        val nameMatch = Regex("""displayName\s*=\s*"([^"]+)"""").find(toml)?.groupValues?.getOrNull(1).orEmpty()
        val verMatch = Regex("""version\s*=\s*"([^"]+)"""").find(toml)?.groupValues?.getOrNull(1).orEmpty()
        return if (nameMatch.isNotBlank() || verMatch.isNotBlank()) nameMatch to verMatch else null
    }

    private fun evaluateCompatibilityWarning(
        packType: String,
        detectedLoader: String,
        targetMcRange: String,
        hasShadersDir: Boolean,
        hasPackMcmeta: Boolean,
        activeProfile: LauncherProfile?
    ): String? {
        if (packType == "SHADER_PACK" && !hasShadersDir) {
            return "Archive does not contain a /shaders/ directory. Verify this is a valid Iris/OptiFine shader pack."
        }
        if (packType == "RESOURCE_PACK" && !hasPackMcmeta) {
            return "Missing pack.mcmeta at archive root. Minecraft Java will not load this resource pack."
        }
        if (packType == "MOD") {
            if (detectedLoader == "UNKNOWN") {
                return "No fabric.mod.json or mods.toml found. May not be a valid Minecraft Java mod JAR."
            }
            if (activeProfile != null) {
                if (activeProfile.modLoader == "VANILLA") {
                    return "Active profile '${activeProfile.name}' uses VANILLA. Switch to $detectedLoader to load this mod."
                }
                if (activeProfile.modLoader != detectedLoader) {
                    return "Loader mismatch: Mod targets $detectedLoader, but active profile uses ${activeProfile.modLoader}."
                }
                if (targetMcRange != "Unspecified" && !targetMcRange.contains(activeProfile.minecraftVersion.substringBeforeLast("."))) {
                    return "Version warning: Mod declares '$targetMcRange' vs active profile MC ${activeProfile.minecraftVersion}."
                }
            }
        }
        return null
    }

    fun exportBackupJson(
        profiles: List<LauncherProfile>,
        servers: List<SavedServer>
    ): String {
        val root = JSONObject()
        root.put("schema", "nexvoro_backup_v1")
        root.put("exportedAtEpochMs", System.currentTimeMillis())

        val profArr = JSONArray()
        profiles.forEach { p ->
            profArr.put(JSONObject().apply {
                put("name", p.name)
                put("minecraftVersion", p.minecraftVersion)
                put("modLoader", p.modLoader)
                put("loaderVersion", p.loaderVersion)
                put("javaVersion", p.javaVersion)
                put("ramMb", p.ramMb)
                put("resolutionScale", p.resolutionScale)
                put("renderer", p.renderer)
                put("jvmArgs", p.jvmArgs)
                put("touchControlLayout", p.touchControlLayout)
            })
        }
        root.put("profiles", profArr)

        val srvArr = JSONArray()
        servers.forEach { s ->
            srvArr.put(JSONObject().apply {
                put("name", s.name)
                put("address", s.address)
                put("port", s.port)
                put("category", s.category)
                put("crossPlaySupported", s.crossPlaySupported)
                put("bedrockPort", s.bedrockPort)
                put("notes", s.notes)
            })
        }
        root.put("servers", srvArr)
        return root.toString(2)
    }

    fun parseBackupJson(jsonString: String): Result<Pair<List<LauncherProfile>, List<SavedServer>>> {
        return try {
            val root = JSONObject(jsonString)
            if (root.optString("schema") != "nexvoro_backup_v1") {
                return Result.failure(IllegalArgumentException("Unsupported backup format. Expected nexvoro_backup_v1."))
            }
            val profiles = mutableListOf<LauncherProfile>()
            val pArr = root.optJSONArray("profiles") ?: JSONArray()
            for (i in 0 until pArr.length()) {
                val o = pArr.getJSONObject(i)
                profiles.add(
                    LauncherProfile(
                        name = o.optString("name", "Restored Profile"),
                        minecraftVersion = o.optString("minecraftVersion", "1.21.4"),
                        modLoader = o.optString("modLoader", "FABRIC"),
                        loaderVersion = o.optString("loaderVersion", ""),
                        javaVersion = o.optLong("javaVersion", 21L),
                        ramMb = o.optLong("ramMb", 2048L),
                        resolutionScale = o.optLong("resolutionScale", 85L),
                        renderer = o.optString("renderer", "ZINK"),
                        jvmArgs = o.optString("jvmArgs", "-XX:+UseG1GC"),
                        touchControlLayout = o.optString("touchControlLayout", "pro_combat_v1")
                    )
                )
            }
            val servers = mutableListOf<SavedServer>()
            val sArr = root.optJSONArray("servers") ?: JSONArray()
            for (i in 0 until sArr.length()) {
                val o = sArr.getJSONObject(i)
                servers.add(
                    SavedServer(
                        name = o.optString("name", "Restored Server"),
                        address = o.optString("address", ""),
                        port = o.optLong("port", 25565L),
                        category = o.optString("category", "SURVIVAL"),
                        crossPlaySupported = o.optBoolean("crossPlaySupported", false),
                        bedrockPort = o.optLong("bedrockPort", 19132L),
                        notes = o.optString("notes", "")
                    )
                )
            }
            Result.success(profiles to servers)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
