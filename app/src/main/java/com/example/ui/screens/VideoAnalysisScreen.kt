package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.media.formatTimecode
import com.example.ui.AnalysisUiState
import com.example.ui.AppScreen
import com.example.ui.NexvoroViewModel
import com.example.ui.components.CyberBadgePill
import com.example.ui.components.CyberGlassCard
import com.example.ui.components.CyberPrimaryButton
import com.example.ui.components.NexvoroTopBar
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.CyberAmber
import com.example.ui.theme.CyberMagenta
import com.example.ui.theme.CyberSurfaceElevated
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBlack

@Composable
fun VideoAnalysisScreen(
    viewModel: NexvoroViewModel,
    contentPadding: PaddingValues
) {
    val activeProject by viewModel.activeProject.collectAsStateWithLifecycle()
    val analysisState by viewModel.analysisState.collectAsStateWithLifecycle()
    val moments by viewModel.activeMoments.collectAsStateWithLifecycle()
    val settings by viewModel.userSettings.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack)
            .padding(contentPadding)
    ) {
        NexvoroTopBar(
            title = "AI Video Analysis",
            subtitle = "Frame Sampling + Audio Energy + Gemini Multimodal",
            showBack = true,
            onBack = { viewModel.navigateBack() }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                CyberGlassCard(highlighted = true) {
                    if (activeProject == null) {
                        Text("No Active Gameplay Project", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Import a gameplay recording first so NEXVORO AI can extract keyframes, profile audio spikes, and locate clutches or boring gaps.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                        Spacer(Modifier.height(12.dp))
                        CyberPrimaryButton(
                            text = "Import Gameplay Video",
                            testTag = "analysis_import_button",
                            onClick = { viewModel.navigateTo(AppScreen.IMPORT_GAMEPLAY) }
                        )
                    } else {
                        val proj = activeProject!!
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(proj.title, style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                                Text(
                                    "${proj.gameCategory} • ${formatTimecode(proj.totalDurationMs)} • Sampling ${settings.autoFrameSampleCount} keyframes",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ElectricCyan
                                )
                            }
                            CyberBadgePill(label = "ONLINE AI", accentColor = NeonViolet)
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.Top) {
                            Icon(Icons.Filled.Info, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "Honest Sampling Notice: NEXVORO extracts ${settings.autoFrameSampleCount} evenly spaced keyframes + on-device audio energy spikes and sends them to Gemini AI (requires internet). It does not watch every individual frame.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                        CyberPrimaryButton(
                            text = "Run Smart Gameplay Analysis",
                            icon = Icons.Filled.AutoAwesome,
                            isLoading = analysisState is AnalysisUiState.Running,
                            testTag = "run_ai_analysis_button",
                            onClick = { viewModel.runSmartVideoAnalysis() }
                        )
                    }
                }
            }

            when (val st = analysisState) {
                is AnalysisUiState.Running -> {
                    item {
                        CyberGlassCard {
                            Text(st.stage, style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                            Spacer(Modifier.height(10.dp))
                            LinearProgressIndicator(
                                progress = { st.progress.coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(6.dp)),
                                color = ElectricCyan,
                                trackColor = CyberSurfaceElevated
                            )
                            Spacer(Modifier.height(6.dp))
                            Text("${(st.progress * 100).toInt()}% completed", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                        }
                    }
                }
                is AnalysisUiState.Completed -> {
                    item {
                        CyberGlassCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = NeonEmerald)
                                Spacer(Modifier.width(8.dp))
                                Text("Analysis Complete (${st.framesSampled} frames sampled)", style = MaterialTheme.typography.titleMedium, color = NeonEmerald)
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(st.scopeNote, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        }
                    }
                }
                is AnalysisUiState.Error -> {
                    item {
                        CyberGlassCard {
                            Row(verticalAlignment = Alignment.Top) {
                                Icon(Icons.Filled.Warning, contentDescription = null, tint = AlertCrimson)
                                Spacer(Modifier.width(8.dp))
                                Text(st.message, style = MaterialTheme.typography.bodyMedium, color = AlertCrimson)
                            }
                        }
                    }
                }
                AnalysisUiState.Idle -> Unit
            }

            if (moments.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Detected Moments (${moments.size})", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                        OutlinedButton(
                            onClick = { viewModel.applyApprovedMomentsToTimeline() },
                            modifier = Modifier.testTag("apply_moments_to_timeline_button")
                        ) {
                            Icon(Icons.Filled.ContentCut, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Build Highlight Cut", color = ElectricCyan)
                        }
                    }
                }

                items(moments, key = { it.id }) { moment ->
                    val badgeColor = when (moment.category) {
                        "VICTORY", "HIGHLIGHT" -> NeonEmerald
                        "FUNNY" -> CyberAmber
                        "SUSPENSE" -> NeonViolet
                        "DEFEAT" -> CyberMagenta
                        "BORING" -> AlertCrimson
                        else -> ElectricCyan
                    }
                    CyberGlassCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                CyberBadgePill(label = moment.category, accentColor = badgeColor)
                                Text(
                                    "${formatTimecode(moment.timestampMs)} – ${formatTimecode(moment.endTimestampMs)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ElectricCyan
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "${(moment.confidence * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                                Spacer(Modifier.width(6.dp))
                                Switch(
                                    checked = moment.isApproved,
                                    onCheckedChange = { viewModel.toggleMomentApproved(moment) },
                                    colors = SwitchDefaults.colors(checkedThumbColor = VoidBlack, checkedTrackColor = ElectricCyan)
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(moment.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Spacer(Modifier.height(4.dp))
                        Text(moment.reason, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        if (moment.suggestedMeme.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text("Meme Idea: ${moment.suggestedMeme}", style = MaterialTheme.typography.labelMedium, color = CyberAmber)
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(onClick = {
                                    viewModel.adjustMomentTimestamps(moment, (moment.timestampMs - 3000L).coerceAtLeast(0L), moment.endTimestampMs)
                                }) {
                                    Text("-3s Start", style = MaterialTheme.typography.labelSmall)
                                }
                                OutlinedButton(onClick = {
                                    viewModel.adjustMomentTimestamps(moment, moment.timestampMs, moment.endTimestampMs + 3000L)
                                }) {
                                    Text("+3s End", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            IconButton(onClick = { viewModel.deleteMoment(moment.id) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Remove moment", tint = AlertCrimson)
                            }
                        }
                    }
                }
            }
        }
    }
}
