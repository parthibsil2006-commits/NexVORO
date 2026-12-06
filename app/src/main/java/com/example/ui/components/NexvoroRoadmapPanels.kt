package com.example.ui.components

import android.app.KeyguardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.ai.AgentStepStatus
import com.example.data.ai.NexvoroActionType
import com.example.data.ai.NexvoroAgentPlan
import com.example.data.ai.NexvoroPhonePayload
import com.example.data.local.NexvoroMemoryEntity
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.CyberAmber
import com.example.ui.theme.CyberGlassBorder
import com.example.ui.theme.CyberSurfaceElevated
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBlack

data class PendingSensitiveAction(
    val action: NexvoroActionType,
    val title: String,
    val detail: String,
    val phonePayload: NexvoroPhonePayload = NexvoroPhonePayload(),
    val suggestedScheduleHours: Int = 0
)

private val MEMORY_CATEGORIES = listOf("Identity", "Preference", "Routine", "Note")

@Composable
fun NexvoroConfirmationBanner(
    pending: PendingSensitiveAction,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    CyberGlassCard(
        highlighted = true,
        modifier = modifier.padding(horizontal = 14.dp, vertical = 4.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Filled.Warning,
                contentDescription = "Sensitive action confirmation",
                tint = CyberAmber,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Confirm Sensitive Action",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = CyberAmber
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = pending.title,
            style = MaterialTheme.typography.labelLarge,
            color = TextPrimary
        )
        if (pending.detail.isNotBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = pending.detail,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = NeonEmerald, contentColor = VoidBlack),
                modifier = Modifier.weight(1f).testTag("nexvoro_confirm_sensitive_action_btn")
            ) {
                Text("Confirm & Run", fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = onCancel,
                modifier = Modifier.weight(1f).testTag("nexvoro_cancel_sensitive_action_btn")
            ) {
                Text("Cancel", color = AlertCrimson)
            }
        }
    }
}

@Composable
fun NexvoroMemoryPanel(
    memories: List<NexvoroMemoryEntity>,
    onAddMemory: (key: String, category: String, value: String) -> Unit,
    onDeleteMemory: (Long) -> Unit,
    onClearAll: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    var keyInput by remember { mutableStateOf("") }
    var valueInput by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("Preference") }

    CyberGlassCard(
        highlighted = true,
        modifier = modifier.padding(horizontal = 14.dp, vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Memory, contentDescription = null, tint = NeonViolet, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    "Personal Memory (${memories.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = ElectricCyan
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (memories.isNotEmpty()) {
                    OutlinedButton(
                        onClick = onClearAll,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text("Clear", color = AlertCrimson, style = MaterialTheme.typography.labelSmall)
                    }
                }
                IconButton(onClick = onClose, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Filled.Close, contentDescription = "Close memory panel", tint = TextSecondary)
                }
            }
        }
        Text(
            "Saved in Room on your phone. Nexvoro AI uses your name, preferences, and routine in every reply.",
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary
        )
        Spacer(Modifier.height(8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(MEMORY_CATEGORIES) { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { selectedCategory = cat },
                    label = { Text(cat, style = MaterialTheme.typography.labelSmall) }
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = keyInput,
                onValueChange = { keyInput = it },
                placeholder = { Text("Label (e.g. Morning Routine)", style = MaterialTheme.typography.bodySmall) },
                singleLine = true,
                modifier = Modifier.weight(0.45f).testTag("memory_key_input")
            )
            OutlinedTextField(
                value = valueInput,
                onValueChange = { valueInput = it },
                placeholder = { Text("Fact to remember...", style = MaterialTheme.typography.bodySmall) },
                singleLine = true,
                modifier = Modifier.weight(0.55f).testTag("memory_value_input")
            )
        }
        Spacer(Modifier.height(6.dp))
        CyberPrimaryButton(
            text = "Save to Memory",
            icon = Icons.Filled.Add,
            testTag = "memory_save_button",
            onClick = {
                if (valueInput.isNotBlank()) {
                    onAddMemory(keyInput.ifBlank { selectedCategory }, selectedCategory, valueInput)
                    keyInput = ""
                    valueInput = ""
                }
            }
        )
        Spacer(Modifier.height(8.dp))
        if (memories.isEmpty()) {
            Text(
                "No saved facts yet. Say \"Remember that I wake up at 7 AM\" or add one above.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = 180.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(memories, key = { it.id }) { mem ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(CyberSurfaceElevated)
                            .border(1.dp, CyberGlassBorder.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "${mem.category} • ${mem.memoryKey}",
                                style = MaterialTheme.typography.labelSmall,
                                color = ElectricCyan
                            )
                            Text(
                                mem.memoryValue,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextPrimary
                            )
                        }
                        IconButton(onClick = { onDeleteMemory(mem.id) }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete memory", tint = AlertCrimson, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NexvoroAgentPanel(
    activePlan: NexvoroAgentPlan?,
    isPlanning: Boolean,
    onStartGoal: (String) -> Unit,
    onApproveStep: (Int) -> Unit,
    onSkipStep: (Int) -> Unit,
    onClearPlan: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    var goalInput by remember { mutableStateOf("") }

    CyberGlassCard(
        highlighted = true,
        modifier = modifier.padding(horizontal = 14.dp, vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = CyberAmber, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    "Autonomous Agent Tasks",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = CyberAmber
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (activePlan != null) {
                    OutlinedButton(
                        onClick = onClearPlan,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text("Reset", color = TextSecondary, style = MaterialTheme.typography.labelSmall)
                    }
                }
                IconButton(onClick = onClose, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Filled.Close, contentDescription = "Close agent panel", tint = TextSecondary)
                }
            }
        }
        Text(
            "Give a multi-step goal. Nexvoro AI plans steps, runs safe steps automatically, and asks confirmation before sensitive or public actions.",
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = goalInput,
            onValueChange = { goalInput = it },
            placeholder = { Text("Goal (e.g. Research trending Shorts, write script, prepare upload)...", style = MaterialTheme.typography.bodySmall) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("agent_goal_input")
        )
        Spacer(Modifier.height(6.dp))
        CyberPrimaryButton(
            text = "Plan & Run Agent Goal",
            icon = Icons.Filled.PlayArrow,
            isLoading = isPlanning,
            testTag = "agent_run_goal_btn",
            onClick = {
                if (goalInput.isNotBlank()) {
                    onStartGoal(goalInput)
                    goalInput = ""
                }
            }
        )

        if (activePlan != null) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Goal: ${activePlan.goal}",
                style = MaterialTheme.typography.labelLarge,
                color = ElectricCyan
            )
            Text(
                text = activePlan.summary,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
            Spacer(Modifier.height(6.dp))
            LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = 200.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(activePlan.steps, key = { it.index }) { step ->
                    val borderColor = when (step.status) {
                        AgentStepStatus.COMPLETED -> NeonEmerald
                        AgentStepStatus.AWAITING_CONFIRMATION -> CyberAmber
                        AgentStepStatus.RUNNING -> ElectricCyan
                        AgentStepStatus.FAILED -> AlertCrimson
                        else -> CyberGlassBorder.copy(alpha = 0.5f)
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(CyberSurfaceElevated)
                            .border(1.dp, borderColor, RoundedCornerShape(10.dp))
                            .padding(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "${step.index}. ${step.title}",
                                style = MaterialTheme.typography.labelLarge,
                                color = TextPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                step.status.name.replace('_', ' '),
                                style = MaterialTheme.typography.labelSmall,
                                color = borderColor
                            )
                        }
                        if (step.resultSummary.isNotBlank()) {
                            Spacer(Modifier.height(3.dp))
                            Text(step.resultSummary, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                        if (step.status == AgentStepStatus.AWAITING_CONFIRMATION) {
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { onApproveStep(step.index) },
                                    colors = ButtonDefaults.buttonColors(containerColor = NeonEmerald, contentColor = VoidBlack),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                    modifier = Modifier.testTag("agent_approve_step_${step.index}")
                                ) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Approve Step", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = { onSkipStep(step.index) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text("Skip", style = MaterialTheme.typography.labelSmall, color = AlertCrimson)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NexvoroAppLockOverlay(
    useDeviceCredential: Boolean,
    onVerifyPin: (String) -> Boolean,
    onUnlocked: () -> Unit
) {
    val context = LocalContext.current
    var pinInput by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf("") }

    val deviceLockLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == android.app.Activity.RESULT_OK) {
            onUnlocked()
        } else {
            errorText = "Device unlock cancelled. Enter your 4-digit PIN."
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        CyberGlassCard(highlighted = true, modifier = Modifier.fillMaxWidth()) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(ElectricCyan.copy(alpha = 0.16f))
                        .border(1.5.dp, ElectricCyan, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.Lock, contentDescription = "Nexvoro Safety Lock", tint = ElectricCyan, modifier = Modifier.size(30.dp))
                }
                Spacer(Modifier.height(16.dp))
                Text("Nexvoro AI Locked", style = MaterialTheme.typography.headlineSmall, color = TextPrimary)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Enter your private PIN or verify with phone fingerprint / screen lock.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(16.dp))
                OutlinedTextField(
                    value = pinInput,
                    onValueChange = { raw ->
                        val digits = raw.filter { it.isDigit() }.take(6)
                        pinInput = digits
                        errorText = ""
                    },
                    label = { Text("Private PIN") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth().testTag("app_lock_pin_input")
                )
                if (errorText.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(errorText, style = MaterialTheme.typography.labelMedium, color = AlertCrimson)
                }
                Spacer(Modifier.height(14.dp))
                CyberPrimaryButton(
                    text = "Unlock with PIN",
                    testTag = "app_lock_unlock_pin_btn",
                    onClick = {
                        if (onVerifyPin(pinInput)) {
                            onUnlocked()
                        } else {
                            errorText = "Incorrect PIN. Try again."
                            pinInput = ""
                        }
                    }
                )
                if (useDeviceCredential) {
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = {
                            val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
                            @Suppress("DEPRECATION")
                            val intent = km?.createConfirmDeviceCredentialIntent(
                                "Unlock Nexvoro AI",
                                "Confirm your fingerprint, face, or phone screen lock."
                            )
                            if (intent != null) {
                                deviceLockLauncher.launch(intent)
                            } else {
                                errorText = "No phone screen lock configured. Use your PIN above."
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("app_lock_biometric_btn")
                    ) {
                        Icon(Icons.Filled.Fingerprint, contentDescription = null, tint = NeonEmerald, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Use Fingerprint / Phone Lock", color = NeonEmerald)
                    }
                }
            }
        }
    }
}
