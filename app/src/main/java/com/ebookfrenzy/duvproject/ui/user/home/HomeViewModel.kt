package com.ebookfrenzy.duvproject.ui.user.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ebookfrenzy.duvproject.data.remote.ApiResult
import com.ebookfrenzy.duvproject.data.remote.dto.EventDto
import com.ebookfrenzy.duvproject.data.remote.dto.HireRequestDto
import com.ebookfrenzy.duvproject.data.repository.EventRepository
import com.ebookfrenzy.duvproject.data.repository.HireRepository
import com.ebookfrenzy.duvproject.ui.user.myevents.EventFormat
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

/** Figma "User > Dashboard": the next few events and the latest requests. */
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val events: EventRepository,
    val hire: HireRepository,
) : ViewModel() {

    data class State(
        val loading: Boolean = false,
        /** Null until loaded. */
        val upcoming: List<EventDto>? = null,
        val requests: List<HireRequestDto>? = null,
    )

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    private val _messages = Channel<EventMessage>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    fun load() {
        if (_state.value.loading) return
        _state.value = _state.value.copy(loading = true)
        viewModelScope.launch {
            val eventsCall = async { events.myEvents() }
            val requestsCall = async { hire.myRequests() }
            val eventsResult = eventsCall.await()
            val requestsResult = requestsCall.await()
            val now = Instant.now()
            val upcoming = (eventsResult as? ApiResult.Success)?.data
                ?.filter { EventFormat.isUpcoming(it, now) }?.sortedBy { it.startsAt }?.take(SHOWN)
            // The backend lists requests newest first.
            val requests = (requestsResult as? ApiResult.Success)?.data?.take(SHOWN)
            _state.value = State(
                upcoming = upcoming ?: _state.value.upcoming ?: emptyList(),
                requests = requests ?: _state.value.requests ?: emptyList(),
            )
            listOf(eventsResult, requestsResult).filterIsInstance<ApiResult.Failure>().firstOrNull()
                ?.let { _messages.send(EventMessage.Text(it.message)) }
        }
    }

    private companion object {
        /** How many cards each row shows; "View all" opens the full list. */
        const val SHOWN = 10
    }
}
