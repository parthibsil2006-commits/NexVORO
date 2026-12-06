package com.example.data.media

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.AlarmClock
import android.provider.CalendarContract
import java.security.MessageDigest
import java.util.Locale

/**
 * Executes real Android phone commands via official, zero-dangerous-permission system Intents:
 * - Launch installed apps by name
 * - Set alarms and countdown timers
 * - Create calendar events
 * - Open dialer / SMS / email composer (ALWAYS gated behind user confirmation in ViewModel)
 */
class NexvoroPhoneController(private val context: Context) {

    fun openAppByName(requestedName: String): Result<String> = runCatching {
        val clean = requestedName.trim()
        require(clean.isNotBlank()) { "Tell me which app to open." }

        val pm = context.packageManager
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = pm.queryIntentActivities(launcherIntent, 0)

        val lower = clean.lowercase(Locale.ROOT)
        // Common shorthand aliases for Indian & global apps
        val aliasMap = mapOf(
            "yt" to "youtube",
            "youtube" to "youtube",
            "wa" to "whatsapp",
            "whatsapp" to "whatsapp",
            "insta" to "instagram",
            "instagram" to "instagram",
            "chrome" to "chrome",
            "camera" to "camera",
            "settings" to "settings",
            "calculator" to "calculator",
            "maps" to "maps",
            "gmail" to "gmail",
            "spotify" to "spotify",
            "play store" to "play store",
            "clock" to "clock",
            "calendar" to "calendar"
        )
        val target = aliasMap[lower] ?: lower

        val matched = apps.firstOrNull { info ->
            val label = info.loadLabel(pm).toString().lowercase(Locale.ROOT)
            label == target
        } ?: apps.firstOrNull { info ->
            val label = info.loadLabel(pm).toString().lowercase(Locale.ROOT)
            label.contains(target) || info.activityInfo.packageName.lowercase(Locale.ROOT).contains(target.replace(" ", ""))
        }

        if (matched == null) {
            error("Could not find an app named \"$clean\" installed on this phone.")
        }

        val launch = pm.getLaunchIntentForPackage(matched.activityInfo.packageName)
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ?: error("Android blocked launching ${matched.loadLabel(pm)}.")
        context.startActivity(launch)
        "Opening ${matched.loadLabel(pm)} now."
    }

    fun setAlarm(hour: Int, minute: Int, label: String): Result<String> = runCatching {
        val h = hour.coerceIn(0, 23)
        val m = minute.coerceIn(0, 59)
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, h)
            putExtra(AlarmClock.EXTRA_MINUTES, m)
            putExtra(AlarmClock.EXTRA_MESSAGE, label.ifBlank { "Nexvoro Alarm" })
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        val timeText = String.format(Locale.US, "%02d:%02d", h, m)
        "Alarm set for $timeText (${label.ifBlank { "Nexvoro Alarm" }})."
    }

    fun setTimer(seconds: Int, label: String): Result<String> = runCatching {
        val clamped = seconds.coerceIn(5, 86_400)
        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, clamped)
            putExtra(AlarmClock.EXTRA_MESSAGE, label.ifBlank { "Nexvoro Timer" })
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        val summary = if (clamped >= 60) "${clamped / 60}m ${clamped % 60}s" else "${clamped}s"
        "Timer started for $summary."
    }

    fun addCalendarEvent(title: String, description: String, startDelayMinutes: Int = 60): Result<String> = runCatching {
        val cleanTitle = title.ifBlank { "Nexvoro Reminder" }
        val startMs = System.currentTimeMillis() + startDelayMinutes.coerceAtLeast(5) * 60_000L
        val endMs = startMs + 3_600_000L
        val intent = Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
            putExtra(CalendarContract.Events.TITLE, cleanTitle)
            if (description.isNotBlank()) {
                putExtra(CalendarContract.Events.DESCRIPTION, description)
            }
            putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, startMs)
            putExtra(CalendarContract.EXTRA_EVENT_END_TIME, endMs)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        "Calendar event ready: \"$cleanTitle\"."
    }

    fun openDialer(phoneOrTarget: String): Result<String> = runCatching {
        val digits = phoneOrTarget.filter { it.isDigit() || it == '+' }
        val uri = if (digits.isNotBlank()) Uri.parse("tel:$digits") else Uri.parse("tel:")
        val intent = Intent(Intent.ACTION_DIAL, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        if (digits.isNotBlank()) "Opening Phone dialer for $digits." else "Opening Phone dialer."
    }

    fun openSmsComposer(recipient: String, body: String): Result<String> = runCatching {
        val digits = recipient.filter { it.isDigit() || it == '+' }
        val uri = Uri.parse("smsto:$digits")
        val intent = Intent(Intent.ACTION_SENDTO, uri).apply {
            if (body.isNotBlank()) putExtra("sms_body", body)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        "Message composer ready${if (digits.isNotBlank()) " for $digits" else ""}."
    }

    fun openEmailComposer(to: String, subject: String, body: String): Result<String> = runCatching {
        val intent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("mailto:${Uri.encode(to.trim())}")
            if (subject.isNotBlank()) putExtra(Intent.EXTRA_SUBJECT, subject)
            if (body.isNotBlank()) putExtra(Intent.EXTRA_TEXT, body)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        "Email composer ready${if (to.isNotBlank()) " for $to" else ""}."
    }

    companion object {
        fun sha256Pin(pin: String): String {
            val bytes = MessageDigest.getInstance("SHA-256").digest("nexvoro_pin:$pin".toByteArray(Charsets.UTF_8))
            return bytes.joinToString("") { "%02x".format(it) }
        }
    }
}
