package com.jarvis.assistant.time

import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class TimeController(
    private val context: Context
) {

    fun setAlarm(
        hour: Int,
        minute: Int,
        label: String = "JARVIS"
    ): String {
        if (hour !in 0..23 || minute !in 0..59) {
            return "Zadaný čas budíku není platný."
        }

        return try {
            val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                putExtra(AlarmClock.EXTRA_HOUR, hour)
                putExtra(AlarmClock.EXTRA_MINUTES, minute)
                putExtra(AlarmClock.EXTRA_MESSAGE, label)
                putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            context.startActivity(intent)
            "Připravuji budík na ${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')}. Potvrď jeho uložení."
        } catch (_: Exception) {
            "Budík se nepodařilo nastavit."
        }
    }

    fun setTimer(
        durationMillis: Long,
        label: String = "JARVIS"
    ): String {
        if (durationMillis <= 0L) {
            return "Délka časovače musí být větší než nula."
        }

        val seconds = (durationMillis + 999L) / 1000L

        return try {
            val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
                putExtra(AlarmClock.EXTRA_LENGTH, seconds.toInt())
                putExtra(AlarmClock.EXTRA_MESSAGE, label)
                putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            context.startActivity(intent)
            "Připravuji časovač na ${formatDuration(seconds)}. Potvrď jeho spuštění."
        } catch (_: Exception) {
            "Časovač se nepodařilo nastavit."
        }
    }

    fun openClock(): String {
        return try {
            val intent = Intent(AlarmClock.ACTION_SHOW_ALARMS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            context.startActivity(intent)
            "Otevírám aplikaci Hodiny."
        } catch (_: Exception) {
            "Aplikaci Hodiny se nepodařilo otevřít."
        }
    }

    fun getDateTime(): String {
        val now = Date()
        val date = SimpleDateFormat(
            "EEEE d. MMMM yyyy",
            Locale.getDefault()
        ).format(now)

        val time = SimpleDateFormat(
            "HH:mm",
            Locale.getDefault()
        ).format(now)

        return "Dnes je $date a právě je $time."
    }

    private fun formatDuration(seconds: Long): String {
        val hours = seconds / 3600
        val minutes = (seconds % 3600) / 60
        val remainingSeconds = seconds % 60

        return buildString {
            if (hours > 0) append("$hours h ")
            if (minutes > 0) append("$minutes min ")
            if (remainingSeconds > 0 || isEmpty()) {
                append("$remainingSeconds s")
            }
        }.trim()
    }
}
