package com.ebookfrenzy.duvproject.ui.entertainer.home

import com.ebookfrenzy.duvproject.data.remote.dto.HireRequestDto
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class UpcomingRowTest {

    private val lagos = ZoneId.of("Africa/Lagos")

    private fun booking(lga: String?, state: String?) = HireRequestDto(
        1, "ACCEPTED",
        HireRequestDto.HireEventSummary(1, "Birthday", "2026-12-19T17:00:00Z", "2026-12-19T21:00:00Z",
            state = state, cityLga = lga),
        HireRequestDto.HireEntertainerSummary(1, "DJ Dami", "DJ"),
    )

    @Test
    fun `a row reads date badge then day, time and area`() {
        val row = booking("Ikeja", "Lagos")
        assertEquals("19", UpcomingRow.day(row, lagos))
        assertEquals("DEC", UpcomingRow.month(row, lagos))
        assertEquals("Sat · 6:00 PM · Ikeja", UpcomingRow.meta(row, lagos))
    }

    @Test
    fun `the area falls back to the state, then is left out`() {
        assertEquals("Sat · 6:00 PM · Lagos", UpcomingRow.meta(booking(null, "Lagos"), lagos))
        assertEquals("Sat · 6:00 PM", UpcomingRow.meta(booking(null, null), lagos))
    }

    @Test
    fun `only bookings past the first three count as more`() {
        assertEquals(0, UpcomingRow.more(2))
        assertEquals(0, UpcomingRow.more(3))
        assertEquals(2, UpcomingRow.more(5))
    }
}
