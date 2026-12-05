package com.example.ui.screens

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.NetworkPing
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.SavedServer
import com.example.data.model.UiState
import com.example.data.network.ServerPingStatus
import com.example.ui.NexvoroViewModel
import com.example.ui.components.HonestDisclosureBanner
import com.example.ui.components.NexvoroGlassCard
import com.example.ui.components.NexvoroSectionHeader
import com.example.ui.components.NexvoroStatusBadge
import com.example.ui.theme.NexvoroAmber
import com.example.ui.theme.NexvoroBorder
import com.example.ui.theme.NexvoroCrimson
import com.example.ui.theme.NexvoroCyberPurple
import com.example.ui.theme.NexvoroElectricBlue
import com.example.ui.theme.NexvoroEmerald
import com.example.ui.theme.NexvoroObsidian
import com.example.ui.theme.NexvoroTextMuted
import com.example.ui.theme.NexvoroVoidBlack

@Composable
fun MultiplayerScreen(viewModel: NexvoroViewModel) {
    val serversState by viewModel.savedServers.collectAsStateWithLifecycle()
    val pingMap by viewModel.serverPingMap.collectAsStateWithLifecycle()
    val msAuth by viewModel.msAuthState.collectAsStateWithLifecycle()

    val savedServers = (serversState as? UiState.Success)?.data.orEmpty()
    var selectedCategory by remember { mutableStateOf("ALL") }
    var editingServer by remember { mutableStateOf<SavedServer?>(null) }
    var showServerDialog by remember { mutableStateOf(false) }

    val filteredServers = remember(savedServers, selectedCategory) {
        if (selectedCategory == "ALL") savedServers
        else savedServers.filter { it.category == selectedCategory }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            NexvoroSectionHeader(
                title = "Online Multiplayer",
                subtitle = "Real TCP SLP ping status & server organizer",
                icon = Icons.Default.Public,
                trailing = {
                    Button(
                        onClick = {
                            editingServer = null
                            showServerDialog = true
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NexvoroElectricBlue,
                            contentColor = NexvoroVoidBlack
                        ),
                        modifier = Modifier.testTag("add_server_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add Server", fontWeight = FontWeight.Bold)
                    }
                }
            )
        }

        // Cross-play honest guide
        item {
            HonestDisclosureBanner(
                title = "Java + Bedrock Cross-Play (GeyserMC & Floodgate)",
                body = "Cross-play requires the target Java server to run server-side GeyserMC and Floodgate plugins. Not every Java server supports Bedrock players. Status badges below are ONLY marked Online after an actual live TCP SLP or mcsrvstat.us ping check succeeds.",
                accent = NexvoroCyberPurple
            )
        }

        // Category filters
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("ALL", "SURVIVAL", "SMP", "MINIGAMES", "CROSSPLAY", "PRIVATE").forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat) }
                    )
                }
            }
        }

        // Saved Servers Section
        if (filteredServers.isEmpty()) {
            item {
                NexvoroGlassCard {
                    Text("No saved servers in this category", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Tap 'Add Server' to store your favorite Java or Geyser cross-play servers, or add from the live-pingable Public Explorer below.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(filteredServers, key = { it.id }) { server ->
                val pingKey = "${server.address.trim().lowercase()}:${server.port}"
                val status = pingMap[pingKey]
                ServerCardItem(
                    name = server.name,
                    address = server.address,
                    port = server.port.toInt(),
                    category = server.category,
                    crossPlaySupported = server.crossPlaySupported,
                    bedrockPort = server.bedrockPort.toInt(),
                    notes = server.notes,
                    status = status,
                    hasVerifiedMcAccount = msAuth.activeAccount?.ownsMinecraftJava == true,
                    onPing = { viewModel.pingServer(server.address, server.port.toInt()) },
                    onEdit = {
                        editingServer = server
                        showServerDialog = true
                    },
                    onDelete = { viewModel.deleteMultiplayerServer(server.id) }
                )
            }
        }

        // Public & Cross-Play Server Explorer (Real live ping!)
        item {
            Spacer(Modifier.height(6.dp))
            NexvoroSectionHeader(
                title = "Live Server Explorer",
                subtitle = "Ping real public Java & Geyser servers before saving",
                icon = Icons.Default.Dns
            )
        }

        items(viewModel.curatedDirectoryServers, key = { it.address }) { entry ->
            val pingKey = "${entry.address.trim().lowercase()}:${entry.port}"
            val status = pingMap[pingKey]
            NexvoroGlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(entry.name, style = MaterialTheme.typography.titleMedium)
                            if (entry.crossPlaySupported) {
                                NexvoroStatusBadge("GEYSER CROSS-PLAY", NexvoroCyberPurple, showDot = false)
                            }
                        }
                        Text(
                            "${entry.address}:${entry.port}" + if (entry.crossPlaySupported) " • Bedrock UDP ${entry.bedrockPort}" else "",
                            style = MaterialTheme.typography.labelMedium,
                            color = NexvoroElectricBlue
                        )
                    }
                    PingStatusPill(status)
                }

                Text(entry.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                if (status != null && status.checked && status.online) {
                    Text(
                        "Live: ${status.playersOnline}/${status.playersMax} players • ${status.versionName} • ${status.latencyMs}ms (${status.verificationSource})",
                        style = MaterialTheme.typography.labelMedium,
                        color = NexvoroEmerald
                    )
                } else if (status != null && status.checked && !status.online) {
                    Text(
                        "Check result: ${status.errorMessage ?: "Offline / Unreachable"} (${status.verificationSource})",
                        style = MaterialTheme.typography.labelSmall,
                        color = NexvoroCrimson
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { viewModel.pingServer(entry.address, entry.port) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.NetworkPing, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Check Live Status")
                    }
                    Button(
                        onClick = {
                            viewModel.saveMultiplayerServer(
                                SavedServer(
                                    name = entry.name,
                                    address = entry.address,
                                    port = entry.port.toLong(),
                                    category = entry.category,
                                    crossPlaySupported = entry.crossPlaySupported,
                                    bedrockPort = entry.bedrockPort.toLong(),
                                    notes = entry.notes
                                )
                            )
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save to List")
                    }
                }
            }
        }
    }

    if (showServerDialog) {
        ServerEditorDialog(
            initial = editingServer,
            onDismiss = { showServerDialog = false },
            onSave = { server ->
                viewModel.saveMultiplayerServer(server)
                showServerDialog = false
            }
        )
    }
}

@Composable
private fun ServerCardItem(
    name: String,
    address: String,
    port: Int,
    category: String,
    crossPlaySupported: Boolean,
    bedrockPort: Int,
    notes: String,
    status: ServerPingStatus?,
    hasVerifiedMcAccount: Boolean,
    onPing: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val faviconBitmap = remember(status?.faviconBase64) {
        status?.faviconBase64?.let { dataUri ->
            runCatching {
                val base64Part = dataUri.substringAfter("base64,")
                val bytes = Base64.decode(base64Part, Base64.DEFAULT)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            }.getOrNull()
        }
    }

    NexvoroGlassCard(glowAccent = status?.online == true, accentColor = NexvoroEmerald) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(NexvoroObsidian),
                contentAlignment = Alignment.Center
            ) {
                if (faviconBitmap != null) {
                    Image(
                        bitmap = faviconBitmap,
                        contentDescription = "$name server icon",
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(Icons.Default.Dns, contentDescription = null, tint = NexvoroElectricBlue)
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("$address:$port • $category", style = MaterialTheme.typography.labelMedium, color = NexvoroElectricBlue)
                if (crossPlaySupported) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Default.SwapHoriz, contentDescription = null, tint = NexvoroCyberPurple, modifier = Modifier.size(14.dp))
                        Text("Geyser Cross-Play (Bedrock UDP $bedrockPort)", style = MaterialTheme.typography.labelSmall, color = NexvoroCyberPurple)
                    }
                }
            }
            PingStatusPill(status)
        }

        if (status != null && status.checked && status.online) {
            Surface(
                color = NexvoroObsidian,
                shape = MaterialTheme.shapes.small,
                border = BorderStroke(1.dp, NexvoroBorder)
            ) {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(status.motd, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        "Players: ${status.playersOnline}/${status.playersMax} • ${status.versionName} • ${status.latencyMs}ms • via ${status.verificationSource}",
                        style = MaterialTheme.typography.labelSmall,
                        color = NexvoroEmerald
                    )
                }
            }
        } else if (status != null && status.checked && !status.online) {
            Text(
                "Offline / Unreachable: ${status.errorMessage ?: "No response"}",
                style = MaterialTheme.typography.labelSmall,
                color = NexvoroCrimson
            )
        } else if (notes.isNotBlank()) {
            Text(notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onPing,
                modifier = Modifier.testTag("ping_server_button")
            ) {
                Icon(Icons.Default.NetworkPing, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Live Ping")
            }
            Row {
                IconButton(onClick = onEdit) {
                    Icon(Icons.Default.Edit, contentDescription = "Edit server", tint = NexvoroElectricBlue)
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete server", tint = NexvoroCrimson)
                }
            }
        }

        if (!hasVerifiedMcAccount) {
            Text(
                "Link a verified Microsoft Minecraft: Java Edition account in Hub to authenticate with online-mode servers.",
                style = MaterialTheme.typography.labelSmall,
                color = NexvoroAmber
            )
        }
    }
}

@Composable
private fun PingStatusPill(status: ServerPingStatus?) {
    when {
        status == null -> NexvoroStatusBadge("UNCHECKED", NexvoroTextMuted)
        !status.checked -> NexvoroStatusBadge("PINGING...", NexvoroAmber)
        status.online -> NexvoroStatusBadge("${status.latencyMs}ms ONLINE", NexvoroEmerald)
        else -> NexvoroStatusBadge("OFFLINE", NexvoroCrimson)
    }
}

@Composable
private fun ServerEditorDialog(
    initial: SavedServer?,
    onDismiss: () -> Unit,
    onSave: (SavedServer) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var address by remember { mutableStateOf(initial?.address ?: "") }
    var portStr by remember { mutableStateOf((initial?.port ?: 25565L).toString()) }
    var category by remember { mutableStateOf(initial?.category ?: "SURVIVAL") }
    var crossPlay by remember { mutableStateOf(initial?.crossPlaySupported ?: false) }
    var bedrockPortStr by remember { mutableStateOf((initial?.bedrockPort ?: 19132L).toString()) }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Minecraft Server" else "Edit Server") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(60) },
                    label = { Text("Server Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("server_name_input")
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it.take(120) },
                    label = { Text("Server Address (e.g. play.example.net)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("server_address_input")
                )
                OutlinedTextField(
                    value = portStr,
                    onValueChange = { portStr = it.filter(Char::isDigit).take(5) },
                    label = { Text("Java TCP Port (Default 25565)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("SURVIVAL", "SMP", "MINIGAMES", "CROSSPLAY", "PRIVATE").forEach { cat ->
                        FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat) })
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Server Runs Geyser/Floodgate", style = MaterialTheme.typography.bodyMedium)
                        Text("Only enable if server supports Bedrock cross-play", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = crossPlay, onCheckedChange = { crossPlay = it })
                }
                if (crossPlay) {
                    OutlinedTextField(
                        value = bedrockPortStr,
                        onValueChange = { bedrockPortStr = it.filter(Char::isDigit).take(5) },
                        label = { Text("Bedrock UDP Port (Default 19132)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(200) },
                    label = { Text("Notes (optional)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val port = portStr.toLongOrNull()?.coerceIn(1L, 65535L) ?: 25565L
                    val bPort = bedrockPortStr.toLongOrNull()?.coerceIn(1L, 65535L) ?: 19132L
                    if (address.isNotBlank()) {
                        onSave(
                            SavedServer(
                                id = initial?.id.orEmpty(),
                                name = name.ifBlank { address },
                                address = address.trim(),
                                port = port,
                                category = category,
                                crossPlaySupported = crossPlay,
                                bedrockPort = bPort,
                                notes = notes.trim()
                            )
                        )
                    }
                },
                enabled = address.isNotBlank(),
                modifier = Modifier.testTag("save_server_confirm_button")
            ) {
                Text("Save & Ping")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
