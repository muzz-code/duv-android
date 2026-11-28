package com.ebookfrenzy.duvproject.ui.user.requests

import com.ebookfrenzy.duvproject.R
import com.ebookfrenzy.duvproject.data.remote.dto.HireRequestDto
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RequestTextTest {

    private fun request(status: String, start: String = "2030-01-01T18:00:00Z", end: String = "2030-01-01T20:00:00Z") =
        HireRequestDto(
            id = 1, status = status,
            event = HireRequestDto.HireEventSummary(3, "Anniversary", start, end, null, "Abia", "Aba North"),
            entertainer = HireRequestDto.HireEntertainerSummary(7, "DJ Test", "DJ"),
            offeredPrice = 750_000.0,
        )

    @Test
    fun `statuses use the Figma wording`() {
        assertEquals(R.string.request_status_pending, RequestText.statusLabel("PENDING"))
        assertEquals(R.string.request_status_accepted, RequestText.statusLabel("ACCEPTED"))
        assertEquals(R.color.request_done, RequestText.statusColor("ACCEPTED"))
        assertEquals(R.color.request_pending, RequestText.statusColor("PENDING"))
    }

    @Test
    fun `price and place read like the cards`() {
        val r = request("PENDING")
        assertEquals("₦750,000", RequestText.price(r))
        assertEquals("Aba North,\nAbia State", RequestText.cardWhere(r))
    }

    @Test
    fun `cancel before the event, complete after it`() {
        val before = Instant.parse("2030-01-01T10:00:00Z")
        val after = Instant.parse("2030-01-01T21:00:00Z")
        assertTrue(RequestText.canCancel(request("PENDING"), before))
        assertTrue(RequestText.canCancel(request("ACCEPTED"), before))
        assertFalse(RequestText.canCancel(request("DECLINED"), before))
        assertFalse(RequestText.canCancel(request("ACCEPTED"), after))
        assertTrue(RequestText.canComplete(request("ACCEPTED"), after))
        assertFalse(RequestText.canComplete(request("ACCEPTED"), before))
        assertFalse(RequestText.canComplete(request("PENDING"), after))
    }
}
