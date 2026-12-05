package com.example.data.minecraft

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

data class EngineDownloadProgress(
    val active: Boolean = false,
    val title: String = "",
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val statusText: String = ""
) {
    val fraction: Float
        get() = if (totalBytes > 0L) (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
}

data class InstalledGameVersion(
    val versionId: String,
    val jarSizeBytes: Long,
    val sha1Verified: Boolean,
    val manifestPresent: Boolean
)

data class InstalledLocalFile(
    val name: String,
    val category: String, // mods | resourcepacks | shaderpacks | servers
    val sizeBytes: Long,
    val absolutePath: String
)

data class NativeJavaEngineStatus(
    val packageName: String,
    val displayName: String,
    val installed: Boolean,
    val releasesUrl: String
)

/**
 * Real device-local Game Engine File Manager:
 * 1. Downloads official Mojang client JARs & JSON manifests with SHA-1 verification.
 * 2. Downloads real Modrinth mods, resource packs, and shaders via Modrinth v2 version API.
 * 3. Downloads real PaperMC / PurpurMC / Fabric server JARs and writes server.properties + eula.txt.
 * 4. Detects compatible external open-source AArch64 OpenJDK+LWJGL native execution engines installed on Android.
 */
class GameEngineManager(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    private val rootDir = File(context.applicationContext.filesDir, "nexvoro_engine").apply { mkdirs() }
    private val versionsDir = File(rootDir, "versions").apply { mkdirs() }
    private val modsDir = File(rootDir, "mods").apply { mkdirs() }
    private val resourcePacksDir = File(rootDir, "resourcepacks").apply { mkdirs() }
    private val shaderPacksDir = File(rootDir, "shaderpacks").apply { mkdirs() }
    private val serversDir = File(rootDir, "servers").apply { mkdirs() }

    private val _downloadProgress = MutableStateFlow(EngineDownloadProgress())
    val downloadProgress: StateFlow<EngineDownloadProgress> = _downloadProgress.asStateFlow()

    fun detectNativeJavaEngines(): List<NativeJavaEngineStatus> {
        val pm = context.packageManager
        val candidates = listOf(
            Triple("com.movtery.zalithlauncher", "Zalith Launcher (AArch64 OpenJDK + LWJGL3)", "https://github.com/ZalithLauncher/ZalithLauncher/releases"),
            Triple("net.kdt.pojavlaunch", "PojavLauncher (OpenJDK + GL4ES/Zink)", "https://github.com/PojavLauncherTeam/PojavLauncher/releases"),
            Triple("com.tungsten.fcl", "Fold Craft Launcher (OpenJDK + LWJGL)", "https://github.com/FCL-Team/FoldCraftLauncher/releases")
        )
        return candidates.map { (pkg, label, url) ->
            val installed = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getPackageInfo(pkg, 0)
                }
                true
            }.getOrDefault(false)
            NativeJavaEngineStatus(
                packageName = pkg,
                displayName = label,
                installed = installed,
                releasesUrl = url
            )
        }
    }

    fun getLaunchIntentForEngine(packageName: String): Intent? {
        return context.packageManager.getLaunchIntentForPackage(packageName)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun listInstalledGameVersions(): List<InstalledGameVersion> {
        val dirs = versionsDir.listFiles()?.filter { it.isDirectory } ?: return emptyList()
        return dirs.mapNotNull { dir ->
            val id = dir.name
            val jar = File(dir, "$id.jar")
            val json = File(dir, "$id.json")
            val verifiedFlag = File(dir, "$id.sha1.ok")
            if (jar.exists() && jar.length() > 0L) {
                InstalledGameVersion(
                    versionId = id,
                    jarSizeBytes = jar.length(),
                    sha1Verified = verifiedFlag.exists(),
                    manifestPresent = json.exists()
                )
            } else null
        }.sortedByDescending { it.versionId }
    }

    fun listInstalledFiles(category: String): List<InstalledLocalFile> {
        val dir = when (category) {
            "mods" -> modsDir
            "resourcepacks" -> resourcePacksDir
            "shaderpacks" -> shaderPacksDir
            else -> serversDir
        }
        return dir.listFiles()
            ?.filter { it.isFile && it.length() > 0L }
            ?.map {
                InstalledLocalFile(
                    name = it.name,
                    category = category,
                    sizeBytes = it.length(),
                    absolutePath = it.absolutePath
                )
            }
            ?.sortedByDescending { it.name }
            ?: emptyList()
    }

    fun deleteInstalledFile(absolutePath: String): Boolean {
        val target = File(absolutePath)
        return target.canonicalPath.startsWith(rootDir.canonicalPath) && target.delete()
    }

    suspend fun installMojangClientVersion(
        versionEntry: MinecraftVersionEntry
    ): Result<InstalledGameVersion> = withContext(Dispatchers.IO) {
        try {
            _downloadProgress.value = EngineDownloadProgress(
                active = true,
                title = "Downloading MC ${versionEntry.id}",
                statusText = "Fetching official Mojang version manifest..."
            )

            val manifestReq = Request.Builder().url(versionEntry.url).header("User-Agent", USER_AGENT).get().build()
            val manifestBody = client.newCall(manifestReq).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("Mojang manifest HTTP ${resp.code}")
                resp.body?.string().orEmpty()
            }
            val rootJson = JSONObject(manifestBody)
            val clientObj = rootJson.getJSONObject("downloads").getJSONObject("client")
            val jarUrl = clientObj.getString("url")
            val expectedSha1 = clientObj.getString("sha1")
            val expectedSize = clientObj.optLong("size", 0L)

            val verDir = File(versionsDir, versionEntry.id).apply { mkdirs() }
            File(verDir, "${versionEntry.id}.json").writeText(manifestBody)

            val jarFile = File(verDir, "${versionEntry.id}.jar")
            val verifiedFile = File(verDir, "${versionEntry.id}.sha1.ok")
            if (jarFile.exists() && verifiedFile.exists() && computeSha1(jarFile).equals(expectedSha1, ignoreCase = true)) {
                _downloadProgress.value = EngineDownloadProgress(active = false)
                return@withContext Result.success(
                    InstalledGameVersion(versionEntry.id, jarFile.length(), sha1Verified = true, manifestPresent = true)
                )
            }

            streamDownloadToFile(
                url = jarUrl,
                dest = jarFile,
                title = "Minecraft Java ${versionEntry.id} Client",
                fallbackTotal = expectedSize
            )

            _downloadProgress.value = _downloadProgress.value.copy(statusText = "Verifying SHA-1 integrity...")
            val actualSha1 = computeSha1(jarFile)
            val matches = actualSha1.equals(expectedSha1, ignoreCase = true)
            if (!matches) {
                jarFile.delete()
                verifiedFile.delete()
                throw SecurityException("SHA-1 checksum mismatch for ${versionEntry.id}.jar!")
            }
            verifiedFile.writeText(actualSha1)

            // Also cache asset index metadata
            val assetIndexUrl = rootJson.optJSONObject("assetIndex")?.optString("url").orEmpty()
            if (assetIndexUrl.isNotBlank()) {
                runCatching {
                    val idxReq = Request.Builder().url(assetIndexUrl).header("User-Agent", USER_AGENT).get().build()
                    client.newCall(idxReq).execute().use { r ->
                        if (r.isSuccessful) {
                            File(verDir, "asset_index.json").writeText(r.body?.string().orEmpty())
                        }
                    }
                }
            }

            _downloadProgress.value = EngineDownloadProgress(active = false)
            Result.success(
                InstalledGameVersion(
                    versionId = versionEntry.id,
                    jarSizeBytes = jarFile.length(),
                    sha1Verified = true,
                    manifestPresent = true
                )
            )
        } catch (e: Exception) {
            _downloadProgress.value = EngineDownloadProgress(active = false)
            Result.failure(e)
        }
    }

    suspend fun installModrinthProject(
        project: ModrinthProject,
        mcVersion: String?,
        modLoader: String?
    ): Result<InstalledLocalFile> = withContext(Dispatchers.IO) {
        try {
            _downloadProgress.value = EngineDownloadProgress(
                active = true,
                title = "Fetching ${project.title}",
                statusText = "Resolving compatible Modrinth file..."
            )

            val queryParams = mutableListOf<String>()
            if (project.projectType == "mod" && !modLoader.isNullOrBlank() && modLoader != "VANILLA") {
                val loadersJson = URLEncoder.encode("[\"${modLoader.lowercase()}\"]", "UTF-8")
                queryParams += "loaders=$loadersJson"
            }
            if (!mcVersion.isNullOrBlank()) {
                val verJson = URLEncoder.encode("[\"$mcVersion\"]", "UTF-8")
                queryParams += "game_versions=$verJson"
            }
            val qs = if (queryParams.isNotEmpty()) "?${queryParams.joinToString("&")}" else ""
            val url = "https://api.modrinth.com/v2/project/${project.projectId}/version$qs"

            var versionsArr = fetchJsonArray(url)
            if (versionsArr.length() == 0 && qs.isNotEmpty()) {
                // Retry unfiltered so user still gets latest release if exact MC minor patch wasn't tagged
                versionsArr = fetchJsonArray("https://api.modrinth.com/v2/project/${project.projectId}/version")
            }
            if (versionsArr.length() == 0) {
                throw IllegalStateException("No downloadable release files found on Modrinth for ${project.title}.")
            }

            val latestVer = versionsArr.getJSONObject(0)
            val filesArr = latestVer.getJSONArray("files")
            var targetFileObj = filesArr.getJSONObject(0)
            for (i in 0 until filesArr.length()) {
                val candidate = filesArr.getJSONObject(i)
                if (candidate.optBoolean("primary", false)) {
                    targetFileObj = candidate
                    break
                }
            }
            val downloadUrl = targetFileObj.getString("url")
            val fileName = targetFileObj.getString("filename")
            val sizeBytes = targetFileObj.optLong("size", 0L)
            val expectedSha1 = targetFileObj.optJSONObject("hashes")?.optString("sha1").orEmpty()

            val (category, targetDir) = when (project.projectType) {
                "resourcepack" -> "resourcepacks" to resourcePacksDir
                "shader" -> "shaderpacks" to shaderPacksDir
                else -> "mods" to modsDir
            }
            val destFile = File(targetDir, fileName)
            streamDownloadToFile(
                url = downloadUrl,
                dest = destFile,
                title = fileName,
                fallbackTotal = sizeBytes
            )

            if (expectedSha1.isNotBlank()) {
                val actual = computeSha1(destFile)
                if (!actual.equals(expectedSha1, ignoreCase = true)) {
                    destFile.delete()
                    throw SecurityException("SHA-1 verification failed for $fileName")
                }
            }

            _downloadProgress.value = EngineDownloadProgress(active = false)
            Result.success(
                InstalledLocalFile(
                    name = destFile.name,
                    category = category,
                    sizeBytes = destFile.length(),
                    absolutePath = destFile.absolutePath
                )
            )
        } catch (e: Exception) {
            _downloadProgress.value = EngineDownloadProgress(active = false)
            Result.failure(e)
        }
    }

    suspend fun downloadServerSoftwareJar(
        software: String,
        mcVersion: String,
        serverPropertiesText: String,
        eulaAccepted: Boolean
    ): Result<InstalledLocalFile> = withContext(Dispatchers.IO) {
        try {
            _downloadProgress.value = EngineDownloadProgress(
                active = true,
                title = "$software $mcVersion Server JAR",
                statusText = "Querying official $software API..."
            )

            val (downloadUrl, jarFileName) = when (software.uppercase()) {
                "PAPER" -> {
                    val buildsJson = fetchJsonObject("https://api.papermc.io/v2/projects/paper/versions/$mcVersion/builds")
                    val builds = buildsJson.getJSONArray("builds")
                    if (builds.length() == 0) throw IllegalStateException("No Paper builds for $mcVersion")
                    val latestBuild = builds.getJSONObject(builds.length() - 1)
                    val buildNum = latestBuild.getInt("build")
                    val appFile = latestBuild.getJSONObject("downloads").getJSONObject("application").getString("name")
                    "https://api.papermc.io/v2/projects/paper/versions/$mcVersion/builds/$buildNum/downloads/$appFile" to appFile
                }
                "PURPUR" -> {
                    "https://api.purpurmc.org/v2/purpur/$mcVersion/latest/download" to "purpur-$mcVersion-latest.jar"
                }
                else -> {
                    val loaderArr = fetchJsonArray("https://meta.fabricmc.net/v2/versions/loader/$mcVersion")
                    if (loaderArr.length() == 0) throw IllegalStateException("No Fabric server loader for $mcVersion")
                    val loaderVer = loaderArr.getJSONObject(0).getJSONObject("loader").getString("version")
                    val installerArr = fetchJsonArray("https://meta.fabricmc.net/v2/versions/installer")
                    val installerVer = installerArr.getJSONObject(0).getString("version")
                    "https://meta.fabricmc.net/v2/versions/loader/$mcVersion/$loaderVer/$installerVer/server/jar" to
                        "fabric-server-mc.$mcVersion-loader.$loaderVer.jar"
                }
            }

            val destJar = File(serversDir, jarFileName)
            streamDownloadToFile(
                url = downloadUrl,
                dest = destJar,
                title = jarFileName,
                fallbackTotal = 0L
            )
            File(serversDir, "server.properties").writeText(serverPropertiesText)
            File(serversDir, "eula.txt").writeText("eula=$eulaAccepted\n")

            _downloadProgress.value = EngineDownloadProgress(active = false)
            Result.success(
                InstalledLocalFile(
                    name = destJar.name,
                    category = "servers",
                    sizeBytes = destJar.length(),
                    absolutePath = destJar.absolutePath
                )
            )
        } catch (e: Exception) {
            _downloadProgress.value = EngineDownloadProgress(active = false)
            Result.failure(e)
        }
    }

    private fun fetchJsonArray(url: String): JSONArray {
        val req = Request.Builder().url(url).header("User-Agent", USER_AGENT).get().build()
        return client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code} from $url")
            JSONArray(resp.body?.string().orEmpty())
        }
    }

    private fun fetchJsonObject(url: String): JSONObject {
        val req = Request.Builder().url(url).header("User-Agent", USER_AGENT).get().build()
        return client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code} from $url")
            JSONObject(resp.body?.string().orEmpty())
        }
    }

    private fun streamDownloadToFile(url: String, dest: File, title: String, fallbackTotal: Long) {
        val tmpFile = File(dest.parentFile, "${dest.name}.part")
        val req = Request.Builder().url(url).header("User-Agent", USER_AGENT).get().build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("Download failed HTTP ${resp.code}")
            val body = resp.body ?: throw IllegalStateException("Empty download response")
            val total = body.contentLength().takeIf { it > 0L } ?: fallbackTotal

            body.byteStream().use { input ->
                FileOutputStream(tmpFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    var read: Int
                    var downloaded = 0L
                    var lastEmit = 0L
                    while (input.read(buffer).also { read = it } != -1) {
                        output.write(buffer, 0, read)
                        downloaded += read
                        val now = System.currentTimeMillis()
                        if (now - lastEmit > 120L) {
                            lastEmit = now
                            val mbDone = downloaded / (1024.0 * 1024.0)
                            val mbTotal = if (total > 0L) total / (1024.0 * 1024.0) else 0.0
                            val status = if (total > 0L) {
                                String.format("%.1f / %.1f MB", mbDone, mbTotal)
                            } else {
                                String.format("%.1f MB downloaded", mbDone)
                            }
                            _downloadProgress.value = EngineDownloadProgress(
                                active = true,
                                title = title,
                                downloadedBytes = downloaded,
                                totalBytes = total,
                                statusText = status
                            )
                        }
                    }
                }
            }
            if (dest.exists()) dest.delete()
            if (!tmpFile.renameTo(dest)) {
                tmpFile.copyTo(dest, overwrite = true)
                tmpFile.delete()
            }
        }
    }

    private fun computeSha1(file: File): String {
        val digest = MessageDigest.getInstance("SHA-1")
        file.inputStream().use { input ->
            val buf = ByteArray(16 * 1024)
            var len: Int
            while (input.read(buf).also { len = it } != -1) {
                digest.update(buf, 0, len)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    companion object {
        private const val USER_AGENT = "NexvoroLauncher/1.0 (Android; Minecraft Java Engine)"
    }
}
