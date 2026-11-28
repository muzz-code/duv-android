package com.ebookfrenzy.duvproject.ui.entertainer.work

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ebookfrenzy.duvproject.data.remote.ApiResult
import com.ebookfrenzy.duvproject.data.remote.dto.HireRequestDto
import com.ebookfrenzy.duvproject.data.remote.dto.ReviewDto
import com.ebookfrenzy.duvproject.data.repository.GigRepository
import com.ebookfrenzy.duvproject.data.repository.MyReviewsRepository
import com.ebookfrenzy.duvproject.ui.user.myevents.EventMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

/** Splits an entertainer's accepted and completed requests into upcoming and past bookings. */
object Bookings {
    data class Split(val upcoming: List<HireRequestDto>, val past: List<HireRequestDto>)

    /** Upcoming: accepted and not over, soonest first. Past: completed or over, latest first. */
    fun split(requests: List<HireRequestDto>, now: Instant = Instant.now()): Split {
        fun over(r: HireRequestDto) = r.event.endsAt?.let { !Instant.parse(it).isAfter(now) } ?: false
        val booked = requests.filter { it.status == "ACCEPTED" || it.status == "COMPLETED" }
        return Split(
            upcoming = booked.filter { it.status == "ACCEPTED" && !over(it) }.sortedBy { it.event.startsAt },
            past = booked.filter { it.status == "COMPLETED" || over(it) }.sortedByDescending { it.event.startsAt },
        )
    }
}

/** Entertainer "Bookings": upcoming and past. */
@HiltViewModel
class BookingsViewModel @Inject constructor(private val repository: GigRepository) : ViewModel() {

    data class State(val loading: Boolean = false, val bookings: Bookings.Split? = null)

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    var showingPast = false

    private val _messages = Channel<EventMessage>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    fun load() {
        if (_state.value.loading) return
        _state.value = _state.value.copy(loading = true)
        viewModelScope.launch {
            when (val result = repository.received()) {
                is ApiResult.Success -> _state.value = State(bookings = Bookings.split(result.data))
                is ApiResult.Failure -> {
                    _state.value = _state.value.copy(loading = false)
                    _messages.send(EventMessage.Text(result.message))
                }
            }
        }
    }
}

/** Entertainer "Reviews": what organisers said, with the average. */
@HiltViewModel
class MyReviewsViewModel @Inject constructor(private val repository: MyReviewsRepository) : ViewModel() {

    /** [average] is null with no reviews. */
    data class State(val loading: Boolean = false, val reviews: List<ReviewDto>? = null) {
        val average: Double? get() = reviews?.takeIf { it.isNotEmpty() }?.map { it.rating }?.average()
    }

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    private val _messages = Channel<EventMessage>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    fun load() {
        if (_state.value.loading) return
        _state.value = _state.value.copy(loading = true)
        viewModelScope.launch {
            when (val result = repository.reviews()) {
                is ApiResult.Success -> _state.value = State(reviews = result.data)
                is ApiResult.Failure -> {
                    _state.value = _state.value.copy(loading = false, reviews = _state.value.reviews ?: emptyList())
                    _messages.send(EventMessage.Text(result.message))
                }
            }
        }
    }
}
