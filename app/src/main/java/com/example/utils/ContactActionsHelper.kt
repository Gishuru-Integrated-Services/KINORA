package com.example.utils

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class ImportedPhoneContact(
    val fullName: String,
    val phoneNumber: String
)

object ContactActionsHelper {
    fun isValidPhoneNumber(phone: String): Boolean {
        val trimmed = phone.trim()
        if (trimmed.isEmpty()) return true // Optional when adding someone for reminders only
        val digits = trimmed.count { it.isDigit() }
        return digits in 6..15 && trimmed.all { it.isDigit() || it in "+-() ." }
    }

    fun openDialer(context: Context, phoneNumber: String): Boolean {
        val clean = phoneNumber.trim()
        if (clean.isEmpty()) {
            Toast.makeText(context, "Add a phone number first to place a call.", Toast.LENGTH_SHORT).show()
            return false
        }
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(clean)}"))
        return launchSafely(context, intent, "No phone app found on this device.")
    }

    fun openSms(context: Context, phoneNumber: String, prefilledMessage: String): Boolean {
        val clean = phoneNumber.trim()
        val uri = if (clean.isNotEmpty()) Uri.parse("smsto:${Uri.encode(clean)}") else Uri.parse("smsto:")
        val intent = Intent(Intent.ACTION_SENDTO, uri).apply {
            putExtra("sms_body", prefilledMessage)
        }
        return launchSafely(context, intent, "No SMS messaging app found.")
    }

    fun openWhatsApp(context: Context, phoneNumber: String, prefilledMessage: String): Boolean {
        val digits = phoneNumber.filter { it.isDigit() }
        val encoded = Uri.encode(prefilledMessage)
        val url = if (digits.isNotEmpty()) {
            "https://wa.me/$digits?text=$encoded"
        } else {
            "https://wa.me/?text=$encoded"
        }
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        return launchSafely(context, intent, "Could not open WhatsApp.")
    }

    fun shareMessage(context: Context, message: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, message)
        }
        val chooser = Intent.createChooser(intent, "Share message via")
        launchSafely(context, chooser, "No app available to share.")
    }

    fun copyToClipboard(context: Context, label: String, text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
        Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
    }

    fun querySelectedPhoneContacts(context: Context, limit: Int = 50): List<ImportedPhoneContact> {
        val list = mutableListOf<ImportedPhoneContact>()
        val seen = mutableSetOf<String>()
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        )
        context.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            projection,
            null,
            null,
            "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
        )?.use { cursor ->
            val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
            val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
            while (cursor.moveToNext() && list.size < limit) {
                val name = if (nameIdx >= 0) cursor.getString(nameIdx)?.trim().orEmpty() else ""
                val num = if (numIdx >= 0) cursor.getString(numIdx)?.trim().orEmpty() else ""
                if (name.isNotBlank() && num.isNotBlank()) {
                    val key = "${name.lowercase()}_${num.filter { it.isDigit() }}"
                    if (seen.add(key)) {
                        list.add(ImportedPhoneContact(name, num))
                    }
                }
            }
        }
        return list
    }

    private fun launchSafely(context: Context, intent: Intent, fallbackMsg: String): Boolean {
        return try {
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            Toast.makeText(context, fallbackMsg, Toast.LENGTH_SHORT).show()
            false
        }
    }
}

object DateFormatHelper {
    private val fullDateFmt = SimpleDateFormat("EEE, MMM d, yyyy", Locale.getDefault())
    private val shortDateFmt = SimpleDateFormat("MMM d", Locale.getDefault())
    private val dateTimeFmt = SimpleDateFormat("MMM d, h:mm a", Locale.getDefault())

    fun formatFullDate(epochMs: Long = System.currentTimeMillis()): String =
        fullDateFmt.format(Date(epochMs))

    fun formatShortDate(epochMs: Long): String =
        if (epochMs <= 0L) "Never" else shortDateFmt.format(Date(epochMs))

    fun formatDateTime(epochMs: Long): String =
        if (epochMs <= 0L) "Not scheduled" else dateTimeFmt.format(Date(epochMs))

    fun formatTimeOfDay(minutesFromMidnight: Int): String {
        val h24 = (minutesFromMidnight / 60).coerceIn(0, 23)
        val min = (minutesFromMidnight % 60).coerceIn(0, 59)
        val amPm = if (h24 < 12) "AM" else "PM"
        val h12 = when {
            h24 == 0 -> 12
            h24 > 12 -> h24 - 12
            else -> h24
        }
        return "%d:%02d %s".format(h12, min, amPm)
    }

    fun formatMonthDay(month: Int, day: Int): String {
        if (month !in 1..12 || day !in 1..31) return "Not set"
        val cal = Calendar.getInstance().apply {
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, day)
        }
        return shortDateFmt.format(cal.time)
    }

    fun greetingForCurrentHour(): String {
        return when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 5..11 -> "Good morning"
            in 12..16 -> "Good afternoon"
            in 17..21 -> "Good evening"
            else -> "Stay close"
        }
    }

    fun relativeDueLabel(nextReminderAt: Long, now: Long = System.currentTimeMillis()): String {
        val startToday = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val endToday = startToday + 24L * 60L * 60L * 1000L
        return when {
            nextReminderAt < startToday -> "Overdue"
            nextReminderAt in startToday until endToday -> "Today"
            nextReminderAt < endToday + 24L * 60L * 60L * 1000L -> "Tomorrow"
            else -> shortDateFmt.format(Date(nextReminderAt))
        }
    }
}
