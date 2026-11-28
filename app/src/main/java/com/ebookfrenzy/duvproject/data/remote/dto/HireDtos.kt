package com.ebookfrenzy.duvproject.data.remote.dto

/**
 * An approved entertainer as any signed-in user sees them (backend PublicEntertainerResponse): no bank, ID or
 * emergency contact. Charges are in naira; [photoUrl] is the relative path of the photo endpoint, or null.
 */
data class EntertainerDto(
    val id: Long,
    val stageName: String,
    val entertainerType: String,
    val yearStarted: Int?,
    val baseCharge: Double?,
    val highestCharge: Double?,
    val state: String?,
    val cityLga: String?,
    val travelsToOtherStates: Boolean,
    val availableFor: List<String>?,
    val youtubeUrl: String?,
    val about: String?,
    val photoUrl: String?,
    val averageRating: Double?,
    val reviewCount: Long,
)

/** Body of POST /api/v1/hire-requests (REQ-1). */
data class CreateHireRequest(
    val eventId: Long,
    val entertainerId: Long,
    val offeredPrice: Long,
    val note: String?,
)
