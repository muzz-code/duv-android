package com.ebookfrenzy.duvproject.ui.user.payments

import com.ebookfrenzy.duvproject.data.remote.dto.PaymentDto
import java.util.TimeZone
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class PaymentTextTest {

    private lateinit var savedZone: TimeZone
    @Before fun lagos() { savedZone = TimeZone.getDefault(); TimeZone.setDefault(TimeZone.getTimeZone("Africa/Lagos")) }
    @After fun restore() { TimeZone.setDefault(savedZone) }

    private fun payment(status: String = "PAID", paidAt: String? = "2026-11-28T23:30:00Z", brand: String? = "visa") = PaymentDto(
        id = 2, hireRequestId = 9, eventTitle = "Wedding", entertainerStageName = "dax", clientName = "Kemi A",
        amount = 50_000.0, status = status, recordedAt = null, paidAt = paidAt, receiptNumber = "DUV-000002",
        reference = "DUV-2-abc", channel = "card", cardBrand = brand, cardLast4 = "4081", bank = "TEST BANK",
        entertainerType = "DJ", eventStartsAt = "2026-11-30T06:00:00Z", eventEndsAt = "2026-11-30T12:00:00Z",
        eventVenue = null, eventState = "Anambra", eventCityLga = "Awka-South",
    )

    @Test
    fun `receipt and history text`() {
        val p = payment()
        assertEquals("₦50,000.00", PaymentText.amount(p))
        // 23:30 UTC is already the next day in Lagos.
        assertEquals("Nov 29, 2026", PaymentText.paidOn(p))
        assertEquals("TEST BANK\nVisa", PaymentText.method(p))
        assertEquals("DJ", PaymentText.entertainerType(p))
        assertEquals(6, PaymentText.hours(p))
        assertEquals("Awka-South, Anambra", PaymentText.place(p))
        assertTrue(PaymentText.isPaid(p))
    }

    @Test
    fun `an unpaid record has no paid-on date`() {
        val p = payment(status = "PENDING", paidAt = null, brand = null)
        assertFalse(PaymentText.isPaid(p))
        assertNull(PaymentText.paidOn(p))
        assertEquals("TEST BANK\nCard", PaymentText.method(p))
    }
}
