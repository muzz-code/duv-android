package com.ebookfrenzy.duvproject.data.remote.dto

/**
 * An auction for one of the user's events (backend AuctionResponse). Status is OPEN, CLOSED, AWARDED or CANCELLED;
 * an OPEN auction whose [opensAt] is still ahead isn't taking bids yet. Times are ISO-8601 instants, money in naira.
 */
data class AuctionDto(
    val id: Long,
    val status: String,
    val entertainerType: String?,
    val maxBudget: Double?,
    val closesAt: String,
    val bidCount: Long,
    val winningBidId: Long?,
    val event: AuctionEventDto,
    val opensAt: String? = null,
    val minBudget: Double? = null,
    val placeOfEvent: String? = null,
    val audienceSize: String? = null,
    val ageGroup: String? = null,
    val preferredGenre: String? = null,
    val preferredLanguage: String? = null,
)

data class AuctionEventDto(
    val id: Long,
    val title: String,
    val eventType: String,
    val startsAt: String,
    val endsAt: String,
    val venue: String?,
    val state: String,
    val cityLga: String,
)

/** One entertainer's bid, cheapest first. [averageRating] is null until they have reviews. */
data class BidDto(
    val id: Long,
    val entertainerId: Long,
    val stageName: String?,
    val entertainerType: String?,
    val amount: Double,
    val message: String?,
    val updatedAt: String,
    val photoUrl: String? = null,
    val averageRating: Double? = null,
    val reviewCount: Long = 0,
)

/** Figma "Hire Entertainers > Auction". Leave [entertainerType] null for any type, [opensAt] null to open now. */
data class CreateAuctionBody(
    val closesAt: String,
    val maxBudget: Long?,
    val entertainerType: String?,
    val opensAt: String?,
    val minBudget: Long?,
    val placeOfEvent: String?,
    val audienceSize: String?,
    val ageGroup: String?,
    val preferredGenre: String?,
    val preferredLanguage: String?,
)

data class AwardBody(val bidId: Long)

/** Entertainer side: an auction they bid on, their bid, and whether the organiser chose it. */
data class MyBidDto(val auction: AuctionDto, val bid: BidDto, val won: Boolean)

/** Place or change a bid (whole naira). */
data class BidBody(val amount: Long, val message: String?)
