package com.ebookfrenzy.duvproject.data.remote.dto

/**
 * A payment for a booking (backend PaymentResponse) with what the receipt shows. Status is PENDING or PAID.
 * Amounts are naira; times are ISO-8601 instants.
 */
data class PaymentDto(
    val id: Long,
    val hireRequestId: Long,
    val eventTitle: String?,
    val entertainerStageName: String?,
    val clientName: String?,
    val amount: Double,
    val status: String,
    val recordedAt: String?,
    val paidAt: String?,
    val receiptNumber: String?,
    val reference: String?,
    val channel: String?,
    val cardBrand: String?,
    val cardLast4: String?,
    val bank: String?,
    val entertainerType: String?,
    val eventStartsAt: String?,
    val eventEndsAt: String?,
    val eventVenue: String?,
    val eventState: String?,
    val eventCityLga: String?,
)

/** Pay Now: open [authorizationUrl]; when the page reaches [callbackUrl], verify [paymentId]. */
data class CheckoutDto(val paymentId: Long, val reference: String, val authorizationUrl: String, val callbackUrl: String)
