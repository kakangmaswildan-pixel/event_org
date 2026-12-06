package com.example.core.common

import com.google.firebase.Timestamp
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

object EoFormatters {
    private val indonesiaLocale = Locale("id", "ID")

    fun formatRupiah(amount: Long): String {
        val isNegative = amount < 0
        val absValue = if (isNegative) -amount else amount
        val formatter = NumberFormat.getNumberInstance(indonesiaLocale)
        val formatted = formatter.format(absValue)
        return if (isNegative) "-Rp $formatted" else "Rp $formatted"
    }

    fun formatCompactRupiah(amount: Long): String {
        val absVal = kotlin.math.abs(amount)
        val prefix = if (amount < 0) "-Rp " else "Rp "
        return when {
            absVal >= 1_000_000_000L -> String.format(indonesiaLocale, "%s%.1f M", prefix, absVal / 1_000_000_000.0)
            absVal >= 1_000_000L -> String.format(indonesiaLocale, "%s%.1f jt", prefix, absVal / 1_000_000.0)
            absVal >= 1_000L -> String.format(indonesiaLocale, "%s%.0f rb", prefix, absVal / 1_000.0)
            else -> formatRupiah(amount)
        }
    }

    fun greetingByHour(): String {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return when (hour) {
            in 4..10 -> "Selamat pagi"
            in 11..14 -> "Selamat siang"
            in 15..17 -> "Selamat sore"
            else -> "Selamat malam"
        }
    }

    fun formatTimestamp(timestamp: Timestamp?): String {
        val date = timestamp?.toDate() ?: return "Baru saja"
        val fmt = SimpleDateFormat("dd MMM · HH:mm", indonesiaLocale)
        return fmt.format(date)
    }

    fun formatEpochMillis(millis: Long): String {
        if (millis <= 0L) return "Baru saja"
        val fmt = SimpleDateFormat("dd MMM · HH:mm", indonesiaLocale)
        return fmt.format(Date(millis))
    }

    fun todayDateLabel(): String {
        val fmt = SimpleDateFormat("dd MMM yyyy", indonesiaLocale)
        return fmt.format(Date())
    }

    /**
     * Parses "HH:mm" into total minutes from midnight [0..1439], or null if invalid.
     */
    fun parseTimeToMinutes(timeText: String): Long? {
        val cleaned = timeText.trim()
        val parts = cleaned.split(":")
        if (parts.size != 2) return null
        val hour = parts[0].toIntOrNull() ?: return null
        val minute = parts[1].toIntOrNull() ?: return null
        if (hour !in 0..23 || minute !in 0..59) return null
        return (hour * 60 + minute).toLong()
    }

    fun normalizeTime(timeText: String): String? {
        val minutes = parseTimeToMinutes(timeText) ?: return null
        val h = (minutes / 60).toInt()
        val m = (minutes % 60).toInt()
        return String.format(Locale.US, "%02d:%02d", h, m)
    }
}
