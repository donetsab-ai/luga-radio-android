package lradio.app.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.core.content.FileProvider
import lradio.app.network.AirBaseScheduleRepository
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/**
 * Site-like ".ics" export for a MixShow (site buildCalendar()/downloadShowEvent()):
 * one VEVENT per active week of the 4-week rotation, weekly (INTERVAL=1) or every
 * 4 weeks (INTERVAL=4) RRULE, same UID hash / text escaping as the site.
 */
object CalendarIcs {
    private val CYPRUS: ZoneId = ZoneId.of("Asia/Nicosia")
    private val STAMP: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'", Locale.US).withZone(ZoneOffset.UTC)

    /** Builds the .ics file in cacheDir and opens it with a calendar app (share chooser as fallback). */
    fun addShowToCalendar(context: Context, entry: AirBaseScheduleRepository.MixShowEntry) {
        val ics = buildShowIcs(entry)
        if (ics.isBlank()) {
            Toast.makeText(context, "There are no upcoming shows to add.", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            val fileName = "luga-radio-" + slug(entry.author) + "-" + slug(entry.title).take(40) + ".ics"
            val file = File(context.cacheDir, fileName)
            file.writeText(ics, Charsets.UTF_8)
            val uri: Uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
            val view = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "text/calendar")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val opened = runCatching { context.startActivity(view) }.isSuccess
            if (!opened) {
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "text/calendar"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                val shared = runCatching {
                    context.startActivity(
                        Intent.createChooser(send, "Add to calendar")
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }.isSuccess
                if (!shared) Toast.makeText(context, "No calendar app found", Toast.LENGTH_SHORT).show()
            }
        } catch (t: Throwable) {
            Toast.makeText(context, "Failed to create calendar file", Toast.LENGTH_SHORT).show()
        }
    }
    /** Builds the VEVENT schedule text (empty string when the show has no active weeks). */
    fun buildShowIcs(entry: AirBaseScheduleRepository.MixShowEntry): String {
        val dayNumber = dayNumberFromRaw(entry.day) ?: return ""
        val minutes = timeToMinutes(entry.time) ?: return ""
        val activeWeeks = listOf(entry.week1, entry.week2, entry.week3, entry.week4)
            .mapIndexedNotNull { idx, v -> if (v.trim() == "1") idx else null }
        if (activeWeeks.isEmpty()) return ""
        val every = if (activeWeeks.size == 4) 1 else 4
        val nowCyprus = ZonedDateTime.now(CYPRUS)
        val phase = scheduleWeekIndex(nowCyprus)
        val url = "https://www.lradio.in/new/index.php?page=podcasts&show=" +
            Uri.encode(entry.author) + "&show_title=" + Uri.encode(entry.title)
        val stamp = STAMP.format(Instant.now())
        val lines = ArrayList<String>()
        lines += "BEGIN:VCALENDAR"
        lines += "VERSION:2.0"
        lines += "PRODID:-//LUGA RADIO//Schedule//EN"
        lines += "CALSCALE:GREGORIAN"
        lines += "METHOD:PUBLISH"
        lines += "X-WR-CALNAME:LUGA RADIO schedule"
        var events = 0
        for (a in activeWeeks.indices) {
            if (every != 1 && a > 0) break
            val shift = ((activeWeeks[a] - phase) + 4) % 4
            val start = cyprusOccurrence(dayNumber, minutes, shift, nowCyprus)
            val startEpoch = start.toEpochSecond()
            lines += "BEGIN:VEVENT"
            lines += "UID:" + icsHash(
                entry.author + "|" + entry.title + "|" + entry.day + "|" + entry.time + "|w" + activeWeeks[a]
            ) + "@lradio.in"
            lines += "DTSTAMP:" + stamp
            lines += "DTSTART:" + STAMP.format(Instant.ofEpochSecond(startEpoch))
            lines += "DTEND:" + STAMP.format(Instant.ofEpochSecond(startEpoch + 3600))
            lines += "SUMMARY:" + icsText(entry.title + " \u2014 " + entry.author)
            lines += "DESCRIPTION:" + icsText("Live mix show on LUGA RADIO. Listen: " + url)
            lines += "URL:" + url
            lines += "LOCATION:LUGA RADIO \u2014 online"
            lines += "CATEGORIES:RADIO"
            lines += "TRANSP:TRANSPARENT"
            lines += "RRULE:FREQ=WEEKLY;INTERVAL=" + every + ";COUNT=" + (if (every == 1) 52 else 26)
            lines += "END:VEVENT"
            events++
            if (every == 1) break
        }
        if (events == 0) return ""
        lines += "END:VCALENDAR"
        return lines.joinToString("\r\n") + "\r\n"
    }

    /** Same 4-week rotation index as the site scheduleWeekIndex(). */
    private fun scheduleWeekIndex(date: ZonedDateTime): Int {
        val jan1 = LocalDate.of(date.year, 1, 1)
        val dayOfYear = ChronoUnit.DAYS.between(jan1, date.toLocalDate()).toInt()
        val jan1Dow = jan1.dayOfWeek.value % 7 // Sunday = 0 ... Saturday = 6 (JS getDay())
        var week = (dayOfYear + jan1Dow) / 7
        if (jan1Dow == 0) week++
        return if (week == 0) 0 else (week - 1) % 4
    }

    /** Next occurrence of [dayNumber] (Mon=1..Sun=7) at [minutes] Cyprus time, shifted by [weekOffset] weeks. */
    private fun cyprusOccurrence(
        dayNumber: Int,
        minutes: Int,
        weekOffset: Int,
        now: ZonedDateTime
    ): ZonedDateTime {
        val todayNumber = now.dayOfWeek.value
        val delta = ((dayNumber - todayNumber) + 7) % 7 + weekOffset * 7
        val date = now.toLocalDate().plusDays(delta.toLong())
        return date.atTime(minutes / 60, minutes % 60).atZone(CYPRUS)
    }

    private fun dayNumberFromRaw(raw: String): Int? {
        return when (raw.trim().lowercase(Locale.US)) {
            "1", "monday", "mon" -> 1
            "2", "tuesday", "thuesday", "tusday", "tues" -> 2
            "3", "wednesday", "wendsday", "wednsday", "wed" -> 3
            "4", "thursday", "thusday", "thurday", "thu" -> 4
            "5", "friday", "fri" -> 5
            "6", "saturday", "sat" -> 6
            "7", "sunday", "sun" -> 7
            else -> null
        }
    }

    private fun timeToMinutes(raw: String): Int? {
        val parts = raw.trim().split(":")
        if (parts.size < 2) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].take(2).toIntOrNull() ?: return null
        return h * 60 + m
    }

    private fun icsText(value: String): String = value
        .replace("\\", "\\\\")
        .replace(";", "\\;")
        .replace(",", "\\,")
        .replace(Regex("\\r?\\n"), "\\n")

    private fun icsHash(value: String): String {
        var hash = 5381
        for (ch in value) {
            hash = ((hash shl 5) + hash + ch.code) and 0x7fffffff
        }
        return hash.toString(16)
    }

    private fun slug(value: String): String = value
        .lowercase(Locale.US)
        .replace(Regex("[^a-z0-9]+"), "-")
        .trim('-')
}
