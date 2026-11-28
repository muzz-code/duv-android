package com.ebookfrenzy.duvproject.ui.user.hire

import android.graphics.Bitmap
import android.util.LruCache
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ebookfrenzy.duvproject.R
import com.ebookfrenzy.duvproject.data.remote.ApiResult
import com.ebookfrenzy.duvproject.data.remote.dto.EntertainerDto
import com.ebookfrenzy.duvproject.data.remote.dto.EventDto
import com.ebookfrenzy.duvproject.data.repository.EntertainerFilters
import com.ebookfrenzy.duvproject.data.repository.EventRepository
import com.ebookfrenzy.duvproject.data.repository.HireRepository
import com.ebookfrenzy.duvproject.ui.entertainer.setup.decodePhoto
import com.ebookfrenzy.duvproject.ui.user.myevents.EventFormat
import com.ebookfrenzy.duvproject.ui.user.myevents.EventMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Entertainer photos, decoded once and kept while the app runs (keyed by photo path and size). */
object EntertainerPhotos {
    private val cache = object : LruCache<String, Bitmap>(16 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    suspend fun load(repository: HireRepository, path: String, sizePx: Int): Bitmap? {
        val key = "$path@$sizePx"
        cache.get(key)?.let { return it }
        val bytes = (repository.photo(path) as? ApiResult.Success)?.data ?: return null
        val bitmap = withContext(Dispatchers.Default) { decodePhoto(bytes, sizePx) } ?: return null
        cache.put(key, bitmap)
        return bitmap
    }
}

/** Figma "Hire Entertainers > Recommended": the user's upcoming events to choose from. */
@HiltViewModel
class HireFormViewModel @Inject constructor(private val events: EventRepository) : ViewModel() {

    /** Null until loaded. */
    private val _events = MutableStateFlow<List<EventDto>?>(null)
    val upcomingEvents: StateFlow<List<EventDto>?> = _events.asStateFlow()

    private val _messages = Channel<EventMessage>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    fun load() {
        viewModelScope.launch {
            when (val result = events.myEvents()) {
                is ApiResult.Success -> {
                    val now = Instant.now()
                    // Requests can only be made for events that haven't started (backend BR-4).
                    _events.value = result.data.filter { Instant.parse(it.startsAt).isAfter(now) }.sortedBy { it.startsAt }
                }
                is ApiResult.Failure -> _messages.send(EventMessage.Text(result.message))
            }
        }
    }

    /** Checks the choices before searching; returns an error message, or null when they're fine. */
    @StringRes
    fun validate(lowest: Long?, highest: Long?): Int? =
        if (lowest != null && highest != null && lowest > highest) R.string.hire_error_budget else null
}

/** Entertainers matching the Recommended choices. */
@HiltViewModel
class HireResultsViewModel @Inject constructor(val repository: HireRepository) : ViewModel() {

    data class State(val loading: Boolean = true, val results: List<EntertainerDto>? = null)

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    private val _messages = Channel<EventMessage>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    private var searched: EntertainerFilters? = null

    fun search(filters: EntertainerFilters) {
        if (filters == searched && _state.value.results != null) return
        searched = filters
        _state.value = State(loading = true)
        viewModelScope.launch {
            when (val result = repository.search(filters)) {
                is ApiResult.Success -> _state.value = State(loading = false, results = result.data)
                is ApiResult.Failure -> {
                    _state.value = State(loading = false, results = emptyList())
                    _messages.send(EventMessage.Text(result.message))
                }
            }
        }
    }
}

/** An entertainer's profile and sending them a request for the chosen event. */
@HiltViewModel
class HireProfileViewModel @Inject constructor(
    val repository: HireRepository,
    private val events: EventRepository,
) : ViewModel() {

    data class State(
        val loading: Boolean = false,
        val entertainer: EntertainerDto? = null,
        val event: EventDto? = null,
        val photo: Bitmap? = null,
    )

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    private val _messages = Channel<EventMessage>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    /** The event id once a request has been sent, so the screen can show that event. */
    private val _sent = Channel<Long>(Channel.BUFFERED)
    val sent = _sent.receiveAsFlow()

    fun load(entertainerId: Long, eventId: Long, photoSizePx: Int) {
        if (_state.value.entertainer != null) return
        _state.value = _state.value.copy(loading = true)
        viewModelScope.launch {
            val entertainer = repository.entertainer(entertainerId)
            val event = (events.event(eventId) as? ApiResult.Success)?.data
            when (entertainer) {
                is ApiResult.Success -> {
                    _state.value = State(entertainer = entertainer.data, event = event)
                    entertainer.data.photoUrl?.let { path ->
                        EntertainerPhotos.load(repository, path, photoSizePx)?.let {
                            _state.value = _state.value.copy(photo = it)
                        }
                    }
                }
                is ApiResult.Failure -> {
                    _state.value = _state.value.copy(loading = false)
                    _messages.send(EventMessage.Text(entertainer.message))
                }
            }
        }
    }

    /** [offer] is the amount typed in the dialog; returns false (and says why) when it isn't a valid amount. */
    fun request(offer: String, note: String): Boolean {
        val entertainer = _state.value.entertainer ?: return false
        val event = _state.value.event ?: return false
        val amount = offer.filter(Char::isDigit).toLongOrNull()?.takeIf { it > 0 }
        if (amount == null) {
            viewModelScope.launch { _messages.send(EventMessage.Res(R.string.hire_error_offer)) }
            return false
        }
        _state.value = _state.value.copy(loading = true)
        viewModelScope.launch {
            when (val result = repository.request(event.id, entertainer.id, amount, note.trim().ifBlank { null })) {
                is ApiResult.Success -> _sent.send(event.id)
                is ApiResult.Failure -> _messages.send(EventMessage.Text(result.message))
            }
            _state.value = _state.value.copy(loading = false)
        }
        return true
    }

    /** "Anniversary · Mon, NOV 30, 2026". */
    fun eventLabel(event: EventDto): String =
        "${EventFormat.typeLabel(event)} · ${EventFormat.detailDate(event).replace('\n', ' ')}"
}
