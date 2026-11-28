package com.ebookfrenzy.duvproject.data.remote.dto

/**
 * "My Events", as exchanged with the backend's EventController (/api/v1/events). Times are ISO-8601 instants.
 * Enum values are the backend's names (e.g. "ANNIVERSARY"; status "ACTIVE" / "CANCELLED").
 */
data class EventDto(
    val id: Long,
    val title: String,
    val eventType: String,
    val startsAt: String,
    val endsAt: String,
    val venue: String?,
    val state: String,
    val cityLga: String,
    val description: String?,
    val isPublic: Boolean,
    val status: String,
    val streetAddress: String?,
    val city: String?,
    val landmark: String?,
    val addressNotes: String?,
)

/** Body for creating or editing an event (Figma "Add Event"). */
data class EventRequest(
    val title: String,
    val eventType: String,
    val startsAt: String,
    val endsAt: String,
    val state: String,
    val cityLga: String,
    val description: String?,
    val isPublic: Boolean = false,
    val streetAddress: String?,
    val city: String?,
    val landmark: String?,
    val addressNotes: String?,
    val venue: String? = null,
)

/** One page of a list endpoint. */
data class PageDto<T>(val items: List<T>, val page: Int, val size: Int, val totalItems: Long, val totalPages: Int)

/**
 * A hire request (backend HireRequestResponse). Status is PENDING, ACCEPTED, DECLINED, CANCELLED or COMPLETED;
 * [statusReason] explains a decline or cancellation. Times are ISO-8601 instants.
 */
data class HireRequestDto(
    val id: Long,
    val status: String,
    val event: HireEventSummary,
    val entertainer: HireEntertainerSummary,
    val statusReason: String? = null,
    val offeredPrice: Double? = null,
    val note: String? = null,
    val createdAt: String? = null,
) {
    data class HireEventSummary(
        val id: Long,
        val title: String? = null,
        val startsAt: String? = null,
        val endsAt: String? = null,
        val venue: String? = null,
        val state: String? = null,
        val cityLga: String? = null,
    )

    /** [photoUrl] is the entertainer's photo endpoint path, or null. */
    data class HireEntertainerSummary(
        val id: Long,
        val stageName: String?,
        val type: String?,
        val photoUrl: String? = null,
    )
}

/** Optional reason sent when cancelling a request. */
data class ReasonBody(val reason: String?)
