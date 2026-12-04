package com.ebookfrenzy.duvproject.ui.entertainer.home

import com.ebookfrenzy.duvproject.data.remote.dto.HireRequestDto
import com.ebookfrenzy.duvproject.ui.user.myevents.EventFormat
import com.ebookfrenzy.duvproject.ui.user.requests.RequestText
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * One line of the home's Upcoming Events summary (Figma "Home – Upcoming Events panel (proposed)"):
 * a date badge ("19" over "DEC"), the event name, "Sat · 6:00 PM · Ikeja" and the fee.
 */
object UpcomingRow {

    /** How many bookings the panel lists; the rest are behind "+ N more upcoming". */
    const val ROWS = 3

    private val month = DateTimeFormatter.ofPattern("MMM", Locale.ENGLISH)
    private val weekdayTime = DateTimeFormatter.ofPattern("EEE · h:mm a", Locale.ENGLISH)

    fun day(request: HireRequestDto, zone: ZoneId = EventFormat.zone()): String =
        start(request, zone)?.dayOfMonth?.toString().orEmpty()

    fun month(request: HireRequestDto, zone: ZoneId = EventFormat.zone()): String =
        start(request, zone)?.format(month)?.uppercase(Locale.ENGLISH).orEmpty()

    /** "Sat · 6:00 PM · Ikeja": the area is left out when the event has none. */
    fun meta(request: HireRequestDto, zone: ZoneId = EventFormat.zone()): String {
        val time = start(request, zone)?.format(weekdayTime)
        val area = (request.event.cityLga ?: request.event.state)?.takeIf { it.isNotBlank() }
        return listOfNotNull(time, area).joinToString(" · ")
    }

    /** How many bookings are left out of the summary. */
    fun more(total: Int): Int = (total - ROWS).coerceAtLeast(0)

    private fun start(request: HireRequestDto, zone: ZoneId) =
        RequestText.start(request)?.withZoneSameInstant(zone)
}
