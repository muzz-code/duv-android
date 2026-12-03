package com.ebookfrenzy.duvproject.ui.entertainer.home

import com.ebookfrenzy.duvproject.data.remote.dto.AuctionDto
import com.ebookfrenzy.duvproject.data.remote.dto.AuctionEventDto
import com.ebookfrenzy.duvproject.data.remote.dto.HireRequestDto
import com.ebookfrenzy.duvproject.data.remote.dto.PaymentDto
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EntertainerHomeTest {

    private val now = Instant.parse("2026-12-01T10:00:00Z")

    private fun request(id: Long, status: String, start: String, end: String) = HireRequestDto(
        id, status, HireRequestDto.HireEventSummary(id, "Event $id", start, end),
        HireRequestDto.HireEntertainerSummary(1, "MC Tolu", "MC"),
    )

    private fun auction(id: Long) = AuctionDto(
        id, "OPEN", "MC", null, "2026-12-05T10:00:00Z", 0, null,
        AuctionEventDto(id, "Party", "PARTY", "2026-12-20T17:00:00Z", "2026-12-20T21:00:00Z", null, "Lagos", "Ikeja"),
    )

    private fun payment(id: Long, status: String) = PaymentDto(
        id, id, "Event $id", "MC Tolu", "Ngozi Okeke", 250000.0, status, null, null, null, null, null, null,
        null, null, "MC", null, null, null, null, null,
    )

    @Test
    fun `cards count upcoming bookings, open auctions and requests to answer`() {
        val home = EntertainerHome.from(
            received = listOf(
                request(1, "ACCEPTED", "2026-12-10T17:00:00Z", "2026-12-10T20:00:00Z"),
                request(2, "ACCEPTED", "2026-12-05T17:00:00Z", "2026-12-05T20:00:00Z"),
                request(3, "PENDING", "2026-12-12T17:00:00Z", "2026-12-12T20:00:00Z"),
                request(4, "PENDING", "2026-11-20T17:00:00Z", "2026-11-20T20:00:00Z"), // too late to answer
                request(5, "DECLINED", "2026-12-15T17:00:00Z", "2026-12-15T20:00:00Z"),
                request(6, "ACCEPTED", "2026-11-25T17:00:00Z", "2026-11-25T20:00:00Z"), // already over
            ),
            auctions = listOf(auction(1), auction(2)),
            payments = listOf(payment(1, "PENDING"), payment(2, "PAID")),
            now = now,
        )
        assertEquals(listOf(2L, 1L), home.upcoming?.map { it.id }) // soonest first
        assertEquals(2, home.availableAuctions)
        assertEquals(1, home.pendingRequests)
        assertEquals(listOf(1L), home.pendingPayments?.map { it.id })
    }

    @Test
    fun `a part that failed to load stays unknown`() {
        val home = EntertainerHome.from(received = null, auctions = emptyList(), payments = null, now = now)
        assertNull(home.upcoming)
        assertNull(home.pendingRequests)
        assertNull(home.pendingPayments)
        assertEquals(0, home.availableAuctions)
    }
}
