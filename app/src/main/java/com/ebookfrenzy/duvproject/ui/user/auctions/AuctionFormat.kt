package com.ebookfrenzy.duvproject.ui.user.auctions

import androidx.annotation.ColorRes
import com.ebookfrenzy.duvproject.R
import com.ebookfrenzy.duvproject.data.remote.dto.AuctionDto
import com.ebookfrenzy.duvproject.ui.entertainer.setup.SetupOptions
import com.ebookfrenzy.duvproject.ui.entertainer.setup.labelFor
import com.ebookfrenzy.duvproject.ui.user.myevents.EventFormat
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.util.Locale

/** How auctions are written in the app ("Bids close Dec 20, 11:59PM", "₦100,000 – ₦500,000"). */
object AuctionFormat {

    private val eventDate = DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.ENGLISH)
    private val moment = DateTimeFormatter.ofPattern("MMM d, h:mma", Locale.ENGLISH)

    /** "Thu, Dec 24, 2026 · Yaba, Lagos". */
    fun eventWhen(auction: AuctionDto): String {
        val start = Instant.parse(auction.event.startsAt).atZone(EventFormat.zone())
        return "${start.format(eventDate)} · ${auction.event.cityLga}, ${auction.event.state}"
    }

    fun moment(iso: String): String = Instant.parse(iso).atZone(EventFormat.zone()).format(moment)

    /** The line under the event: when bidding opens, closes, or closed (early, if a winner was picked before). */
    fun window(auction: AuctionDto, text: (Int, String) -> String, now: Instant = Instant.now()): String =
        when (AuctionStage.of(auction, now)) {
            AuctionStage.SCHEDULED -> text(R.string.auction_opens, moment(auction.opensAt!!))
            AuctionStage.OPEN -> text(R.string.auction_closes, moment(auction.closesAt))
            else -> if (Instant.parse(auction.closesAt).isAfter(now)) text(R.string.auction_ended_early, "")
            else text(R.string.auction_closed_on, moment(auction.closesAt))
        }

    /** "₦100,000 – ₦500,000", "Up to ₦500,000", "From ₦100,000", or null with no budget. */
    fun budget(auction: AuctionDto, text: (Int, String, String?) -> String): String? {
        val min = auction.minBudget?.toLong()?.let(SetupOptions::naira)
        val max = auction.maxBudget?.toLong()?.let(SetupOptions::naira)
        return when {
            min != null && max != null -> text(R.string.auction_budget_range, min, max)
            max != null -> text(R.string.auction_budget_up_to, max, null)
            min != null -> text(R.string.auction_budget_from, min, null)
            else -> null
        }
    }

    fun typeLabel(type: String?): String? = SetupOptions.entertainmentTypes.labelFor(type)

    /** The "Auction Details" lines (label, value), skipping what the organiser left empty. */
    fun details(
        auction: AuctionDto,
        string: (Int) -> String,
        format: (Int, String, String?) -> String,
        now: Instant = Instant.now(),
    ): List<Pair<Int, String>> = listOf(
        R.string.auction_label_status to string(AuctionStage.of(auction, now).label),
        R.string.auction_label_window to format(
            R.string.auction_window, auction.opensAt?.let(::moment) ?: string(R.string.auction_now), moment(auction.closesAt),
        ),
        R.string.auction_label_budget to budget(auction, format),
        R.string.auction_label_type to (typeLabel(auction.entertainerType) ?: string(R.string.auction_any_type)),
        R.string.auction_label_place to auction.placeOfEvent,
        R.string.auction_label_audience to auction.audienceSize,
        R.string.auction_label_age to auction.ageGroup,
        R.string.auction_label_genre to auction.preferredGenre,
        R.string.auction_label_language to auction.preferredLanguage,
    ).mapNotNull { (label, value) -> value?.takeIf { it.isNotBlank() }?.let { label to it } }

    @ColorRes
    fun colour(stage: AuctionStage): Int = when (stage) {
        AuctionStage.SCHEDULED -> R.color.auction_scheduled
        AuctionStage.OPEN -> R.color.auction_open
        AuctionStage.CLOSED -> R.color.auction_closed
        AuctionStage.AWARDED -> R.color.auction_awarded
        AuctionStage.CANCELLED -> R.color.auction_cancelled
    }
}
