package com.ebookfrenzy.duvproject.ui.user.reviews

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ebookfrenzy.duvproject.R
import com.ebookfrenzy.duvproject.data.remote.ApiResult
import com.ebookfrenzy.duvproject.data.remote.dto.HireRequestDto
import com.ebookfrenzy.duvproject.data.remote.dto.ReviewBody
import com.ebookfrenzy.duvproject.data.repository.HireRepository
import com.ebookfrenzy.duvproject.data.repository.ReviewRepository
import com.ebookfrenzy.duvproject.ui.user.hire.EntertainerPhotos
import com.ebookfrenzy.duvproject.ui.user.myevents.EventMessage
import com.ebookfrenzy.duvproject.ui.user.requests.RequestText
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

/** "DJ at Wedding on Mon, Nov 30, 2026" (Figma: "MC at Ball on Mon, Aug 16, 2021"). */
fun reviewLine(request: HireRequestDto, template: (String, String, String) -> String): String {
    val date = RequestText.start(request)?.format(DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.ENGLISH)).orEmpty()
    return template(RequestText.type(request), request.event.title.orEmpty(), date)
}

/** Figma "Leave A Review": completed bookings waiting for a review. */
@HiltViewModel
class LeaveReviewViewModel @Inject constructor(
    private val reviews: ReviewRepository,
    val hire: HireRepository,
) : ViewModel() {

    data class State(val loading: Boolean = false, val pending: List<HireRequestDto>? = null)

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    private val _messages = Channel<EventMessage>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    fun load() {
        if (_state.value.loading) return
        _state.value = _state.value.copy(loading = true)
        viewModelScope.launch {
            when (val result = reviews.pending()) {
                is ApiResult.Success -> _state.value = State(pending = result.data)
                is ApiResult.Failure -> {
                    _state.value = _state.value.copy(loading = false, pending = _state.value.pending ?: emptyList())
                    _messages.send(EventMessage.Text(result.message))
                }
            }
        }
    }
}

/** Figma "Review Entertainer": four ratings and a comment for one completed booking. */
@HiltViewModel
class ReviewEntertainerViewModel @Inject constructor(
    private val reviews: ReviewRepository,
    private val hire: HireRepository,
) : ViewModel() {

    data class State(val loading: Boolean = false, val request: HireRequestDto? = null, val photo: Bitmap? = null)

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    private val _messages = Channel<EventMessage>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    /** The entertainer's name once the review is saved, so the screen can thank the user and close. */
    private val _done = Channel<String>(Channel.BUFFERED)
    val done = _done.receiveAsFlow()

    fun load(requestId: Long, photoSizePx: Int) {
        if (_state.value.request != null) return
        _state.value = State(loading = true)
        viewModelScope.launch {
            when (val result = hire.hireRequest(requestId)) {
                is ApiResult.Success -> {
                    _state.value = State(request = result.data)
                    result.data.entertainer.photoUrl?.let { path ->
                        EntertainerPhotos.load(hire, path, photoSizePx)?.let { _state.value = _state.value.copy(photo = it) }
                    }
                }
                is ApiResult.Failure -> {
                    _state.value = State()
                    _messages.send(EventMessage.Text(result.message))
                }
            }
        }
    }

    fun submit(professionalism: Int, accommodating: Int, overallTalent: Int, recommend: Int, comment: String) {
        val request = _state.value.request ?: return
        if (listOf(professionalism, accommodating, overallTalent, recommend).any { it !in 1..5 }) {
            viewModelScope.launch { _messages.send(EventMessage.Res(R.string.review_rate_all)) }
            return
        }
        _state.value = _state.value.copy(loading = true)
        viewModelScope.launch {
            val body = ReviewBody(professionalism, accommodating, overallTalent, recommend, comment.trim().ifBlank { null })
            when (val result = reviews.review(request.id, body)) {
                is ApiResult.Success -> _done.send(RequestText.name(request))
                is ApiResult.Failure -> _messages.send(EventMessage.Text(result.message))
            }
            _state.value = _state.value.copy(loading = false)
        }
    }
}
