package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.model.UiState
import com.example.ui.NexvoroViewModel
import com.example.ui.components.HonestDisclosureBanner
import com.example.ui.components.NexvoroGlassCard
import com.example.ui.components.NexvoroSectionHeader
import com.example.ui.components.NexvoroStatusBadge
import com.example.ui.theme.NexvoroAmber
import com.example.ui.theme.NexvoroCrimson
import com.example.ui.theme.NexvoroCyberPurple
import com.example.ui.theme.NexvoroElectricBlue
import com.example.ui.theme.NexvoroEmerald

@Composable
fun ModsScreen(viewModel: NexvoroViewModel) {
    val context = LocalContext.current
    val modrinthState by viewModel.modrinthResults.collectAsStateWithLifecycle()
    val importedPacks by viewModel.importedPacks.collectAsStateWithLifecycle()
    val profilesState by viewModel.profiles.collectAsStateWithLifecycle()
    val selectedProfileId by viewModel.selectedProfileId.collectAsStateWithLifecycle()
    val engineProgress by viewModel.engineDownloadProgress.collectAsStateWithLifecycle()
    val installedMods by viewModel.installedMods.collectAsStateWithLifecycle()
    val installedResourcePacks by viewModel.installedResourcePacks.collectAsStateWithLifecycle()
    val installedShaderPacks by viewModel.installedShaderPacks.collectAsStateWithLifecycle()

    val activeProfile = (profilesState as? UiState.Success)?.data?.let { list ->
        list.firstOrNull { it.id == selectedProfileId } ?: list.firstOrNull()
    }

    var selectedType by remember { mutableStateOf("mod") } // mod | resourcepack | shader
    var selectedLoader by remember { mutableStateOf(activeProfile?.modLoader ?: "FABRIC") }
    var searchQuery by remember { mutableStateOf("sodium") }
    var pendingImportType by remember { mutableStateOf("MOD") }

    // Zero-permission Android Storage Access Framework (SAF) file picker — Play Policy compliant!
    val importPackLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.importLocalPack(uri, pendingImportType)
        }
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(viewModel.createBackupJson().toByteArray(Charsets.UTF_8))
                }
                viewModel.showToast("Exported Nexvoro settings backup (.json)")
            }.onFailure { viewModel.showToast("Backup failed: ${it.localizedMessage}") }
        }
    }

    val restoreBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                val json = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                if (!json.isNullOrBlank()) {
                    viewModel.restoreFromBackupJson(json)
                }
            }.onFailure { viewModel.showToast("Restore failed: ${it.localizedMessage}") }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            NexvoroSectionHeader(
                title = "Mods, Packs & Shaders",
                subtitle = "Live Modrinth v2 API + direct installer + SAF inspector",
                icon = Icons.Default.Extension
            )
        }

        if (engineProgress.active) {
            item {
                NexvoroGlassCard(glowAccent = true, accentColor = NexvoroElectricBlue) {
                    Text(engineProgress.title, style = MaterialTheme.typography.titleSmall, color = NexvoroElectricBlue)
                    if (engineProgress.totalBytes > 0L) {
                        LinearProgressIndicator(
                            progress = { engineProgress.fraction },
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
                        )
                    } else {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
                        )
                    }
                    Text(engineProgress.statusText, style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        val allInstalled = installedMods + installedResourcePacks + installedShaderPacks
        if (allInstalled.isNotEmpty()) {
            item {
                NexvoroGlassCard(glowAccent = true, accentColor = NexvoroEmerald) {
                    Text("Installed on Device (${allInstalled.size})", style = MaterialTheme.typography.titleMedium)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        allInstalled.take(12).forEach { file ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(file.name, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "${file.category.uppercase()} • ${file.sizeBytes / 1024} KB",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = NexvoroEmerald
                                    )
                                }
                                IconButton(onClick = { viewModel.deleteInstalledEngineFile(file.absolutePath) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete installed file", tint = NexvoroCrimson)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Local SAF Import + Compatibility Scanner + Backup/Restore Card
        item {
            NexvoroGlassCard(glowAccent = true, accentColor = NexvoroCyberPurple) {
                Text("Local Pack Inspector & Settings Backup", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Uses Android Storage Access Framework (zero storage permissions required). Inspects fabric.mod.json, mods.toml, neoforge.mods.toml, pack.mcmeta, and /shaders/ for real compatibility checks.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            pendingImportType = "MOD"
                            importPackLauncher.launch(arrayOf("application/java-archive", "application/zip", "*/*"))
                        },
                        modifier = Modifier.testTag("import_mod_button")
                    ) {
                        Icon(Icons.Default.FileOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Import Mod (.jar)")
                    }
                    OutlinedButton(
                        onClick = {
                            pendingImportType = "RESOURCE_PACK"
                            importPackLauncher.launch(arrayOf("application/zip", "*/*"))
                        }
                    ) {
                        Text("Import Resource Pack")
                    }
                    OutlinedButton(
                        onClick = {
                            pendingImportType = "SHADER_PACK"
                            importPackLauncher.launch(arrayOf("application/zip", "*/*"))
                        }
                    ) {
                        Text("Import Shader (.zip)")
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { exportBackupLauncher.launch("nexvoro_backup.json") },
                        modifier = Modifier.weight(1f).testTag("export_backup_button")
                    ) {
                        Icon(Icons.Default.Backup, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Backup JSON")
                    }
                    OutlinedButton(
                        onClick = { restoreBackupLauncher.launch(arrayOf("application/json", "*/*")) },
                        modifier = Modifier.weight(1f).testTag("restore_backup_button")
                    ) {
                        Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Restore JSON")
                    }
                }
            }
        }

        // Imported Local Packs with real compatibility warnings
        if (importedPacks.isNotEmpty()) {
            item {
                Text("Inspected Local Archives (${importedPacks.size})", style = MaterialTheme.typography.titleMedium)
            }
            items(importedPacks, key = { it.id }) { pack ->
                NexvoroGlassCard(
                    glowAccent = pack.compatibilityWarning != null,
                    accentColor = if (pack.compatibilityWarning != null) NexvoroAmber else NexvoroEmerald
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(pack.displayName, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${pack.fileName} • ${pack.sizeKb} KB • ${pack.detectedLoader} v${pack.detectedVersion}",
                                style = MaterialTheme.typography.labelSmall,
                                color = NexvoroElectricBlue
                            )
                            Text("Target: ${pack.targetMinecraftRange}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { viewModel.removeImportedPack(pack.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Remove imported archive", tint = NexvoroCrimson)
                        }
                    }
                    if (pack.compatibilityWarning != null) {
                        Surface(
                            color = NexvoroAmber.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, NexvoroAmber.copy(alpha = 0.5f)),
                            shape = MaterialTheme.shapes.small
                        ) {
                            Row(Modifier.padding(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Warning, contentDescription = null, tint = NexvoroAmber, modifier = Modifier.size(16.dp))
                                Text(pack.compatibilityWarning, style = MaterialTheme.typography.bodySmall, color = NexvoroAmber)
                            }
                        }
                    } else {
                        NexvoroStatusBadge("COMPATIBLE WITH PROFILE", NexvoroEmerald)
                    }
                }
            }
        }

        // Live Modrinth Search Bar & Filters
        item {
            NexvoroGlassCard {
                Text("Modrinth Live Explorer", style = MaterialTheme.typography.titleMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("mod" to "Mods", "resourcepack" to "Resource Packs", "shader" to "Shaders").forEach { (id, label) ->
                        FilterChip(
                            selected = selectedType == id,
                            onClick = {
                                selectedType = id
                                viewModel.searchModrinthCatalog(searchQuery, id, activeProfile?.minecraftVersion, selectedLoader)
                            },
                            label = { Text(label) }
                        )
                    }
                }
                if (selectedType == "mod") {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("FABRIC", "FORGE", "NEOFORGE").forEach { loader ->
                            FilterChip(
                                selected = selectedLoader == loader,
                                onClick = {
                                    selectedLoader = loader
                                    viewModel.searchModrinthCatalog(searchQuery, selectedType, activeProfile?.minecraftVersion, loader)
                                },
                                label = { Text(loader) }
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        label = { Text("Search Modrinth (e.g. sodium, iris, bsl)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("modrinth_search_input")
                    )
                    Button(
                        onClick = {
                            viewModel.searchModrinthCatalog(
                                query = searchQuery,
                                projectType = selectedType,
                                mcVersion = activeProfile?.minecraftVersion,
                                modLoader = selectedLoader
                            )
                        },
                        modifier = Modifier.height(54.dp).testTag("modrinth_search_button")
                    ) {
                        Icon(Icons.Default.Search, contentDescription = "Search Modrinth")
                    }
                }
            }
        }

        // Modrinth Live Results
        when (val state = modrinthState) {
            is UiState.Loading -> item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(10.dp))
                    Text("Querying api.modrinth.com/v2/search...", style = MaterialTheme.typography.bodySmall)
                }
            }
            is UiState.Error -> item {
                HonestDisclosureBanner(
                    title = "Modrinth API Error",
                    body = state.message,
                    accent = NexvoroCrimson
                )
            }
            is UiState.Success -> {
                if (state.data.isEmpty()) {
                    item {
                        NexvoroGlassCard {
                            Text("No matching projects found on Modrinth for this filter.", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                } else {
                    items(state.data, key = { it.projectId }) { proj ->
                        NexvoroGlassCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (proj.iconUrl.isNotBlank()) {
                                    AsyncImage(
                                        model = proj.iconUrl,
                                        contentDescription = proj.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.size(48.dp).clip(RoundedCornerShape(10.dp))
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(proj.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "by ${proj.author} • ${formatCompactCount(proj.downloads)} downloads • MC ${proj.latestVersion}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = NexvoroElectricBlue
                                    )
                                }
                            }
                            Text(
                                proj.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                NexvoroStatusBadge(proj.projectType.uppercase(), NexvoroCyberPurple, showDot = false)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedButton(
                                        onClick = {
                                            val pathSeg = when (proj.projectType) {
                                                "resourcepack" -> "resourcepack"
                                                "shader" -> "shader"
                                                else -> "mod"
                                            }
                                            val url = "https://modrinth.com/$pathSeg/${proj.slug}"
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                        }
                                    ) {
                                        Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Page")
                                    }
                                    Button(
                                        onClick = {
                                            viewModel.installModrinthFile(
                                                project = proj,
                                                mcVersion = activeProfile?.minecraftVersion,
                                                modLoader = selectedLoader
                                            )
                                        },
                                        enabled = !engineProgress.active
                                    ) {
                                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Install")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatCompactCount(count: Long): String = when {
    count >= 1_000_000L -> String.format("%.1fM", count / 1_000_000.0)
    count >= 1_000L -> String.format("%.1fK", count / 1_000.0)
    else -> count.toString()
}
