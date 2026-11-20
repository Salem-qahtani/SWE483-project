package com.ksu.swe483.vitrine.util

import java.text.ParseException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Turns the API's timestamps into readable dates.
 *
 * The server (PostgreSQL) sends ISO-8601 text such as:
 *     2026-10-10T12:00:00Z
 *     2026-10-10T12:00:00+00:00
 *     2026-10-10T12:00:00.123456+00:00   (microseconds)
 * We can't use java.time (it needs minSdk 26, we have 24), so we use SimpleDateFormat.
 * SimpleDateFormat can't read microseconds correctly, so we cut the fraction off first.
 */
object DateUtils {

    /**
     * "10 Oct 2026, 3:00 PM" in the phone's language and time zone, or null if [iso] can't be read.
     * [locale] and [timeZone] are parameters only so the unit tests get the same result everywhere.
     */
    fun formatDateTime(
        iso: String?,
        locale: Locale = Locale.getDefault(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): String? {
        val date = parseIso(iso) ?: return null
        val formatter = SimpleDateFormat("d MMM yyyy, h:mm a", locale)
        formatter.timeZone = timeZone
        return formatter.format(date)
    }

    /** Reads an ISO-8601 timestamp (see the examples above). null if it isn't one. */
    fun parseIso(iso: String?): Date? {
        val text = iso?.trim() ?: return null
        if (text.length < 19) return null

        // "2026-10-10T12:00:00" (some servers put a space instead of the T)
        val dateAndTime = text.substring(0, 19).replace(' ', 'T')

        // What's left: an optional ".123456" fraction, then the zone: "Z", "+03:00" or nothing.
        var rest = text.substring(19)
        if (rest.startsWith(".")) rest = rest.drop(1).dropWhile { it.isDigit() }
        val zoneId = when {
            rest.isEmpty() || rest == "Z" -> "UTC"
            rest.startsWith("+") || rest.startsWith("-") -> "GMT$rest"   // e.g. GMT+03:00
            else -> return null
        }

        val parser = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US)
        parser.timeZone = TimeZone.getTimeZone(zoneId)
        parser.isLenient = false   // "2026-13-45" is an error, not a date next year
        return try {
            parser.parse(dateAndTime)
        } catch (e: ParseException) {
            null
        }
    }
}
