package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.CommentaryLanguage
import com.example.data.local.UserSettings
import com.example.data.media.formatFileSize
import com.example.ui.NexvoroViewModel
import com.example.ui.components.CyberBadgePill
import com.example.ui.components.CyberGlassCard
import com.example.ui.components.CyberPrimaryButton
import com.example.ui.components.NexvoroTopBar
import com.example.ui.theme.CyberAmber
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBlack

@Composable
fun SubscriptionScreen(
    viewModel: NexvoroViewModel,
    contentPadding: PaddingValues
) {
    val settings by viewModel.userSettings.collectAsStateWithLifecycle()
    val googleAccount by viewModel.signedInGoogleAccount.collectAsStateWithLifecycle()
    val isFounder = googleAccount?.isFounderAdmin == true

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack)
            .padding(contentPadding)
    ) {
        NexvoroTopBar(
            title = "Free & Pro Plans",
            subtitle = if (isFounder) "Founder Admin • Free Unlimited Active" else "Subscription Plans • Google Play Verified",
            showBack = true,
            onBack = { viewModel.navigateBack() }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (isFounder) {
                item {
                    CyberGlassCard(highlighted = true) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("FOUNDER ADMIN PASS", style = MaterialTheme.typography.titleLarge, color = NeonEmerald)
                            CyberBadgePill(label = "FREE UNLIMITED", accentColor = NeonEmerald)
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Verified Owner Gmail (${googleAccount?.email}) is active. All Pro Coding, Viral Trend Auto-Edit, AI Image & Video Studio, 18+ Mature Creator Roast/SFX tools, and exclusive Founder Admin controls are unlocked free forever.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary
                        )
                    }
                }
            }

            // Current Active Plan (FREE)
            item {
                CyberGlassCard(highlighted = !isFounder) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(if (isFounder) "FREE TIER (STANDARD USERS)" else "FREE TIER (ACTIVE)", style = MaterialTheme.typography.titleLarge, color = ElectricCyan)
                        CyberBadgePill(label = "₹0 / $0 Forever", accentColor = NeonEmerald)
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "• Full on-device Media3 video editing (trim, cut, join, speed, zoom, overlays, color grading, MP4 export)\n" +
                            "• Up to ${UserSettings.FREE_DAILY_AI_LIMIT} Gemini AI video analyses per day (Used today: ${settings.aiAnalysesUsedToday})\n" +
                            "• Up to ${UserSettings.FREE_DAILY_SHORTS_LIMIT} vertical 9:16 Shorts exports per day (Used today: ${settings.shortsExportedToday})\n" +
                            "• NEXVORO AI Voice & Text Chat + Pro Coding + Live News Research\n" +
                            "• 1280×720 Thumbnail Studio & Original Procedural SFX Library",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }

            // Planned PRO & 18+ Mature Creator Tier (Honest Billing Disclosure)
            item {
                CyberGlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.WorkspacePremium, contentDescription = null, tint = CyberAmber)
                            Spacer(Modifier.width(8.dp))
                            Text("NEXVORO PRO", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                        }
                        CyberBadgePill(label = "₹299/mo • $3.99/mo", accentColor = CyberAmber)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Auto-Renewing Monthly Creator Subscription (cancel anytime via Google Play):\n" +
                            "• Unlimited Viral Trend Scene-Aware Auto-Edit & Web Filter/Meme Packs\n" +
                            "• Priority AI Image & 3-Scene AI Video MP4 Generation\n" +
                            "• Unlimited 9:16 Shorts exports & deep Pro Coding Architect sessions\n" +
                            "• Age-Verified 18+ Mature Creator Roast Comedy & Censor-Bleep SFX Pack (strictly lawful, non-explicit creator content)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(Icons.Filled.Lock, contentDescription = null, tint = NeonViolet, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "Billing Honesty Notice: Paid Pro activation requires Google Play Billing tied to your published Google Play Console merchant account. NEXVORO never fakes Pro status without verified payment.",
                            style = MaterialTheme.typography.labelMedium,
                            color = NeonViolet
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    viewModel: NexvoroViewModel,
    contentPadding: PaddingValues
) {
    val settings by viewModel.userSettings.collectAsStateWithLifecycle()
    val cacheBytes by viewModel.cacheSizeBytes.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack)
            .padding(contentPadding)
    ) {
        NexvoroTopBar(
            title = "Settings",
            subtitle = "Engine Preferences, Storage & Privacy",
            showBack = true,
            onBack = { viewModel.navigateBack() }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                CyberGlassCard {
                    Text("Default Export Resolution", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("720p", "1080p").forEach { q ->
                            FilterChip(
                                selected = settings.defaultExportQuality == q,
                                onClick = { viewModel.updateDefaultExportQuality(q) },
                                label = { Text(q) }
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Text("Default AI Commentary & SEO Language", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CommentaryLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = settings.preferredLanguage == lang,
                                onClick = { viewModel.updatePreferredLanguage(lang) },
                                label = { Text(lang.displayName) }
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        "AI Keyframe Sample Density: ${settings.autoFrameSampleCount} frames per scan",
                        style = MaterialTheme.typography.titleMedium,
                        color = ElectricCyan
                    )
                    Text(
                        "Higher frame counts give richer context for 20–60 min gameplay videos while using more network data.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    Slider(
                        value = settings.autoFrameSampleCount.toFloat(),
                        onValueChange = { viewModel.updateFrameSampleCount(it.toInt()) },
                        valueRange = 4f..12f,
                        steps = 7
                    )
                }
            }

            item {
                CyberGlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Temporary Cache", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text("Currently using ${formatFileSize(cacheBytes)}", style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
                        }
                        OutlinedButton(
                            onClick = { viewModel.clearCache() },
                            modifier = Modifier.testTag("settings_clear_cache_button")
                        ) {
                            Icon(Icons.Filled.CleaningServices, contentDescription = null, tint = NeonEmerald, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Clear Cache", color = NeonEmerald)
                        }
                    }
                }
            }

            item {
                var newPin by remember { mutableStateOf("") }
                CyberGlassCard(highlighted = settings.appLockEnabled) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Security, contentDescription = null, tint = ElectricCyan)
                        Spacer(Modifier.width(8.dp))
                        Text("Safety PIN & Fingerprint Lock", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (settings.appLockEnabled) {
                            "App Lock is ON — Nexvoro AI requires your private PIN or phone fingerprint / screen lock on open."
                        } else {
                            "Protect your private memories, chats, and phone commands with a 4–6 digit PIN + phone fingerprint lock."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Spacer(Modifier.height(10.dp))
                    if (settings.appLockEnabled) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { viewModel.lockAppNow() },
                                modifier = Modifier.weight(1f).testTag("settings_lock_now_btn")
                            ) {
                                Text("Lock Now", color = ElectricCyan)
                            }
                            OutlinedButton(
                                onClick = { viewModel.disableAppLock() },
                                modifier = Modifier.weight(1f).testTag("settings_disable_lock_btn")
                            ) {
                                Text("Disable Lock", color = com.example.ui.theme.AlertCrimson)
                            }
                        }
                    } else {
                        androidx.compose.material3.OutlinedTextField(
                            value = newPin,
                            onValueChange = { raw -> newPin = raw.filter { it.isDigit() }.take(6) },
                            placeholder = { Text("Enter 4-6 digit PIN") },
                            singleLine = true,
                            visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                keyboardType = androidx.compose.ui.text.input.KeyboardType.NumberPassword
                            ),
                            modifier = Modifier.fillMaxWidth().testTag("settings_set_pin_input")
                        )
                        Spacer(Modifier.height(8.dp))
                        CyberPrimaryButton(
                            text = "Enable PIN + Fingerprint Lock",
                            testTag = "settings_enable_lock_btn",
                            onClick = {
                                viewModel.enableAppLock(newPin, useDeviceCredential = true)
                                if (newPin.length >= 4) newPin = ""
                            }
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { viewModel.clearAllPrivateMemoryAndChats() },
                        modifier = Modifier.fillMaxWidth().testTag("settings_clear_private_data_btn")
                    ) {
                        Text("Clear Private Memory & Chat History", color = com.example.ui.theme.AlertCrimson)
                    }
                }
            }

            item {
                CyberGlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Security, contentDescription = null, tint = NeonEmerald)
                        Spacer(Modifier.width(8.dp))
                        Text("Privacy & Permissions Transparency", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "• Zero broad storage permissions: Uses Android Photo Picker & SAF so NEXVORO only reads files you explicitly pick.\n" +
                            "• Memories & chat logs stay private on your phone in local Room storage.\n" +
                            "• Sensitive phone actions (calls, messages, emails, public uploads, deletes) always ask your confirmation first.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }
        }
    }
}

@Composable
fun HelpAndSupportScreen(
    viewModel: NexvoroViewModel,
    contentPadding: PaddingValues
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack)
            .padding(contentPadding)
    ) {
        NexvoroTopBar(
            title = "Help & Support",
            subtitle = "NEXVORO AI • Architecture & Mobile Guide",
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
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Person, contentDescription = null, tint = ElectricCyan)
                        Spacer(Modifier.width(8.dp))
                        Text("Developer & Owner: PS PARTHIB", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "NEXVORO AI — YOUR GAMEPLAY. YOUR STORY. YOUR GROWTH.\nBuilt mobile-first & serverless-first for creators working purely from an Android phone with zero PC or VPS.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }

            item {
                CyberGlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = NeonEmerald)
                        Spacer(Modifier.width(8.dp))
                        Text("Tips for 20-Min, 30-Min & 1-Hour Videos", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "1. Ensure at least 2× the input video file size is free in phone storage before exporting.\n" +
                            "2. Use 720p export for 30–60 minute recordings on mid-range phones to keep hardware encoding fast and cool.\n" +
                            "3. Run AI Video Analysis first to cut boring loot/lobby sections so your exported MP4 is shorter and punchier.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }

            item {
                CyberGlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Info, contentDescription = null, tint = NeonViolet)
                        Spacer(Modifier.width(8.dp))
                        Text("External Services & Cost Honesty", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "• Video Editing, SFX Synthesis, Thumbnail PNG Rendering, Room Projects: 100% On-Device & Free (works offline).\n" +
                            "• Gemini AI (Analysis, Hinglish Commentary, SEO, Memes, Coaching): Powered by Firebase AI Logic (free tier has rate limits; internet required).\n" +
                            "• YouTube Channel Manager & Analytics: Uses official Google OAuth 2.0 + YouTube Data API v3 / Analytics API v2 (free daily API quota; requires configuring YOUTUBE_OAUTH_CLIENT_ID in AI Studio Secrets for one-tap browser OAuth).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }
        }
    }
}
