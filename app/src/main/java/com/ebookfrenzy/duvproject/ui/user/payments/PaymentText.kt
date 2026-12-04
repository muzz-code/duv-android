package com.ebookfrenzy.duvproject.ui.user.payments

import com.ebookfrenzy.duvproject.data.remote.dto.PaymentDto
import com.ebookfrenzy.duvproject.ui.entertainer.setup.SetupOptions
import com.ebookfrenzy.duvproject.ui.entertainer.setup.labelFor
import com.ebookfrenzy.duvproject.ui.user.myevents.EventFormat
import java.text.NumberFormat
import java.time.Duration
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.util.Locale

/** How payments read on Payment History and the receipt. */
object PaymentText {

    private val money = NumberFormat.getNumberInstance(Locale.US).apply {
        minimumFractionDigits = 2
        maximumFractionDigits = 2
    }
    private val wholeMoney = NumberFormat.getIntegerInstance(Locale.US)
    private val date = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.ENGLISH)

    /** "₦900,000.00". */
    fun amount(payment: PaymentDto): String = "₦" + money.format(payment.amount)

    /** "₦250,000" (kobo only when there are some): for short lines like the entertainer home's Pending Payments. */
    fun shortAmount(payment: PaymentDto): String =
        if (payment.amount % 1.0 == 0.0) "₦" + wholeMoney.format(payment.amount) else amount(payment)

    fun isPaid(payment: PaymentDto) = payment.status == "PAID"

    /** "Aug 12, 2021" in the phone's time zone, or null when not paid yet. */
    fun paidOn(payment: PaymentDto): String? =
        payment.paidAt?.let { Instant.parse(it).atZone(EventFormat.zone()).format(date) }

    /** "TEST BANK\nVisa" (bank, then card brand or channel). */
    fun method(payment: PaymentDto): String {
        val brand = payment.cardBrand?.replaceFirstChar { it.titlecase(Locale.ENGLISH) }
            ?: payment.channel?.replaceFirstChar { it.titlecase(Locale.ENGLISH) }
        return listOfNotNull(payment.bank, brand).joinToString("\n")
    }

    fun entertainerType(payment: PaymentDto): String =
        SetupOptions.entertainmentTypes.labelFor(payment.entertainerType) ?: payment.entertainerType.orEmpty()

    fun hours(payment: PaymentDto): Int? {
        val start = payment.eventStartsAt ?: return null
        val end = payment.eventEndsAt ?: return null
        return Duration.between(Instant.parse(start), Instant.parse(end)).toHours().toInt().coerceAtLeast(1)
    }

    fun place(payment: PaymentDto): String =
        listOfNotNull(payment.eventVenue, payment.eventCityLga, payment.eventState).filter { it.isNotBlank() }.joinToString(", ")
}
