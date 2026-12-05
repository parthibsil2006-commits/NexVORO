package com.example.data.minecraft

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class MinecraftVersionEntry(
    val id: String,
    val type: String, // release | snapshot
    val url: String,
    val releaseTime: String,
    val sha1: String
)

data class MinecraftVersionDetail(
    val id: String,
    val requiredJavaMajor: Int,
    val mainClass: String,
    val clientJarUrl: String,
    val clientJarSha1: String,
    val clientJarSizeBytes: Long,
    val assetIndexId: String
)

data class ModrinthProject(
    val projectId: String,
    val slug: String,
    val title: String,
    val description: String,
    val author: String,
    val downloads: Long,
    val projectType: String, // mod | resourcepack | shader
    val iconUrl: String,
    val categories: List<String>,
    val latestVersion: String
)

data class ServerSoftwareBuilds(
    val software: String,
    val versions: List<String>,
    val latestBuild: String
)

/**
 * Fetches legitimate game version manifests, mod loader metadata, Modrinth catalog entries,
 * and Paper/Purpur/Fabric server versions from official public endpoints.
 */
class MinecraftMetadataService {

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    suspend fun fetchMojangVersions(includeSnapshots: Boolean = false): Result<List<MinecraftVersionEntry>> =
        withContext(Dispatchers.IO) {
            try {
                val req = Request.Builder()
                    .url("https://piston-meta.mojang.com/mc/game/version_manifest_v2.json")
                    .header("User-Agent", USER_AGENT)
                    .get()
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        return@withContext Result.failure(IllegalStateException("Mojang manifest HTTP ${resp.code}"))
                    }
                    val root = JSONObject(resp.body?.string().orEmpty())
                    val arr = root.getJSONArray("versions")
                    val list = buildList {
                        for (i in 0 until arr.length()) {
                            val item = arr.getJSONObject(i)
                            val type = item.optString("type")
                            if (type == "release" || (includeSnapshots && type == "snapshot")) {
                                add(
                                    MinecraftVersionEntry(
                                        id = item.getString("id"),
                                        type = type,
                                        url = item.getString("url"),
                                        releaseTime = item.optString("releaseTime").take(10),
                                        sha1 = item.optString("sha1")
                                    )
                                )
                            }
                            if (size >= 40) break
                        }
                    }
                    Result.success(list)
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun fetchVersionDetail(versionUrl: String): Result<MinecraftVersionDetail> =
        withContext(Dispatchers.IO) {
            try {
                val req = Request.Builder().url(versionUrl).header("User-Agent", USER_AGENT).get().build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        return@withContext Result.failure(IllegalStateException("Version detail HTTP ${resp.code}"))
                    }
                    val root = JSONObject(resp.body?.string().orEmpty())
                    val javaObj = root.optJSONObject("javaVersion")
                    val clientDl = root.optJSONObject("downloads")?.optJSONObject("client")
                    val assetIndex = root.optJSONObject("assetIndex")
                    Result.success(
                        MinecraftVersionDetail(
                            id = root.optString("id"),
                            requiredJavaMajor = javaObj?.optInt("majorVersion", 21) ?: 21,
                            mainClass = root.optString("mainClass", "net.minecraft.client.main.Main"),
                            clientJarUrl = clientDl?.optString("url").orEmpty(),
                            clientJarSha1 = clientDl?.optString("sha1").orEmpty(),
                            clientJarSizeBytes = clientDl?.optLong("size", 0L) ?: 0L,
                            assetIndexId = assetIndex?.optString("id").orEmpty()
                        )
                    )
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun fetchLoaderVersions(loader: String, mcVersion: String): Result<List<String>> =
        withContext(Dispatchers.IO) {
            try {
                when (loader.uppercase()) {
                    "VANILLA" -> Result.success(listOf("Standard Mojang Client"))
                    "FABRIC" -> {
                        val url = "https://meta.fabricmc.net/v2/versions/loader/${URLEncoder.encode(mcVersion, "UTF-8")}"
                        val req = Request.Builder().url(url).header("User-Agent", USER_AGENT).get().build()
                        client.newCall(req).execute().use { resp ->
                            if (!resp.isSuccessful) {
                                return@withContext Result.failure(IllegalStateException("Fabric Meta HTTP ${resp.code}"))
                            }
                            val arr = JSONArray(resp.body?.string().orEmpty())
                            val versions = buildList {
                                for (i in 0 until minOf(arr.length(), 10)) {
                                    val v = arr.getJSONObject(i).optJSONObject("loader")?.optString("version")
                                    if (!v.isNullOrBlank()) add(v)
                                }
                            }
                            Result.success(versions)
                        }
                    }
                    "FORGE" -> {
                        val req = Request.Builder()
                            .url("https://files.minecraftforge.net/net/minecraftforge/forge/promotions_slim.json")
                            .header("User-Agent", USER_AGENT)
                            .get()
                            .build()
                        client.newCall(req).execute().use { resp ->
                            if (!resp.isSuccessful) {
                                return@withContext Result.failure(IllegalStateException("Forge promotions HTTP ${resp.code}"))
                            }
                            val promos = JSONObject(resp.body?.string().orEmpty()).optJSONObject("promos") ?: JSONObject()
                            val versions = buildList {
                                promos.optString("$mcVersion-recommended").takeIf { it.isNotBlank() }?.let { add("$it (Recommended)") }
                                promos.optString("$mcVersion-latest").takeIf { it.isNotBlank() }?.let { add("$it (Latest)") }
                            }
                            Result.success(versions)
                        }
                    }
                    "NEOFORGE" -> {
                        val req = Request.Builder()
                            .url("https://maven.neoforged.net/api/maven/versions/releases/net/neoforged/neoforge")
                            .header("User-Agent", USER_AGENT)
                            .get()
                            .build()
                        client.newCall(req).execute().use { resp ->
                            if (!resp.isSuccessful) {
                                return@withContext Result.failure(IllegalStateException("NeoForge API HTTP ${resp.code}"))
                            }
                            val arr = JSONObject(resp.body?.string().orEmpty()).optJSONArray("versions") ?: JSONArray()
                            val mcParts = mcVersion.removePrefix("1.").split(".")
                            val neoPrefix = if (mcParts.size >= 2) "${mcParts[0]}.${mcParts[1]}." else "${mcParts.firstOrNull().orEmpty()}."
                            val matches = mutableListOf<String>()
                            for (i in arr.length() - 1 downTo 0) {
                                val v = arr.getString(i)
                                if (v.startsWith(neoPrefix)) {
                                    matches.add(v)
                                    if (matches.size >= 10) break
                                }
                            }
                            Result.success(matches)
                        }
                    }
                    else -> Result.success(emptyList())
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun searchModrinth(
        query: String,
        projectType: String, // mod | resourcepack | shader
        mcVersion: String?,
        modLoader: String?
    ): Result<List<ModrinthProject>> = withContext(Dispatchers.IO) {
        try {
            val facetsList = mutableListOf<String>()
            facetsList.add("[\"project_type:$projectType\"]")
            if (!mcVersion.isNullOrBlank()) {
                facetsList.add("[\"versions:$mcVersion\"]")
            }
            if (projectType == "mod" && !modLoader.isNullOrBlank() && modLoader != "VANILLA") {
                facetsList.add("[\"categories:${modLoader.lowercase()}\"]")
            }
            val facetsJson = "[${facetsList.joinToString(",")}]"
            val encodedQuery = URLEncoder.encode(query.trim(), "UTF-8")
            val encodedFacets = URLEncoder.encode(facetsJson, "UTF-8")
            val url = "https://api.modrinth.com/v2/search?query=$encodedQuery&facets=$encodedFacets&limit=15&index=downloads"
            val req = Request.Builder().url(url).header("User-Agent", USER_AGENT).get().build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("Modrinth API HTTP ${resp.code}"))
                }
                val hits = JSONObject(resp.body?.string().orEmpty()).optJSONArray("hits") ?: JSONArray()
                val projects = buildList {
                    for (i in 0 until hits.length()) {
                        val h = hits.getJSONObject(i)
                        val catsArr = h.optJSONArray("categories") ?: JSONArray()
                        val cats = List(catsArr.length()) { idx -> catsArr.optString(idx) }
                        add(
                            ModrinthProject(
                                projectId = h.optString("project_id"),
                                slug = h.optString("slug"),
                                title = h.optString("title"),
                                description = h.optString("description"),
                                author = h.optString("author"),
                                downloads = h.optLong("downloads", 0L),
                                projectType = h.optString("project_type", projectType),
                                iconUrl = h.optString("icon_url"),
                                categories = cats,
                                latestVersion = h.optString("latest_version")
                            )
                        )
                    }
                }
                Result.success(projects)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchServerSoftwareBuilds(software: String): Result<ServerSoftwareBuilds> =
        withContext(Dispatchers.IO) {
            try {
                when (software.uppercase()) {
                    "PAPER" -> {
                        val req = Request.Builder()
                            .url("https://api.papermc.io/v2/projects/paper")
                            .header("User-Agent", USER_AGENT).get().build()
                        client.newCall(req).execute().use { resp ->
                            if (!resp.isSuccessful) return@withContext Result.failure(IllegalStateException("PaperMC API HTTP ${resp.code}"))
                            val versionsArr = JSONObject(resp.body?.string().orEmpty()).getJSONArray("versions")
                            val versions = (versionsArr.length() - 1 downTo maxOf(0, versionsArr.length() - 12))
                                .map { versionsArr.getString(it) }
                            val latestVer = versions.firstOrNull().orEmpty()
                            val buildNum = fetchLatestPaperBuild(latestVer)
                            Result.success(ServerSoftwareBuilds("PAPER", versions, buildNum))
                        }
                    }
                    "PURPUR" -> {
                        val req = Request.Builder()
                            .url("https://api.purpurmc.org/v2/purpur")
                            .header("User-Agent", USER_AGENT).get().build()
                        client.newCall(req).execute().use { resp ->
                            if (!resp.isSuccessful) return@withContext Result.failure(IllegalStateException("PurpurMC API HTTP ${resp.code}"))
                            val versionsArr = JSONObject(resp.body?.string().orEmpty()).getJSONArray("versions")
                            val versions = (versionsArr.length() - 1 downTo maxOf(0, versionsArr.length() - 12))
                                .map { versionsArr.getString(it) }
                            Result.success(ServerSoftwareBuilds("PURPUR", versions, "Latest API v2"))
                        }
                    }
                    else -> {
                        val req = Request.Builder()
                            .url("https://meta.fabricmc.net/v2/versions/game")
                            .header("User-Agent", USER_AGENT).get().build()
                        client.newCall(req).execute().use { resp ->
                            if (!resp.isSuccessful) return@withContext Result.failure(IllegalStateException("Fabric Server API HTTP ${resp.code}"))
                            val arr = JSONArray(resp.body?.string().orEmpty())
                            val versions = buildList {
                                for (i in 0 until arr.length()) {
                                    val obj = arr.getJSONObject(i)
                                    if (obj.optBoolean("stable", false)) add(obj.getString("version"))
                                    if (size >= 12) break
                                }
                            }
                            Result.success(ServerSoftwareBuilds("FABRIC", versions, "Fabric Server Launcher"))
                        }
                    }
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    private fun fetchLatestPaperBuild(version: String): String {
        if (version.isBlank()) return "Unknown"
        return runCatching {
            val req = Request.Builder()
                .url("https://api.papermc.io/v2/projects/paper/versions/$version")
                .header("User-Agent", USER_AGENT).get().build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use "Latest"
                val builds = JSONObject(resp.body?.string().orEmpty()).optJSONArray("builds")
                if (builds != null && builds.length() > 0) "#${builds.getInt(builds.length() - 1)}" else "Latest"
            }
        }.getOrDefault("Latest")
    }

    companion object {
        private const val USER_AGENT = "NexvoroLauncher/1.0 (Android; Minecraft Java Companion)"
    }
}
