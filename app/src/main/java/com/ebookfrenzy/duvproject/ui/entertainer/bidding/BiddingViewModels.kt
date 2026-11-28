package com.ebookfrenzy.duvproject.ui.entertainer.bidding

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ebookfrenzy.duvproject.R
import com.ebookfrenzy.duvproject.data.remote.ApiResult
import com.ebookfrenzy.duvproject.data.remote.dto.AuctionDto
import com.ebookfrenzy.duvproject.data.remote.dto.BidDto
import com.ebookfrenzy.duvproject.data.remote.dto.MyBidDto
import com.ebookfrenzy.duvproject.data.repository.BiddingRepository
import com.ebookfrenzy.duvproject.ui.user.auctions.AuctionStage
import com.ebookfrenzy.duvproject.ui.user.myevents.EventMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

/** How an auction the entertainer bid on turned out. */
enum class BidOutcome(@StringRes val label: Int) {
    WAITING(R.string.bidding_outcome_waiting),
    WON(R.string.bidding_outcome_won),
    LOST(R.string.bidding_outcome_lost),
    CANCELLED(R.string.bidding_outcome_cancelled);

    companion object {
        fun of(item: MyBidDto): BidOutcome = when {
            item.won -> WON
            item.auction.status == "AWARDED" -> LOST
            item.auction.status == "CANCELLED" -> CANCELLED
            else -> WAITING
        }
    }
}

/** Entertainer "Auctions": what's open to bid on, and the auctions they bid on. */
@HiltViewModel
class BiddingListViewModel @Inject constructor(private val repository: BiddingRepository) : ViewModel() {

    /** [notApproved] when the backend says only approved entertainers can bid. */
    data class State(
        val loading: Boolean = false,
        val open: List<AuctionDto>? = null,
        val myBids: List<MyBidDto>? = null,
        val notApproved: Boolean = false,
    )

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    var showingMine = false

    private val _messages = Channel<EventMessage>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    fun load() {
        if (_state.value.loading) return
        _state.value = _state.value.copy(loading = true)
        viewModelScope.launch {
            val open = async { repository.open() }
            val mine = async { repository.myBids() }
            val results = listOf(open.await(), mine.await())
            val failure = results.filterIsInstance<ApiResult.Failure>().firstOrNull()
            if (failure?.code == FORBIDDEN) {
                _state.value = State(notApproved = true)
                return@launch
            }
            _state.value = State(
                open = (open.await() as? ApiResult.Success)?.data ?: _state.value.open,
                myBids = (mine.await() as? ApiResult.Success)?.data ?: _state.value.myBids,
            )
            failure?.let { _messages.send(EventMessage.Text(it.message)) }
        }
    }

    private companion object {
        const val FORBIDDEN = "FORBIDDEN"
    }
}

/** One auction from the entertainer's side: what's wanted, and placing or changing their bid. */
@HiltViewModel
class BidViewModel @Inject constructor(private val repository: BiddingRepository) : ViewModel() {

    data class State(val loading: Boolean = false, val auction: AuctionDto? = null, val myBid: BidDto? = null)

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    /** Set once the form has been filled from their existing bid. */
    var prefilled = false

    private val _messages = Channel<EventMessage>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    fun load(id: Long) {
        _state.value = _state.value.copy(loading = true)
        viewModelScope.launch {
            val auction = repository.auction(id)
            val bid = repository.myBid(id)
            _state.value = State(
                auction = (auction as? ApiResult.Success)?.data ?: _state.value.auction,
                myBid = (bid as? ApiResult.Success)?.data ?: _state.value.myBid,
            )
            listOf(auction, bid).filterIsInstance<ApiResult.Failure>().firstOrNull()
                ?.let { _messages.send(EventMessage.Text(it.message)) }
        }
    }

    /** Bidding is open: started, not closed, no winner yet. */
    fun canBid(auction: AuctionDto, now: Instant = Instant.now()) = AuctionStage.of(auction, now) == AuctionStage.OPEN

    /** [amount] is whole naira; above the organiser's highest budget the backend refuses with its own message. */
    fun bid(amount: Long?, message: String) {
        val auction = _state.value.auction ?: return
        if (_state.value.loading) return
        if (amount == null || amount <= 0) {
            viewModelScope.launch { _messages.send(EventMessage.Res(R.string.bidding_error_amount)) }
            return
        }
        _state.value = _state.value.copy(loading = true)
        viewModelScope.launch {
            val updating = _state.value.myBid != null
            when (val result = repository.bid(auction.id, amount, message.trim().ifEmpty { null })) {
                is ApiResult.Success -> {
                    _state.value = _state.value.copy(loading = false, myBid = result.data)
                    _messages.send(EventMessage.Res(if (updating) R.string.bidding_updated else R.string.bidding_placed))
                }
                is ApiResult.Failure -> {
                    _state.value = _state.value.copy(loading = false)
                    _messages.send(EventMessage.Text(result.message))
                }
            }
        }
    }
}
