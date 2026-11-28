package com.ebookfrenzy.duvproject.ui.user.myevents

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ebookfrenzy.duvproject.R
import com.ebookfrenzy.duvproject.data.remote.ApiResult
import com.ebookfrenzy.duvproject.data.remote.dto.EventDto
import com.ebookfrenzy.duvproject.data.remote.dto.EventRequest
import com.ebookfrenzy.duvproject.data.remote.dto.HireRequestDto
import com.ebookfrenzy.duvproject.data.repository.EventRepository
import com.ebookfrenzy.duvproject.ui.entertainer.setup.SetupOptions
import com.ebookfrenzy.duvproject.ui.entertainer.setup.valueFor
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

/** One-off results to show as a snackbar (a string resource or the server's message). */
sealed interface EventMessage {
    data class Res(@StringRes val text: Int) : EventMessage
    data class Text(val text: String) : EventMessage
}

/** Upcoming and past lists (Figma "Upcoming Events" / "Past Events"). */
@HiltViewModel
class MyEventsViewModel @Inject constructor(private val repository: EventRepository) : ViewModel() {

    data class State(
        val loading: Boolean = false,
        /** Null until the first load finishes. */
        val upcoming: List<EventDto>? = null,
        /** Most recent first. */
        val past: List<EventDto>? = null,
    )

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    private val _messages = Channel<EventMessage>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    fun load() {
        if (_state.value.loading) return
        _state.value = _state.value.copy(loading = true)
        viewModelScope.launch {
            when (val result = repository.myEvents()) {
                is ApiResult.Success -> {
                    val now = Instant.now()
                    val (upcoming, past) = result.data.partition { EventFormat.isUpcoming(it, now) }
                    _state.value = State(upcoming = upcoming.sortedBy { it.startsAt }, past = past.sortedByDescending { it.startsAt })
                }
                is ApiResult.Failure -> {
                    _state.value = _state.value.copy(loading = false)
                    _messages.send(EventMessage.Text(result.message))
                }
            }
        }
    }
}

/** Figma "Your Events": one event and the requests made for it; Edit / Delete / Share. */
@HiltViewModel
class EventDetailViewModel @Inject constructor(private val repository: EventRepository) : ViewModel() {

    data class State(
        val loading: Boolean = false,
        val event: EventDto? = null,
        val requests: List<HireRequestDto> = emptyList(),
        /** Set once the event has been cancelled, so the screen can close. */
        val deleted: Boolean = false,
    )

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    private val _messages = Channel<EventMessage>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    fun load(id: Long) {
        _state.value = _state.value.copy(loading = true)
        viewModelScope.launch {
            when (val event = repository.event(id)) {
                is ApiResult.Success -> {
                    // Requests are a nice-to-have here: show the event even if they can't be loaded.
                    val requests = (repository.requestsFor(id) as? ApiResult.Success)?.data.orEmpty()
                    _state.value = State(event = event.data, requests = requests)
                }
                is ApiResult.Failure -> {
                    _state.value = _state.value.copy(loading = false)
                    _messages.send(EventMessage.Text(event.message))
                }
            }
        }
    }

    fun delete() {
        val event = _state.value.event ?: return
        _state.value = _state.value.copy(loading = true)
        viewModelScope.launch {
            when (val result = repository.cancel(event.id)) {
                is ApiResult.Success -> {
                    _messages.send(EventMessage.Res(R.string.events_deleted))
                    _state.value = _state.value.copy(loading = false, deleted = true)
                }
                is ApiResult.Failure -> {
                    _state.value = _state.value.copy(loading = false)
                    _messages.send(EventMessage.Text(result.message))
                }
            }
        }
    }
}

/** What the Add Event form holds, as shown on screen. */
data class EventForm(
    val type: String,
    val date: String,
    val startTime: LocalTime?,
    val durationHours: Int?,
    val moreInfo: String,
    val street: String,
    val state: String,
    val lga: String,
    val city: String,
    val landmark: String,
    val addressNotes: String,
)

/** Figma "Add Event" (also edits an event). */
@HiltViewModel
class AddEventViewModel @Inject constructor(private val repository: EventRepository) : ViewModel() {

    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    /** The event being edited, once loaded (null when adding). */
    private val _editing = MutableStateFlow<EventDto?>(null)
    val editing: StateFlow<EventDto?> = _editing.asStateFlow()

    /** The saved event, so the screen can close (and show it). */
    private val _saved = Channel<EventDto>(Channel.BUFFERED)
    val saved = _saved.receiveAsFlow()

    private val _messages = Channel<EventMessage>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    var prefilled = false

    fun loadForEdit(id: Long) {
        if (_editing.value != null) return
        _loading.value = true
        viewModelScope.launch {
            when (val result = repository.event(id)) {
                is ApiResult.Success -> _editing.value = result.data
                is ApiResult.Failure -> _messages.send(EventMessage.Text(result.message))
            }
            _loading.value = false
        }
    }

    fun save(form: EventForm, now: Instant = Instant.now()) {
        if (_loading.value) return
        val type = SetupOptions.eventTypes.valueFor(form.type) ?: return
        val date = SetupOptions.parseUiDate(form.date) ?: return reject(R.string.events_error_date)
        val time = form.startTime ?: return
        val hours = form.durationHours ?: return
        val start = EventFormat.startOf(date, time)
        if (date.isBefore(LocalDate.now(EventFormat.zone()))) return reject(R.string.events_error_date)
        if (!start.toInstant().isAfter(now)) return reject(R.string.events_error_start_passed)
        val request = EventRequest(
            title = form.type,
            eventType = type,
            startsAt = start.toInstant().toString(),
            endsAt = start.plusHours(hours.toLong()).toInstant().toString(),
            state = form.state.trim(),
            cityLga = form.lga.trim(),
            description = form.moreInfo.trim().ifBlank { null },
            isPublic = _editing.value?.isPublic ?: false,
            streetAddress = form.street.trim().ifBlank { null },
            city = form.city.trim().ifBlank { null },
            landmark = form.landmark.trim().ifBlank { null },
            addressNotes = form.addressNotes.trim().ifBlank { null },
            venue = _editing.value?.venue,
        )
        _loading.value = true
        viewModelScope.launch {
            when (val result = repository.save(_editing.value?.id, request)) {
                is ApiResult.Success -> {
                    _messages.send(EventMessage.Res(R.string.events_saved))
                    _saved.send(result.data)
                }
                is ApiResult.Failure -> _messages.send(EventMessage.Text(result.message))
            }
            _loading.value = false
        }
    }

    private fun reject(@StringRes message: Int) {
        viewModelScope.launch { _messages.send(EventMessage.Res(message)) }
    }
}
