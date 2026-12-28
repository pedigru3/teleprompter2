package com.example.media

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

object FormatUtils {
    private val ptBr = Locale("pt", "BR")
    private val dateFormat = SimpleDateFormat("dd MMM yyyy • HH:mm", ptBr)
    private val shortDateFormat = SimpleDateFormat("dd/MM/yy", ptBr)

    fun formatDuration(durationMs: Long): String {
        val totalSeconds = (durationMs / 1000L).coerceAtLeast(0L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return "0 MB"
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        val gb = mb / 1024.0
        return when {
            gb >= 1.0 -> String.format(ptBr, "%.2f GB", gb)
            mb >= 1.0 -> String.format(ptBr, "%.1f MB", mb)
            else -> String.format(ptBr, "%.0f KB", kb)
        }
    }

    fun formatDateTime(timestamp: Long): String {
        return dateFormat.format(Date(timestamp))
    }

    fun formatShortDate(timestamp: Long): String {
        return shortDateFormat.format(Date(timestamp))
    }

    fun countWords(text: String): Int {
        return text.trim().split(Regex("\\s+")).count { it.isNotBlank() }
    }

    fun estimateReadingTime(text: String, speedMultiplier: Float): String {
        val words = countWords(text)
        if (words == 0) return "0s"
        // Base comfortable speaking pace: ~130 WPM at 1.0x speed
        val wpm = (115f * speedMultiplier.coerceIn(0.4f, 4.5f)).coerceAtLeast(50f)
        val seconds = ((words / wpm) * 60f).roundToInt().coerceAtLeast(1)
        val mins = seconds / 60
        val rem = seconds % 60
        return if (mins > 0) "${mins}m ${rem}s" else "${rem}s"
    }

    fun defaultVideoTitle(scriptTitle: String): String {
        val short = scriptTitle.trim().take(24).ifBlank { "Gravação" }
        val stamp = SimpleDateFormat("ddMM_HHmm", ptBr).format(Date())
        return "$short $stamp"
    }
}
