package com.ebookfrenzy.duvproject.ui.user.publicevents

import com.ebookfrenzy.duvproject.data.remote.dto.EventDto
import com.ebookfrenzy.duvproject.ui.user.myevents.EventFormat
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** How public events are written on the Figma screens ("Sep. 4 – Sep. 13", "Sat, Sep 4, 2021\n12:00AM"). */
object PublicEventFormat {

    private val day = DateTimeFormatter.ofPattern("MMM. d", Locale.ENGLISH)
    private val fullDate = DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.ENGLISH)
    private val time = DateTimeFormatter.ofPattern("h:mma", Locale.ENGLISH)

    /** "Sep. 4 – Sep. 13", or one day when it starts and ends on the same date. */
    fun dates(event: EventDto): String {
        val start = EventFormat.start(event)
        val end = EventFormat.end(event)
        return if (start.toLocalDate() == end.toLocalDate()) start.format(day) else "${start.format(day)} – ${end.format(day)}"
    }

    fun day(event: EventDto): String = EventFormat.start(event).format(day)

    /** "7:00PM". */
    fun time(at: LocalTime): String = at.format(time)

    /** "Sat, Sep 4, 2021\n12:00AM". */
    fun moment(at: ZonedDateTime): String = "${at.format(fullDate)}\n${at.format(time)}"

    /** Venue, then the street address when there is one. */
    fun venue(event: EventDto): String = listOfNotNull(event.venue, event.streetAddress)
        .filter { it.isNotBlank() }.joinToString(", ").ifEmpty { event.cityLga }
}
