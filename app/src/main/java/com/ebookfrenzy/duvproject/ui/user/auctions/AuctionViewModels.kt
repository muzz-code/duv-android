package com.ebookfrenzy.duvproject.ui.user.auctions

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ebookfrenzy.duvproject.R
import com.ebookfrenzy.duvproject.data.remote.ApiResult
import com.ebookfrenzy.duvproject.data.remote.dto.AuctionDto
import com.ebookfrenzy.duvproject.data.remote.dto.BidDto
import com.ebookfrenzy.duvproject.data.remote.dto.CreateAuctionBody
import com.ebookfrenzy.duvproject.data.remote.dto.EventDto
import com.ebookfrenzy.duvproject.data.repository.AuctionRepository
import com.ebookfrenzy.duvproject.data.repository.HireRepository
import com.ebookfrenzy.duvproject.ui.user.myevents.EventFormat
import com.ebookfrenzy.duvproject.ui.user.myevents.EventMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

/**
 * Choices for the Figma Auction form's dropdowns. Figma names the fields but not their options, so these are a
 * first list to confirm with the product owner. They're sent as text, so changing them needs no backend change.
 */
object AuctionOptions {
    val places = listOf(
        "Hotel or hall", "Outdoor or garden", "Place of worship", "Club or lounge", "Home", "Office", "Other",
    )
    val audienceSizes = listOf(
        "Under 50 guests", "50 – 100 guests", "100 – 300 guests", "300 – 500 guests", "Over 500 guests",
    )
    val ageGroups = listOf("Children", "Teenagers", "Young adults (18 – 35)", "Adults (35+)", "Mixed ages")
    val genres = listOf(
        "Afrobeats", "Amapiano", "Highlife", "Hip-hop", "R&B", "Gospel", "Jùjú", "Fújì", "Pop", "Old school", "Mixed",
    )
}

/** What a status chip says. [SCHEDULED] is an open auction whose start date is still ahead. */
enum class AuctionStage(@StringRes val label: Int) {
    SCHEDULED(R.string.auction_status_scheduled),
    OPEN(R.string.auction_status_open),
    CLOSED(R.string.auction_status_closed),
    AWARDED(R.string.auction_status_awarded),
    CANCELLED(R.string.auction_status_cancelled);

    companion object {
        fun of(auction: AuctionDto, now: Instant = Instant.now()): AuctionStage = when (auction.status) {
            "OPEN" -> if (auction.opensAt != null && Instant.parse(auction.opensAt).isAfter(now)) SCHEDULED else OPEN
            "CLOSED" -> CLOSED
            "AWARDED" -> AWARDED
            else -> CANCELLED
        }
    }
}

/** What the Auction form holds. Dates and choices are null until picked; budgets are whole naira. */
data class AuctionForm(
    val event: EventDto?,
    val entertainerType: String?,
    val place: String?,
    val audienceSize: String?,
    val ageGroup: String?,
    val genre: String?,
    val language: String,
    val startDate: LocalDate?,
    val endDate: LocalDate?,
    val baseBudget: Long?,
    val highestBudget: Long?,
)

/** Figma "Hire Entertainers > Auction": opens an auction for one of the user's upcoming events. */
@HiltViewModel
class CreateAuctionViewModel @Inject constructor(private val repository: AuctionRepository) : ViewModel() {

    private val _sending = MutableStateFlow(false)
    val sending: StateFlow<Boolean> = _sending.asStateFlow()

    private val _messages = Channel<EventMessage>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    /** Fires with the new auction's id. */
    private val _created = Channel<Long>(Channel.BUFFERED)
    val created = _created.receiveAsFlow()

    fun create(form: AuctionForm, now: Instant = Instant.now()) {
        if (_sending.value) return
        val body = build(form, now).let { result ->
            when (result) {
                is Built.Body -> result.body
                is Built.Error -> return reject(result.message)
            }
        }
        _sending.value = true
        viewModelScope.launch {
            when (val result = repository.create(form.event!!.id, body)) {
                is ApiResult.Success -> _created.send(result.data.id)
                is ApiResult.Failure -> _messages.send(EventMessage.Text(result.message))
            }
            _sending.value = false
        }
    }

    private fun reject(@StringRes message: Int) {
        viewModelScope.launch { _messages.send(EventMessage.Res(message)) }
    }

    sealed interface Built {
        data class Body(val body: CreateAuctionBody) : Built
        data class Error(@StringRes val message: Int) : Built
    }

    companion object {
        private val LAST_MINUTE: LocalTime = LocalTime.of(23, 59)

        /**
         * Bidding opens at the start of the start date (straight away if that's today) and closes at 11:59 PM on the
         * end date, or when the event starts if that's sooner. The backend needs it to close before the event.
         */
        fun build(form: AuctionForm, now: Instant): Built {
            val event = form.event ?: return Built.Error(R.string.auction_error_event)
            val startDate = form.startDate ?: return Built.Error(R.string.auction_error_dates)
            val endDate = form.endDate ?: return Built.Error(R.string.auction_error_dates)
            if (endDate.isBefore(startDate)) return Built.Error(R.string.auction_error_end_before_start)
            val eventStart = Instant.parse(event.startsAt)
            val eventDay = eventStart.atZone(EventFormat.zone()).toLocalDate()
            if (endDate.isAfter(eventDay)) return Built.Error(R.string.auction_error_after_event)
            val endOfDay = endDate.atTime(LAST_MINUTE).atZone(EventFormat.zone()).toInstant()
            val closesAt = minOf(endOfDay, eventStart)
            val opensAt = startDate.atTime(LocalTime.MIDNIGHT).atZone(EventFormat.zone()).toInstant()
            if (!closesAt.isAfter(now) || !closesAt.isAfter(opensAt)) return Built.Error(R.string.auction_error_end_passed)
            if (form.baseBudget != null && form.highestBudget != null && form.baseBudget > form.highestBudget) {
                return Built.Error(R.string.hire_error_budget)
            }
            return Built.Body(
                CreateAuctionBody(
                    closesAt = closesAt.toString(),
                    maxBudget = form.highestBudget,
                    entertainerType = form.entertainerType,
                    opensAt = opensAt.takeIf { it.isAfter(now) }?.toString(),
                    minBudget = form.baseBudget,
                    placeOfEvent = form.place,
                    audienceSize = form.audienceSize,
                    ageGroup = form.ageGroup,
                    preferredGenre = form.genre,
                    preferredLanguage = form.language.trim().ifEmpty { null },
                ),
            )
        }
    }
}

/** Figma "Auctions": the user's auctions (or the empty state). */
@HiltViewModel
class AuctionsViewModel @Inject constructor(private val repository: AuctionRepository) : ViewModel() {

    data class State(val loading: Boolean = false, val auctions: List<AuctionDto>? = null)

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    private val _messages = Channel<EventMessage>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    fun load() {
        if (_state.value.loading) return
        _state.value = _state.value.copy(loading = true)
        viewModelScope.launch {
            when (val result = repository.myAuctions()) {
                is ApiResult.Success -> _state.value = State(auctions = result.data)
                is ApiResult.Failure -> {
                    _state.value = _state.value.copy(loading = false)
                    _messages.send(EventMessage.Text(result.message))
                }
            }
        }
    }
}

/** One auction: its details and bids, choosing the winner, or cancelling it. */
@HiltViewModel
class AuctionDetailViewModel @Inject constructor(
    private val repository: AuctionRepository,
    /** For the bidders' photos. */
    val hire: HireRepository,
) : ViewModel() {

    data class State(val loading: Boolean = false, val auction: AuctionDto? = null, val bids: List<BidDto> = emptyList())

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    private val _messages = Channel<EventMessage>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    fun load(id: Long) {
        _state.value = _state.value.copy(loading = true)
        viewModelScope.launch {
            val auction = repository.auction(id)
            val bids = repository.bids(id)
            _state.value = State(
                auction = (auction as? ApiResult.Success)?.data ?: _state.value.auction,
                bids = (bids as? ApiResult.Success)?.data ?: _state.value.bids,
            )
            listOf(auction, bids).filterIsInstance<ApiResult.Failure>().firstOrNull()
                ?.let { _messages.send(EventMessage.Text(it.message)) }
        }
    }

    /** The organiser can choose once bidding has started, and until a winner is picked or it's cancelled. */
    fun canChoose(auction: AuctionDto, now: Instant = Instant.now()) =
        AuctionStage.of(auction, now) in setOf(AuctionStage.OPEN, AuctionStage.CLOSED)

    fun award(bid: BidDto) = change(R.string.auction_awarded) { repository.award(it, bid.id) }

    fun cancel() = change(R.string.auction_cancelled) { repository.cancel(it) }

    private fun change(@StringRes done: Int, call: suspend (Long) -> ApiResult<AuctionDto>) {
        val auction = _state.value.auction ?: return
        if (_state.value.loading) return
        _state.value = _state.value.copy(loading = true)
        viewModelScope.launch {
            when (val result = call(auction.id)) {
                is ApiResult.Success -> {
                    _state.value = _state.value.copy(auction = result.data)
                    _messages.send(EventMessage.Res(done))
                }
                is ApiResult.Failure -> _messages.send(EventMessage.Text(result.message))
            }
            _state.value = _state.value.copy(loading = false)
        }
    }
}
