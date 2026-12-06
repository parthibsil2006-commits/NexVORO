package com.example.data.ai

import android.content.Context
import android.util.Log
import java.io.File

private const val SKILL_TAG = "NexvoroSkillRegistry"
private const val SKILLS_ASSET_ROOT = "nexvoro_skills"
private const val CUSTOM_SKILLS_DIR = "nexvoro_custom_skills"

data class NexvoroSkill(
    val id: String,
    val name: String,
    val category: String,
    val tagline: String,
    val triggers: List<String>,
    val requiresDeepReasoning: Boolean,
    val samplePrompt: String,
    val markdownBody: String,
    val rawMarkdown: String,
    val sourcePath: String,
    val isCustom: Boolean = false
)

class NexvoroSkillRegistry(private val context: Context) {

    @Volatile
    private var cachedSkills: List<NexvoroSkill>? = null

    fun loadAllSkills(forceReload: Boolean = false): List<NexvoroSkill> {
        if (!forceReload) {
            cachedSkills?.let { return it }
        }
        val loaded = mutableListOf<NexvoroSkill>()

        // 1. Load bundled Claude-style SKILL.md playbooks from assets/nexvoro_skills/
        runCatching {
            val folders = context.assets.list(SKILLS_ASSET_ROOT)?.sorted().orEmpty()
            for (folder in folders) {
                val assetPath = "$SKILLS_ASSET_ROOT/$folder/SKILL.md"
                runCatching {
                    val raw = context.assets.open(assetPath).bufferedReader(Charsets.UTF_8).use { it.readText() }
                    parseSkillMarkdown(raw = raw, sourcePath = assetPath, isCustom = false)?.let { loaded.add(it) }
                }.onFailure { err ->
                    Log.w(SKILL_TAG, "Skipped invalid asset skill $assetPath: ${err.message}")
                }
            }
        }.onFailure { err ->
            Log.e(SKILL_TAG, "Failed listing bundled skills", err)
        }

        // 2. Load any custom SKILL.md playbooks authored by PS PARTHIB in internal storage
        runCatching {
            val customRoot = File(context.filesDir, CUSTOM_SKILLS_DIR)
            if (customRoot.exists() && customRoot.isDirectory) {
                customRoot.listFiles()?.sortedBy { it.name }?.forEach { dir ->
                    val skillFile = File(dir, "SKILL.md")
                    if (skillFile.exists() && skillFile.isFile) {
                        runCatching {
                            val raw = skillFile.readText(Charsets.UTF_8)
                            parseSkillMarkdown(
                                raw = raw,
                                sourcePath = "custom/${dir.name}/SKILL.md",
                                isCustom = true
                            )?.let { loaded.add(it) }
                        }
                    }
                }
            }
        }

        cachedSkills = loaded
        return loaded
    }

    fun saveCustomSkill(
        name: String,
        category: String,
        tagline: String,
        triggersCsv: String,
        instructionsBody: String,
        deepReasoning: Boolean = true
    ): Result<NexvoroSkill> = runCatching {
        val cleanName = name.trim().take(60)
        require(cleanName.length >= 2) { "Skill name must be at least 2 characters." }
        val cleanBody = instructionsBody.trim()
        require(cleanBody.length >= 10) { "Skill instructions must be at least 10 characters." }

        val slug = cleanName.lowercase()
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
            .ifBlank { "custom-skill-${System.currentTimeMillis()}" }
        val id = "custom-$slug"
        val cleanCategory = category.trim().ifBlank { "Custom" }
        val cleanTagline = tagline.trim().ifBlank { "Custom PS PARTHIB skill playbook" }
        val cleanTriggers = triggersCsv.split(",")
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .ifEmpty { listOf(cleanName.lowercase()) }
            .joinToString(", ")

        val rawMd = """
            ---
            id: $id
            name: $cleanName
            category: $cleanCategory
            tagline: $cleanTagline
            triggers: $cleanTriggers
            deep_reasoning: $deepReasoning
            sample_prompt: Use my $cleanName skill to help me right now.
            ---

            # $cleanName

            $cleanBody
        """.trimIndent()

        val dir = File(File(context.filesDir, CUSTOM_SKILLS_DIR), slug).apply { mkdirs() }
        val outFile = File(dir, "SKILL.md")
        outFile.writeText(rawMd, Charsets.UTF_8)
        cachedSkills = null
        parseSkillMarkdown(rawMd, "custom/$slug/SKILL.md", isCustom = true)
            ?: error("Could not parse saved SKILL.md")
    }

    fun deleteCustomSkill(skillId: String): Boolean {
        val slug = skillId.removePrefix("custom-")
        val dir = File(File(context.filesDir, CUSTOM_SKILLS_DIR), slug)
        val deleted = if (dir.exists()) dir.deleteRecursively() else false
        cachedSkills = null
        return deleted
    }

    /**
     * Automatically selects the 1-3 most relevant SKILL.md playbooks for any prompt,
     * respecting user-pinned skills, disabled skills, Pro Coding mode, and attachments.
     */
    fun selectActiveSkills(
        query: String,
        disabledSkillIds: Set<String>,
        pinnedSkillIds: Set<String>,
        proCodingMode: Boolean,
        hasAttachment: Boolean,
        maxSkills: Int = 3
    ): List<NexvoroSkill> {
        val allEnabled = loadAllSkills().filter { it.id !in disabledSkillIds }
        if (allEnabled.isEmpty()) return emptyList()

        val lower = query.lowercase()
        val chosen = linkedMapOf<String, NexvoroSkill>()

        // 1. Always include user-pinned skills first (up to 2)
        for (skill in allEnabled) {
            if (skill.id in pinnedSkillIds && chosen.size < 2) {
                chosen[skill.id] = skill
            }
        }

        // 2. Score remaining skills by trigger relevance & context signals
        val scored = allEnabled
            .filter { it.id !in chosen }
            .map { skill ->
                var score = 0
                for (trigger in skill.triggers) {
                    val t = trigger.lowercase()
                    if (t.isNotBlank() && t in lower) {
                        // Longer specific triggers carry higher weight
                        score += if (t.length >= 6) 4 else 2
                    }
                }
                if (proCodingMode && (skill.id == "principal-coder" || skill.id == "debugger-bug-hunter")) {
                    score += 6
                }
                if (hasAttachment && (skill.id == "debugger-bug-hunter" || skill.id == "ui-ux-design-director")) {
                    score += 2
                }
                skill to score
            }
            .filter { it.second > 0 }
            .sortedByDescending { it.second }

        for ((skill, _) in scored) {
            if (chosen.size >= maxSkills) break
            chosen[skill.id] = skill
        }

        return chosen.values.toList()
    }

    fun buildPromptInjectionBlock(activeSkills: List<NexvoroSkill>): String {
        if (activeSkills.isEmpty()) return ""
        val sb = StringBuilder()
        sb.appendLine("ACTIVE NEXVORO SKILL.MD PLAYBOOKS (${activeSkills.size} LOADED — FOLLOW THESE SPECIALIST RULES STRICTLY):")
        activeSkills.forEachIndexed { index, skill ->
            sb.appendLine()
            sb.appendLine("### [SKILL ${index + 1}: ${skill.name} (${skill.sourcePath})]")
            sb.appendLine(skill.markdownBody.take(1500))
        }
        return sb.toString().trim()
    }

    private fun parseSkillMarkdown(
        raw: String,
        sourcePath: String,
        isCustom: Boolean
    ): NexvoroSkill? {
        val normalized = raw.replace("\r\n", "\n").trim()
        if (!normalized.startsWith("---")) return null
        val closingIdx = normalized.indexOf("\n---", startIndex = 3)
        if (closingIdx <= 3) return null

        val frontmatterBlock = normalized.substring(3, closingIdx).trim()
        val body = normalized.substring(closingIdx + 4).trim()

        val fields = mutableMapOf<String, String>()
        frontmatterBlock.lines().forEach { line ->
            val sep = line.indexOf(':')
            if (sep > 0) {
                val key = line.substring(0, sep).trim().lowercase()
                val value = line.substring(sep + 1).trim().removeSurrounding("\"").removeSurrounding("'")
                fields[key] = value
            }
        }

        val id = fields["id"]?.ifBlank { null } ?: return null
        val name = fields["name"]?.ifBlank { null } ?: return null
        val category = fields["category"]?.ifBlank { null } ?: "General"
        val tagline = fields["tagline"].orEmpty()
        val triggers = fields["triggers"]
            .orEmpty()
            .split(",")
            .map { it.trim() }
            .filter { it.isNotBlank() }
        val deepReasoning = fields["deep_reasoning"]?.equals("true", ignoreCase = true) == true
        val samplePrompt = fields["sample_prompt"].orEmpty().ifBlank { "Use $name to help me." }

        return NexvoroSkill(
            id = id,
            name = name,
            category = category,
            tagline = tagline,
            triggers = triggers,
            requiresDeepReasoning = deepReasoning,
            samplePrompt = samplePrompt,
            markdownBody = body,
            rawMarkdown = normalized,
            sourcePath = sourcePath,
            isCustom = isCustom
        )
    }
}
