package com.example.ui.screens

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.LocalServerConfig
import com.example.data.model.UiState
import com.example.ui.NexvoroViewModel
import com.example.ui.components.HonestDisclosureBanner
import com.example.ui.components.NexvoroGlassCard
import com.example.ui.components.NexvoroSectionHeader
import com.example.ui.components.NexvoroStatusBadge
import com.example.ui.components.TelemetryGaugeBar
import com.example.ui.theme.NexvoroAmber
import com.example.ui.theme.NexvoroBorder
import com.example.ui.theme.NexvoroCrimson
import com.example.ui.theme.NexvoroCyberPurple
import com.example.ui.theme.NexvoroElectricBlue
import com.example.ui.theme.NexvoroEmerald
import com.example.ui.theme.NexvoroVoidBlack
import kotlin.math.roundToInt

@Composable
fun ServerManagerScreen(viewModel: NexvoroViewModel) {
    val context = LocalContext.current
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val configsState by viewModel.localServerConfigs.collectAsStateWithLifecycle()
    val serverBuilds by viewModel.serverBuilds.collectAsStateWithLifecycle()
    val consoleLines by viewModel.rconConsoleLines.collectAsStateWithLifecycle()
    val rconBusy by viewModel.rconBusy.collectAsStateWithLifecycle()
    val engineProgress by viewModel.engineDownloadProgress.collectAsStateWithLifecycle()
    val installedServerJars by viewModel.installedServerJars.collectAsStateWithLifecycle()

    val savedConfigs = (configsState as? UiState.Success)?.data.orEmpty()

    var editingId by remember { mutableStateOf("") }
    var serverName by remember { mutableStateOf("Nexvoro Paper SMP") }
    var software by remember { mutableStateOf("PAPER") }
    var mcVersion by remember { mutableStateOf("1.21.4") }
    var portStr by remember { mutableStateOf("25565") }
    var maxPlayers by remember { mutableFloatStateOf(10f) }
    var ramMb by remember { mutableFloatStateOf(minOf(2048L, telemetry.safeMaxLauncherRamMb).toFloat()) }
    var gamemode by remember { mutableStateOf("survival") }
    var difficulty by remember { mutableStateOf("normal") }
    var onlineMode by remember { mutableStateOf(true) }
    var motd by remember { mutableStateOf("Nexvoro Managed Java Server") }
    var eulaAccepted by remember { mutableStateOf(false) }

    // Live RCON console inputs (password kept in memory only, never persisted in Firestore!)
    var rconHost by remember { mutableStateOf("") }
    var rconPortStr by remember { mutableStateOf("25575") }
    var rconPassword by remember { mutableStateOf("") }
    var rconCommand by remember { mutableStateOf("list") }

    val activeDraft = LocalServerConfig(
        id = editingId,
        name = serverName,
        software = software,
        minecraftVersion = mcVersion,
        port = portStr.toLongOrNull()?.coerceIn(1024L, 65535L) ?: 25565L,
        maxPlayers = maxPlayers.roundToInt().toLong(),
        ramMb = ramMb.roundToInt().toLong(),
        gamemode = gamemode,
        difficulty = difficulty,
        onlineMode = onlineMode,
        rconHost = rconHost,
        rconPort = rconPortStr.toLongOrNull()?.coerceIn(1L, 65535L) ?: 25575L,
        motd = motd,
        eulaAccepted = eulaAccepted
    )

    val exportPropertiesLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(viewModel.generateServerPropertiesText(activeDraft).toByteArray(Charsets.UTF_8))
                }
                viewModel.showToast("Exported server.properties")
            }.onFailure { viewModel.showToast("Export failed: ${it.localizedMessage}") }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            NexvoroSectionHeader(
                title = "Server Node Manager",
                subtitle = "Paper, Purpur & Fabric config + real hardware telemetry + live RCON",
                icon = Icons.Default.Storage,
                trailing = {
                    IconButton(onClick = { viewModel.refreshDeviceTelemetry() }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh hardware telemetry", tint = NexvoroElectricBlue)
                    }
                }
            )
        }

        if (engineProgress.active) {
            item {
                NexvoroGlassCard(glowAccent = true, accentColor = NexvoroElectricBlue) {
                    Text(engineProgress.title, style = MaterialTheme.typography.titleSmall, color = NexvoroElectricBlue)
                    if (engineProgress.totalBytes > 0L) {
                        LinearProgressIndicator(progress = { engineProgress.fraction }, modifier = Modifier.fillMaxWidth().height(8.dp))
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth().height(8.dp))
                    }
                    Text(engineProgress.statusText, style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        // Honest Android Local vs Cloud Hosting Disclosure
        item {
            HonestDisclosureBanner(
                title = "Local Android Hosting vs. Dedicated Cloud Hosting",
                body = "Android phones enforce strict Doze mode, battery limits, thermal throttling, and background process termination — phones cannot reliably run 24/7 public servers or unlimited RAM. Furthermore, Google Play prohibits downloading & running server .jar binaries inside Play apps. Use Nexvoro to generate Paper/Purpur/Fabric configs & Aikar flags, and administer your LAN PC or Cloud VPS server live via RCON below.",
                accent = NexvoroAmber
            )
        }

        // Real Android Hardware Telemetry Card
        item {
            NexvoroGlassCard(glowAccent = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Memory, contentDescription = null, tint = NexvoroElectricBlue)
                        Text("Real Device Telemetry", style = MaterialTheme.typography.titleMedium)
                    }
                    NexvoroStatusBadge("${telemetry.cpuCores} CORES • ${telemetry.abiArchitecture}", NexvoroEmerald, showDot = false)
                }

                TelemetryGaugeBar(
                    label = "Device RAM Usage (ActivityManager)",
                    valueText = "${telemetry.usedRamMb} / ${telemetry.totalRamMb} MB (${telemetry.availableRamMb} MB free)",
                    progress = telemetry.usedRamMb.toFloat() / telemetry.totalRamMb.coerceAtLeast(1L).toFloat(),
                    barColor = NexvoroElectricBlue
                )

                TelemetryGaugeBar(
                    label = "Internal Storage (StatFs)",
                    valueText = String.format("%.1f GB free / %.1f GB total", telemetry.freeStorageGb, telemetry.totalStorageGb),
                    progress = ((telemetry.totalStorageGb - telemetry.freeStorageGb) / telemetry.totalStorageGb.coerceAtLeast(1f)),
                    barColor = NexvoroCyberPurple
                )

                Text(
                    "${telemetry.androidVersion} • App Native Heap: ${telemetry.appHeapMb} MB • Safe JVM Cap: ${telemetry.safeMaxLauncherRamMb} MB",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Live Minecraft Source RCON Console
        item {
            NexvoroGlassCard {
                NexvoroSectionHeader(
                    title = "Live RCON Server Console",
                    subtitle = "Connect to your Paper/Purpur/Fabric server on LAN or VPS",
                    icon = Icons.Default.Terminal
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = rconHost,
                        onValueChange = { rconHost = it.take(120) },
                        label = { Text("Server IP / Host") },
                        singleLine = true,
                        modifier = Modifier.weight(2f).testTag("rcon_host_input")
                    )
                    OutlinedTextField(
                        value = rconPortStr,
                        onValueChange = { rconPortStr = it.filter(Char::isDigit).take(5) },
                        label = { Text("RCON Port") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = rconPassword,
                    onValueChange = { rconPassword = it },
                    label = { Text("RCON Password (memory-only, never stored in cloud)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("rcon_password_input")
                )

                Surface(
                    color = NexvoroVoidBlack,
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, NexvoroBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        consoleLines.takeLast(12).forEach { line ->
                            val tint = when {
                                line.contains("[RCON ERROR]") -> NexvoroCrimson
                                line.contains("[SERVER]") -> NexvoroEmerald
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            Text(line, style = MaterialTheme.typography.labelSmall, color = tint)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = rconCommand,
                        onValueChange = { rconCommand = it },
                        label = { Text("Command (e.g. list, tps, say Hello)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("rcon_command_input")
                    )
                    Button(
                        onClick = {
                            val rPort = rconPortStr.toIntOrNull()?.coerceIn(1, 65535) ?: 25575
                            viewModel.sendRconCommand(rconHost, rPort, rconPassword, rconCommand)
                        },
                        enabled = !rconBusy && rconHost.isNotBlank() && rconPassword.isNotBlank() && rconCommand.isNotBlank(),
                        modifier = Modifier.height(54.dp).testTag("rcon_send_button")
                    ) {
                        if (rconBusy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                        else Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send RCON command")
                    }
                }

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("list", "tps", "whitelist list", "save-all", "stop").forEach { quick ->
                        FilterChip(selected = rconCommand == quick, onClick = { rconCommand = quick }, label = { Text("/$quick") })
                    }
                }
            }
        }

        // Paper / Purpur / Fabric Server Config Builder
        item {
            NexvoroGlassCard {
                Text("Server Software & Properties Builder", style = MaterialTheme.typography.titleMedium)

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("PAPER", "PURPUR", "FABRIC").forEach { sw ->
                        FilterChip(
                            selected = software == sw,
                            onClick = {
                                software = sw
                                viewModel.fetchServerSoftwareBuilds(sw)
                            },
                            label = { Text(sw) }
                        )
                    }
                }

                if (serverBuilds != null && serverBuilds!!.software == software) {
                    Text(
                        "Live ${serverBuilds!!.software} API Builds (${serverBuilds!!.latestBuild}):",
                        style = MaterialTheme.typography.labelSmall,
                        color = NexvoroEmerald
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        serverBuilds!!.versions.take(8).forEach { v ->
                            FilterChip(selected = mcVersion == v, onClick = { mcVersion = v }, label = { Text(v) })
                        }
                    }
                }

                OutlinedTextField(
                    value = serverName,
                    onValueChange = { serverName = it.take(60) },
                    label = { Text("Server Config Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = motd,
                    onValueChange = { motd = it.take(120) },
                    label = { Text("MOTD") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = portStr,
                        onValueChange = { portStr = it.filter(Char::isDigit).take(5) },
                        label = { Text("Server Port") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Column(modifier = Modifier.weight(1.5f)) {
                        Text("Max Players: ${maxPlayers.roundToInt()}", style = MaterialTheme.typography.labelMedium)
                        Slider(value = maxPlayers, onValueChange = { maxPlayers = it }, valueRange = 2f..50f)
                    }
                }

                Text("Server Heap RAM: ${ramMb.roundToInt()} MB", style = MaterialTheme.typography.labelMedium, color = NexvoroElectricBlue)
                Slider(
                    value = ramMb,
                    onValueChange = { ramMb = (it / 256f).roundToInt() * 256f },
                    valueRange = 512f..telemetry.safeMaxLauncherRamMb.coerceAtLeast(2048L).toFloat()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Enforce Mojang online-mode=true", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = onlineMode, onCheckedChange = { onlineMode = it })
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = eulaAccepted, onCheckedChange = { eulaAccepted = it })
                    Text("I accept the official Mojang Minecraft EULA (aka.ms/MinecraftEULA)", style = MaterialTheme.typography.bodySmall)
                }

                Surface(
                    color = NexvoroVoidBlack,
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, NexvoroBorder)
                ) {
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Generated Aikar JVM Startup Command:", style = MaterialTheme.typography.labelMedium, color = NexvoroCyberPurple)
                        Text(viewModel.generateAikarStartupCommand(activeDraft), style = MaterialTheme.typography.labelSmall)
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { viewModel.saveLocalServerConfig(activeDraft) },
                        modifier = Modifier.weight(1f).testTag("save_server_config_button")
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save Config")
                    }
                    OutlinedButton(
                        onClick = { exportPropertiesLauncher.launch("server.properties") },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Export .properties")
                    }
                }

                OutlinedButton(
                    onClick = { viewModel.downloadServerJarFiles(activeDraft) },
                    enabled = !engineProgress.active,
                    border = BorderStroke(1.dp, NexvoroCyberPurple),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("download_server_jar_button")
                ) {
                    Icon(Icons.Default.Download, contentDescription = null, tint = NexvoroCyberPurple)
                    Spacer(Modifier.width(8.dp))
                    Text("Download Official $software $mcVersion Server JAR")
                }

                if (installedServerJars.isNotEmpty()) {
                    Text("Downloaded Server Files (${installedServerJars.size})", style = MaterialTheme.typography.labelLarge)
                    installedServerJars.forEach { file ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${file.name} (${file.sizeBytes / (1024 * 1024)} MB)", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            IconButton(onClick = { viewModel.deleteInstalledEngineFile(file.absolutePath) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete downloaded server file", tint = NexvoroCrimson)
                            }
                        }
                    }
                }
            }
        }

        if (savedConfigs.isNotEmpty()) {
            item {
                Text("Saved Server Configurations (${savedConfigs.size})", style = MaterialTheme.typography.titleMedium)
            }
            items(savedConfigs, key = { it.id }) { cfg ->
                NexvoroGlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(cfg.name, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${cfg.software} ${cfg.minecraftVersion} • Port ${cfg.port} • ${cfg.ramMb}MB • ${cfg.maxPlayers} slots",
                                style = MaterialTheme.typography.labelSmall,
                                color = NexvoroElectricBlue
                            )
                        }
                        Row {
                            OutlinedButton(
                                onClick = {
                                    editingId = cfg.id
                                    serverName = cfg.name
                                    software = cfg.software
                                    mcVersion = cfg.minecraftVersion
                                    portStr = cfg.port.toString()
                                    maxPlayers = cfg.maxPlayers.toFloat()
                                    ramMb = cfg.ramMb.toFloat()
                                    gamemode = cfg.gamemode
                                    difficulty = cfg.difficulty
                                    onlineMode = cfg.onlineMode
                                    motd = cfg.motd
                                    eulaAccepted = cfg.eulaAccepted
                                    rconHost = cfg.rconHost
                                    rconPortStr = cfg.rconPort.toString()
                                }
                            ) { Text("Load") }
                            IconButton(onClick = { viewModel.deleteLocalServerConfig(cfg.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete config", tint = NexvoroCrimson)
                            }
                        }
                    }
                }
            }
        }
    }
}
