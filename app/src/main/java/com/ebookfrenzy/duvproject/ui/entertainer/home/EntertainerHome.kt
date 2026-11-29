package com.ebookfrenzy.duvproject.ui.entertainer.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ebookfrenzy.duvproject.data.remote.ApiResult
import com.ebookfrenzy.duvproject.data.remote.dto.AuctionDto
import com.ebookfrenzy.duvproject.data.remote.dto.HireRequestDto
import com.ebookfrenzy.duvproject.data.remote.dto.PaymentDto
import com.ebookfrenzy.duvproject.data.repository.BiddingRepository
import com.ebookfrenzy.duvproject.data.repository.GigRepository
import com.ebookfrenzy.duvproject.data.repository.PaymentRepository
import com.ebookfrenzy.duvproject.ui.entertainer.gigs.GigRules
import com.ebookfrenzy.duvproject.ui.entertainer.work.Bookings
import com.ebookfrenzy.duvproject.ui.user.myevents.EventMessage
import com.ebookfrenzy.duvproject.ui.user.payments.PaymentText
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

/**
 * What the approved entertainer's home shows (Figma "Entertainer > Dashboard"): the three card counts and the two
 * panels. A part is null while it hasn't loaded (or failed to), so the screen keeps what it had.
 */
data class EntertainerHome(
    /** Events card: accepted bookings still to come. */
    val upcoming: List<HireRequestDto>? = null,
    /** Auction card: auctions open to this entertainer's type. */
    val availableAuctions: Int? = null,
    /** Requests card: requests waiting for an answer. */
    val pendingRequests: Int? = null,
    /** Pending Payments panel: bookings the organiser hasn't paid for yet. */
    val pendingPayments: List<PaymentDto>? = null,
) {
    companion object {
        fun from(
            received: List<HireRequestDto>?,
            auctions: List<AuctionDto>?,
            payments: List<PaymentDto>?,
            now: Instant = Instant.now(),
        ) = EntertainerHome(
            upcoming = received?.let { Bookings.split(it, now).upcoming },
            availableAuctions = auctions?.size,
            pendingRequests = received?.count { GigRules.canAnswer(it, now) },
            pendingPayments = payments?.filterNot(PaymentText::isPaid),
        )
    }
}

@HiltViewModel
class EntertainerHomeViewModel @Inject constructor(
    private val gigs: GigRepository,
    private val bidding: BiddingRepository,
    private val payments: PaymentRepository,
) : ViewModel() {

    data class State(val loading: Boolean = false, val home: EntertainerHome = EntertainerHome())

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    private val _messages = Channel<EventMessage>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    fun load() {
        if (_state.value.loading) return
        _state.value = _state.value.copy(loading = true)
        viewModelScope.launch {
            val receivedCall = async { gigs.received() }
            val auctionsCall = async { bidding.open() }
            val paymentsCall = async { payments.payments(PaymentRepository.ENTERTAINER) }
            val received = receivedCall.await()
            val auctions = auctionsCall.await()
            val paid = paymentsCall.await()
            val results = listOf(received, auctions, paid)
            val fresh = EntertainerHome.from(
                received = (received as? ApiResult.Success)?.data,
                auctions = (auctions as? ApiResult.Success)?.data,
                payments = (paid as? ApiResult.Success)?.data,
            )
            val old = _state.value.home
            _state.value = State(
                home = EntertainerHome(
                    upcoming = fresh.upcoming ?: old.upcoming,
                    availableAuctions = fresh.availableAuctions ?: old.availableAuctions,
                    pendingRequests = fresh.pendingRequests ?: old.pendingRequests,
                    pendingPayments = fresh.pendingPayments ?: old.pendingPayments,
                ),
            )
            results.filterIsInstance<ApiResult.Failure>().firstOrNull()
                ?.let { _messages.send(EventMessage.Text(it.message)) }
        }
    }
}
