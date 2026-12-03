package com.ebookfrenzy.duvproject.ui.entertainer.gigs

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ebookfrenzy.duvproject.R
import com.ebookfrenzy.duvproject.data.remote.ApiResult
import com.ebookfrenzy.duvproject.data.remote.dto.HireRequestDto
import com.ebookfrenzy.duvproject.data.repository.GigRepository
import com.ebookfrenzy.duvproject.ui.user.myevents.EventMessage
import com.ebookfrenzy.duvproject.ui.user.requests.RequestText
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

/** What the entertainer can do with a request right now. */
object GigRules {
    private fun upcoming(request: HireRequestDto, now: Instant) =
        RequestText.start(request)?.toInstant()?.isAfter(now) == true

    /** Accept or decline: still pending and the event hasn't started. */
    fun canAnswer(request: HireRequestDto, now: Instant = Instant.now()) =
        request.status == "PENDING" && upcoming(request, now)

    /** Pull out of an accepted booking before the event starts. */
    fun canCancel(request: HireRequestDto, now: Instant = Instant.now()) =
        request.status == "ACCEPTED" && upcoming(request, now)

    /**
     * New requests to answer first (soonest event first), then upcoming bookings, then everything else (newest
     * request first).
     */
    fun sorted(requests: List<HireRequestDto>, now: Instant = Instant.now()): List<HireRequestDto> {
        val answer = requests.filter { canAnswer(it, now) }.sortedBy { it.event.startsAt }
        val booked = requests.filter { canCancel(it, now) }.sortedBy { it.event.startsAt }
        val rest = (requests - answer.toSet() - booked.toSet()).sortedByDescending { it.createdAt ?: it.event.startsAt }
        return answer + booked + rest
    }
}

/** The entertainer's "Requests": what organisers asked them to do. */
@HiltViewModel
class GigRequestsViewModel @Inject constructor(private val repository: GigRepository) : ViewModel() {

    data class State(val loading: Boolean = false, val requests: List<HireRequestDto>? = null)

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    private val _messages = Channel<EventMessage>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    fun load() {
        if (_state.value.loading) return
        _state.value = _state.value.copy(loading = true)
        viewModelScope.launch {
            when (val result = repository.received()) {
                is ApiResult.Success -> _state.value = State(requests = GigRules.sorted(result.data))
                is ApiResult.Failure -> {
                    _state.value = _state.value.copy(loading = false)
                    _messages.send(EventMessage.Text(result.message))
                }
            }
        }
    }
}

/** One request: accept, decline (with an optional reason) or, once booked, cancel. */
@HiltViewModel
class GigDetailViewModel @Inject constructor(private val repository: GigRepository) : ViewModel() {

    data class State(val loading: Boolean = false, val request: HireRequestDto? = null)

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    private val _messages = Channel<EventMessage>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    fun load(id: Long) {
        _state.value = _state.value.copy(loading = true)
        viewModelScope.launch {
            when (val result = repository.request(id)) {
                is ApiResult.Success -> _state.value = State(request = result.data)
                is ApiResult.Failure -> {
                    _state.value = _state.value.copy(loading = false)
                    _messages.send(EventMessage.Text(result.message))
                }
            }
        }
    }

    fun accept() = change(R.string.gig_accepted) { repository.accept(it) }

    fun decline(reason: String) = change(R.string.gig_declined) { repository.decline(it, reason.trim().ifEmpty { null }) }

    fun cancel(reason: String) = change(R.string.gig_cancelled) { repository.cancel(it, reason.trim().ifEmpty { null }) }

    private fun change(@StringRes done: Int, call: suspend (Long) -> ApiResult<HireRequestDto>) {
        val request = _state.value.request ?: return
        if (_state.value.loading) return
        _state.value = _state.value.copy(loading = true)
        viewModelScope.launch {
            when (val result = call(request.id)) {
                is ApiResult.Success -> {
                    _state.value = State(request = result.data)
                    _messages.send(EventMessage.Res(done))
                }
                // e.g. "This clashes with another booking" when accepting.
                is ApiResult.Failure -> {
                    _state.value = _state.value.copy(loading = false)
                    _messages.send(EventMessage.Text(result.message))
                }
            }
        }
    }
}
