package com.jarvis.assistant.calendar

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class JarvisCalendarEvent(
    val title: String,
    val startMillis: Long,
    val endMillis: Long,
    val location: String?
)

class CalendarController(
    private val context: Context
) {

    fun createEvent(
        title: String,
        startMillis: Long?,
        endMillis: Long?,
        location: String? = null
    ): String {
        if (title.isBlank()) {
            return "Jak se má událost jmenovat?"
        }

        val start = startMillis ?: System.currentTimeMillis() + 60_000L
        val end = endMillis ?: start + 60 * 60 * 1000L

        if (end <= start) {
            return "Konec události musí být později než její začátek."
        }

        return try {
            val intent = Intent(Intent.ACTION_INSERT).apply {
                data = CalendarContract.Events.CONTENT_URI
                putExtra(CalendarContract.Events.TITLE, title)
                putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, start)
                putExtra(CalendarContract.EXTRA_EVENT_END_TIME, end)
                putExtra(CalendarContract.Events.EVENT_LOCATION, location)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            context.startActivity(intent)
            "Připravuji událost $title v kalendáři. Zkontroluj ji a ulož."
        } catch (_: Exception) {
            "Kalendář se nepodařilo otevřít."
        }
    }

    fun createReminder(
        title: String,
        timeMillis: Long?
    ): String {
        if (title.isBlank()) {
            return "Co ti mám připomenout?"
        }

        val reminderTime = timeMillis
            ?: System.currentTimeMillis() + 5 * 60 * 1000L

        return createEvent(
            title = "Připomínka: $title",
            startMillis = reminderTime,
            endMillis = reminderTime + 5 * 60 * 1000L
        )
    }

    fun getUpcomingEvents(limit: Int = 10): String {
        if (!hasCalendarPermission()) {
            return "Pro čtení kalendáře potřebuji povolení ke kalendáři."
        }

        val now = System.currentTimeMillis()
        val end = now + 30L * 24 * 60 * 60 * 1000

        val builder = CalendarContract.Instances.CONTENT_URI.buildUpon()
        android.content.ContentUris.appendId(builder, now)
        android.content.ContentUris.appendId(builder, end)

        val projection = arrayOf(
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.EVENT_LOCATION
        )

        return try {
            val cursor = context.contentResolver.query(
                builder.build(),
                projection,
                null,
                null,
                "${CalendarContract.Instances.BEGIN} ASC"
            ) ?: return "Události kalendáře nejsou dostupné."

            cursor.use {
                if (!it.moveToFirst()) {
                    return "V následujících 30 dnech nemáš žádné události."
                }

                val titleIndex = it.getColumnIndexOrThrow(
                    CalendarContract.Instances.TITLE
                )
                val beginIndex = it.getColumnIndexOrThrow(
                    CalendarContract.Instances.BEGIN
                )
                val endIndex = it.getColumnIndexOrThrow(
                    CalendarContract.Instances.END
                )
                val locationIndex = it.getColumnIndexOrThrow(
                    CalendarContract.Instances.EVENT_LOCATION
                )

                val formatter = SimpleDateFormat(
                    "d. M. yyyy HH:mm",
                    Locale.getDefault()
                )

                val events = mutableListOf<String>()
                var count = 0

                do {
                    val title = it.getString(titleIndex) ?: "Bez názvu"
                    val begin = it.getLong(beginIndex)
                    val finish = it.getLong(endIndex)
                    val location = it.getString(locationIndex)

                    val place = location
                        ?.takeIf { value -> value.isNotBlank() }
                        ?.let { value -> " – $value" }
                        ?: ""

                    events.add(
                        "• $title\n" +
                            "${formatter.format(Date(begin))} – " +
                            "${formatter.format(Date(finish))}$place"
                    )

                    count++
                } while (it.moveToNext() && count < limit.coerceIn(1, 50))

                events.joinToString(
                    separator = "\n\n",
                    prefix = "Nadcházející události:\n\n"
                )
            }
        } catch (_: SecurityException) {
            "Android nedovolil přečíst kalendář."
        } catch (_: Exception) {
            "Události kalendáře se nepodařilo načíst."
        }
    }

    private fun hasCalendarPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CALENDAR
        ) == PackageManager.PERMISSION_GRANTED
    }
}
