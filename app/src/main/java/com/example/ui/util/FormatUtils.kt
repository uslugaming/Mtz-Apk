package com.example.ui.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val kb = 1024.0
    val mb = kb * 1024.0
    return when {
        bytes >= mb -> String.format(Locale.US, "%.2f MB", bytes / mb)
        bytes >= kb -> String.format(Locale.US, "%.1f KB", bytes / kb)
        else -> "$bytes B"
    }
}

fun formatTurkishDate(timestamp: Long): String {
    val fmt = SimpleDateFormat("d MMM, HH:mm", Locale.forLanguageTag("tr-TR"))
    return fmt.format(Date(timestamp))
}
