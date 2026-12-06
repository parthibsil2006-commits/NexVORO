package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ai.NexvoroSkill
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.CyberAmber
import com.example.ui.theme.CyberGlassBorder
import com.example.ui.theme.CyberMagenta
import com.example.ui.theme.CyberSurfaceElevated
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBlack

private val SKILL_CATEGORIES = listOf("All", "Engineering", "Creative", "Growth", "Research", "Life & Pro", "Custom")

@Composable
fun NexvoroSkillsHubPanel(
    skills: List<NexvoroSkill>,
    disabledSkillIds: Set<String>,
    pinnedSkillIds: Set<String>,
    onToggleEnabled: (String) -> Unit,
    onTogglePinned: (String) -> Unit,
    onRunSamplePrompt: (NexvoroSkill) -> Unit,
    onCreateCustomSkill: (name: String, category: String, tagline: String, triggersCsv: String, body: String) -> Unit,
    onDeleteCustomSkill: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedCategory by remember { mutableStateOf("All") }
    var searchQuery by remember { mutableStateOf("") }
    var expandedMarkdownId by remember { mutableStateOf<String?>(null) }
    var showCreateForm by remember { mutableStateOf(false) }

    var newName by remember { mutableStateOf("") }
    var newCategory by remember { mutableStateOf("Custom") }
    var newTagline by remember { mutableStateOf("") }
    var newTriggers by remember { mutableStateOf("") }
    var newBody by remember { mutableStateOf("") }

    val enabledCount = skills.count { it.id !in disabledSkillIds }
    val filteredSkills = remember(skills, selectedCategory, searchQuery) {
        skills.filter { skill ->
            val catMatch = selectedCategory == "All" ||
                (selectedCategory == "Custom" && skill.isCustom) ||
                skill.category.equals(selectedCategory, ignoreCase = true)
            val q = searchQuery.trim()
            val qMatch = q.isBlank() ||
                skill.name.contains(q, ignoreCase = true) ||
                skill.tagline.contains(q, ignoreCase = true) ||
                skill.triggers.any { it.contains(q, ignoreCase = true) }
            catMatch && qMatch
        }
    }

    CyberGlassCard(
        highlighted = true,
        modifier = modifier.padding(horizontal = 14.dp, vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Bolt,
                        contentDescription = null,
                        tint = NeonEmerald,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "NEXVORO SKILL.md MATRIX (${skills.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = ElectricCyan
                    )
                }
                Text(
                    text = "$enabledCount/${skills.size} active • ${pinnedSkillIds.size} pinned • Claude-style auto-routing",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                OutlinedButton(
                    onClick = { showCreateForm = !showCreateForm },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                    modifier = Modifier.testTag("nexvoro_add_custom_skill_btn")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, tint = NeonEmerald, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(3.dp))
                    Text("New Skill", color = NeonEmerald, style = MaterialTheme.typography.labelSmall)
                }
                IconButton(onClick = onClose, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Filled.Close, contentDescription = "Close Skills Hub", tint = TextSecondary)
                }
            }
        }

        AnimatedVisibility(visible = showCreateForm) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(VoidBlack.copy(alpha = 0.7f))
                    .border(1.dp, NeonEmerald.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    "Author Custom SKILL.md File",
                    style = MaterialTheme.typography.labelLarge,
                    color = NeonEmerald
                )
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    placeholder = { Text("Skill name (e.g. Bengali Rap & Hook Writer)", style = MaterialTheme.typography.bodySmall) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("custom_skill_name_input")
                )
                OutlinedTextField(
                    value = newTagline,
                    onValueChange = { newTagline = it },
                    placeholder = { Text("Short tagline (what it masters)", style = MaterialTheme.typography.bodySmall) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = newTriggers,
                    onValueChange = { newTriggers = it },
                    placeholder = { Text("Trigger keywords (comma-separated, e.g. rap, lyrics, rhyme)", style = MaterialTheme.typography.bodySmall) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = newBody,
                    onValueChange = { newBody = it },
                    placeholder = { Text("SKILL.md rules & checklist for NEXVORO to follow...", style = MaterialTheme.typography.bodySmall) },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth().testTag("custom_skill_body_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CyberPrimaryButton(
                        text = "Save SKILL.md",
                        testTag = "custom_skill_save_btn",
                        onClick = {
                            onCreateCustomSkill(newName, newCategory, newTagline, newTriggers, newBody)
                            if (newName.trim().length >= 2 && newBody.trim().length >= 10) {
                                newName = ""
                                newTagline = ""
                                newTriggers = ""
                                newBody = ""
                                showCreateForm = false
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(onClick = { showCreateForm = false }) {
                        Text("Cancel", color = TextSecondary)
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search 16+ skills (coding, video, math, SEO, cyber...)", style = MaterialTheme.typography.bodySmall) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("nexvoro_skills_search_input")
        )

        Spacer(Modifier.height(6.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(SKILL_CATEGORIES) { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { selectedCategory = cat },
                    label = { Text(cat, style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ElectricCyan.copy(alpha = 0.22f),
                        selectedLabelColor = ElectricCyan
                    )
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 280.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(filteredSkills, key = { it.id }) { skill ->
                val isEnabled = skill.id !in disabledSkillIds
                val isPinned = skill.id in pinnedSkillIds
                val isMdOpen = expandedMarkdownId == skill.id

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (isPinned) ElectricBlue.copy(alpha = 0.2f)
                            else CyberSurfaceElevated.copy(alpha = 0.85f)
                        )
                        .border(
                            1.dp,
                            when {
                                isPinned -> NeonEmerald
                                isEnabled -> CyberGlassBorder.copy(alpha = 0.65f)
                                else -> CyberGlassBorder.copy(alpha = 0.25f)
                            },
                            RoundedCornerShape(12.dp)
                        )
                        .padding(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = skill.name,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isEnabled) TextPrimary else TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (skill.requiresDeepReasoning) {
                                    Text(
                                        text = "DEEP",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CyberAmber,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(CyberAmber.copy(alpha = 0.16f))
                                            .padding(horizontal = 5.dp, vertical = 1.dp)
                                    )
                                }
                            }
                            Text(
                                text = "${skill.category} • ${skill.sourcePath}",
                                style = MaterialTheme.typography.labelSmall,
                                color = ElectricCyan,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (skill.tagline.isNotBlank()) {
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = skill.tagline,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Spacer(Modifier.width(6.dp))
                        Switch(
                            checked = isEnabled,
                            onCheckedChange = { onToggleEnabled(skill.id) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = VoidBlack,
                                checkedTrackColor = NeonEmerald
                            ),
                            modifier = Modifier.testTag("skill_toggle_${skill.id}")
                        )
                    }

                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isPinned) NeonEmerald.copy(alpha = 0.22f) else VoidBlack.copy(alpha = 0.45f))
                                .clickable { onTogglePinned(skill.id) }
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                                contentDescription = "Pin skill",
                                tint = if (isPinned) NeonEmerald else TextSecondary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (isPinned) "Pinned" else "Pin",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isPinned) NeonEmerald else TextSecondary
                            )
                        }

                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(VoidBlack.copy(alpha = 0.45f))
                                .clickable {
                                    expandedMarkdownId = if (isMdOpen) null else skill.id
                                }
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Description,
                                contentDescription = "View SKILL.md",
                                tint = NeonViolet,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (isMdOpen) "Hide .md" else "SKILL.md",
                                style = MaterialTheme.typography.labelSmall,
                                color = NeonViolet
                            )
                        }

                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(ElectricCyan.copy(alpha = 0.16f))
                                .clickable { onRunSamplePrompt(skill) }
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = "Run skill demo",
                                tint = ElectricCyan,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(2.dp))
                            Text(
                                text = "Use Now",
                                style = MaterialTheme.typography.labelSmall,
                                color = ElectricCyan
                            )
                        }

                        if (skill.isCustom) {
                            Spacer(Modifier.weight(1f))
                            IconButton(
                                onClick = { onDeleteCustomSkill(skill.id) },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Delete,
                                    contentDescription = "Delete custom skill",
                                    tint = AlertCrimson,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    AnimatedVisibility(visible = isMdOpen) {
                        Text(
                            text = skill.rawMarkdown,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            color = CyberMagenta.copy(alpha = 0.92f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(VoidBlack.copy(alpha = 0.85f))
                                .border(1.dp, NeonViolet.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                                .padding(8.dp)
                        )
                    }
                }
            }
        }
    }
}
