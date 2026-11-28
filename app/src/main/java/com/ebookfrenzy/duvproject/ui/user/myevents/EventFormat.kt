package com.ebookfrenzy.duvproject.ui.user.myevents

import androidx.annotation.StringRes
import com.ebookfrenzy.duvproject.R
import com.ebookfrenzy.duvproject.data.remote.dto.EventDto
import com.ebookfrenzy.duvproject.ui.entertainer.setup.SetupOptions
import com.ebookfrenzy.duvproject.ui.entertainer.setup.labelFor
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** How events are written on the Figma screens ("OCT. 28(THU)", "7.00PM(Night)", "Thu, OCT 28, 2021"). */
object EventFormat {

    private val cardDate = DateTimeFormatter.ofPattern("MMM. d(EEE)", Locale.ENGLISH)
    private val cardTime = DateTimeFormatter.ofPattern("h.mma", Locale.ENGLISH)
    private val detailDate = DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.ENGLISH)
    private val timeLabel = DateTimeFormatter.ofPattern("h:mma", Locale.ENGLISH)

    /** "Approx. Start Time" choices: every half hour from 6:00 AM to 11:30 PM. */
    val startTimes: List<LocalTime> = (12 until 48).map { LocalTime.of(it / 2, (it % 2) * 30) }

    /** "Select Duration" choices, in hours. */
    val durations: List<Int> = (1..12).toList()

    fun zone(): ZoneId = ZoneId.systemDefault()

    fun start(event: EventDto): ZonedDateTime = Instant.parse(event.startsAt).atZone(zone())

    fun end(event: EventDto): ZonedDateTime = Instant.parse(event.endsAt).atZone(zone())

    /** Still to come, or happening now. */
    fun isUpcoming(event: EventDto, now: Instant = Instant.now()): Boolean = Instant.parse(event.endsAt).isAfter(now)

    /** The event type as shown in the app (e.g. "Anniversary"); the title is a fallback for unknown types. */
    fun typeLabel(event: EventDto): String = SetupOptions.eventTypes.labelFor(event.eventType) ?: event.title

    fun cardWhen(event: EventDto, partOfDay: (Int) -> String): String {
        val start = start(event)
        return "${start.format(cardDate).uppercase(Locale.ENGLISH)}\n" +
            "${start.format(cardTime)}(${partOfDay(partOfDayRes(start.toLocalTime()))})"
    }

    /** "Aba North,\nAbia State" (LGA and state). */
    fun cardWhere(event: EventDto): String = "${event.cityLga},\n${stateLabel(event.state)}"

    /** "Thu, OCT 28,\n2021". */
    fun detailDate(event: EventDto): String {
        val text = start(event).format(detailDate)
        val comma = text.lastIndexOf(',')
        return text.substring(0, comma + 1).uppercaseMonth() + "\n" + text.substring(comma + 2)
    }

    /** "Ikwene,\nAba North": street (or city) then LGA. */
    fun detailPlace(event: EventDto): String {
        val first = event.city ?: event.streetAddress ?: event.venue
        return if (first.isNullOrBlank()) "${event.cityLga},\n${stateLabel(event.state)}" else "$first,\n${event.cityLga}"
    }

    /** "7:00PM (Night)". */
    fun startLabel(time: LocalTime, partOfDay: (Int) -> String): String =
        "${time.format(timeLabel)} (${partOfDay(partOfDayRes(time))})"

    fun hours(event: EventDto): Int =
        Duration.between(Instant.parse(event.startsAt), Instant.parse(event.endsAt)).toHours().toInt().coerceAtLeast(1)

    @StringRes
    fun partOfDayRes(time: LocalTime): Int = when (time.hour) {
        in 5..11 -> R.string.events_morning
        in 12..15 -> R.string.events_afternoon
        in 16..18 -> R.string.events_evening
        else -> R.string.events_night
    }

    fun startOf(date: LocalDate, time: LocalTime): ZonedDateTime = date.atTime(time).atZone(zone())

    private fun stateLabel(state: String) = if (state.endsWith("State", ignoreCase = true) || state.startsWith("FCT"))
        state else "$state State"

    /** "Thu, Oct 28," → "Thu, OCT 28," as in Figma. */
    private fun String.uppercaseMonth(): String {
        val parts = split(' ')
        return if (parts.size < 2) this else (listOf(parts[0], parts[1].uppercase(Locale.ENGLISH)) + parts.drop(2))
            .joinToString(" ")
    }
}
