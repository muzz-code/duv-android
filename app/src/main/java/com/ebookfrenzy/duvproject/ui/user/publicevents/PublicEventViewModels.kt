package com.ebookfrenzy.duvproject.ui.user.publicevents

import android.graphics.Bitmap
import android.util.LruCache
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ebookfrenzy.duvproject.R
import com.ebookfrenzy.duvproject.data.remote.ApiResult
import com.ebookfrenzy.duvproject.data.remote.dto.EventDto
import com.ebookfrenzy.duvproject.data.remote.dto.EventRequest
import com.ebookfrenzy.duvproject.data.repository.PublicEventRepository
import com.ebookfrenzy.duvproject.ui.entertainer.setup.decodePhoto
import com.ebookfrenzy.duvproject.ui.user.myevents.EventFormat
import com.ebookfrenzy.duvproject.ui.user.myevents.EventMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Event photos, decoded once per size and kept while the app runs. A new upload clears that event's entries. */
object EventPhotos {
    private val cache = object : LruCache<String, Bitmap>(16 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    suspend fun load(repository: PublicEventRepository, eventId: Long, sizePx: Int): Bitmap? {
        val key = "$eventId@$sizePx"
        cache.get(key)?.let { return it }
        val bytes = (repository.photo(eventId) as? ApiResult.Success)?.data ?: return null
        val bitmap = withContext(Dispatchers.Default) { decodePhoto(bytes, sizePx) } ?: return null
        cache.put(key, bitmap)
        return bitmap
    }

    fun forget(eventId: Long) {
        cache.snapshot().keys.filter { it.startsWith("$eventId@") }.forEach(cache::remove)
    }
}

/** What a public event's status chip says (Figma "Your Public Events" shows "Pending" on the photo). */
enum class PublicStatus(@StringRes val label: Int) {
    PENDING(R.string.public_status_pending),
    APPROVED(R.string.public_status_approved),
    REJECTED(R.string.public_status_rejected),
    CANCELLED(R.string.public_status_cancelled),
    ENDED(R.string.public_status_ended);

    companion object {
        /** Cancelled and finished events say so whatever DUV decided; otherwise DUV's review decides. */
        fun of(event: EventDto, now: Instant = Instant.now()): PublicStatus = when {
            event.status == "CANCELLED" -> CANCELLED
            !EventFormat.isUpcoming(event, now) -> ENDED
            event.publicReview == "APPROVED" -> APPROVED
            event.publicReview == "REJECTED" -> REJECTED
            else -> PENDING
        }
    }
}

/** Figma "Public Events": everyone's approved upcoming events, and "Your Public Events" with their status. */
@HiltViewModel
class PublicEventsViewModel @Inject constructor(val repository: PublicEventRepository) : ViewModel() {

    /** Lists are null until loaded. */
    data class State(val loading: Boolean = false, val upcoming: List<EventDto>? = null, val mine: List<EventDto>? = null)

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    /** Which tab is showing; kept here so it survives rotation and coming back from a detail. */
    var showingMine = false

    private val _messages = Channel<EventMessage>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    fun load() {
        if (_state.value.loading) return
        _state.value = _state.value.copy(loading = true)
        viewModelScope.launch {
            val upcoming = repository.upcoming()
            val mine = repository.mine()
            _state.value = State(
                upcoming = (upcoming as? ApiResult.Success)?.data ?: _state.value.upcoming,
                // Soonest first, with finished and cancelled events after the live ones.
                mine = (mine as? ApiResult.Success)?.data?.sortedWith(
                    compareBy<EventDto> { PublicStatus.of(it) in setOf(PublicStatus.ENDED, PublicStatus.CANCELLED) }
                        .thenBy { it.startsAt },
                ) ?: _state.value.mine,
            )
            listOf(upcoming, mine).filterIsInstance<ApiResult.Failure>().firstOrNull()
                ?.let { _messages.send(EventMessage.Text(it.message)) }
        }
    }
}

/** One public event (Figma public event detail). The owner also sees DUV's review and can edit or cancel. */
@HiltViewModel
class PublicEventDetailViewModel @Inject constructor(val repository: PublicEventRepository) : ViewModel() {

    data class State(val loading: Boolean = false, val event: EventDto? = null, val photo: Bitmap? = null)

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    private val _messages = Channel<EventMessage>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    fun load(id: Long, photoWidthPx: Int) {
        _state.value = _state.value.copy(loading = true)
        viewModelScope.launch {
            when (val result = repository.event(id)) {
                is ApiResult.Success -> {
                    _state.value = _state.value.copy(loading = false, event = result.data)
                    if (result.data.photoUrl != null) {
                        EventPhotos.load(repository, id, photoWidthPx)?.let { _state.value = _state.value.copy(photo = it) }
                    }
                }
                is ApiResult.Failure -> {
                    _state.value = _state.value.copy(loading = false)
                    _messages.send(EventMessage.Text(result.message))
                }
            }
        }
    }

    fun cancel() {
        val event = _state.value.event ?: return
        _state.value = _state.value.copy(loading = true)
        viewModelScope.launch {
            when (val result = repository.cancel(event.id)) {
                is ApiResult.Success -> {
                    _state.value = _state.value.copy(event = result.data)
                    _messages.send(EventMessage.Res(R.string.public_cancelled))
                }
                is ApiResult.Failure -> _messages.send(EventMessage.Text(result.message))
            }
            _state.value = _state.value.copy(loading = false)
        }
    }
}

/** What the Add Public Event form holds. Dates and times are null until picked. */
data class PublicEventForm(
    val name: String,
    val startDate: LocalDate?,
    val startTime: LocalTime?,
    val endDate: LocalDate?,
    val endTime: LocalTime?,
    val organizer: String,
    val address: String,
    val state: String,
    val lga: String,
    val venue: String,
    val link: String,
    val moreInfo: String,
)

/** Figma "Add Public Event": the form, then the photo (if one was picked) once the event exists. */
@HiltViewModel
class AddPublicEventViewModel @Inject constructor(val repository: PublicEventRepository) : ViewModel() {

    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    /** The event being edited (null when adding). */
    private val _editing = MutableStateFlow<EventDto?>(null)
    val editing: StateFlow<EventDto?> = _editing.asStateFlow()
    var prefilled = false

    /** Photo chosen on this screen, already compressed; sent after the event is saved. */
    var photo: ByteArray? = null

    private val _messages = Channel<EventMessage>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    /** Fires with the saved event's id (the screen then drops any cached copy of its old photo). */
    private val _saved = Channel<Long>(Channel.BUFFERED)
    val saved = _saved.receiveAsFlow()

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

    fun save(form: PublicEventForm, now: Instant = Instant.now()) {
        if (_loading.value) return
        if (form.startDate == null || form.startTime == null || form.endDate == null || form.endTime == null) {
            return reject(R.string.public_error_dates)
        }
        val start = EventFormat.startOf(form.startDate, form.startTime)
        val end = EventFormat.startOf(form.endDate, form.endTime)
        if (!start.toInstant().isAfter(now)) return reject(R.string.events_error_start_passed)
        if (!end.isAfter(start)) return reject(R.string.public_error_end_before_start)
        val link = form.link.trim()
        if (link.isNotEmpty() && !LINK.matches(link)) return reject(R.string.public_error_link)
        val request = EventRequest(
            title = form.name.trim(),
            eventType = _editing.value?.eventType,
            startsAt = start.toInstant().toString(),
            endsAt = end.toInstant().toString(),
            state = form.state,
            cityLga = form.lga,
            description = form.moreInfo.trim().ifEmpty { null },
            isPublic = true,
            streetAddress = form.address.trim().ifEmpty { null },
            city = null,
            landmark = null,
            addressNotes = null,
            venue = form.venue.trim(),
            organizer = form.organizer.trim().ifEmpty { null },
            eventLink = link.ifEmpty { null },
        )
        _loading.value = true
        viewModelScope.launch {
            when (val result = repository.save(_editing.value?.id, request)) {
                is ApiResult.Success -> {
                    val id = result.data.id
                    val jpeg = photo
                    if (jpeg != null) {
                        // The event is saved either way; a failed photo just says so.
                        val upload = repository.uploadPhoto(id, jpeg)
                        if (upload is ApiResult.Failure) _messages.send(EventMessage.Text(upload.message))
                    }
                    _saved.send(id)
                }
                is ApiResult.Failure -> _messages.send(EventMessage.Text(result.message))
            }
            _loading.value = false
        }
    }

    private fun reject(@StringRes message: Int) {
        viewModelScope.launch { _messages.send(EventMessage.Res(message)) }
    }

    private companion object {
        /** Same rule as the backend: a web link starting with http:// or https://. */
        val LINK = Regex("^https?://\\S+$")
    }
}
