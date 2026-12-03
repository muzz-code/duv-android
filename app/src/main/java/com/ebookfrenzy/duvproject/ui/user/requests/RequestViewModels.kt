package com.ebookfrenzy.duvproject.ui.user.requests

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ebookfrenzy.duvproject.R
import com.ebookfrenzy.duvproject.data.remote.ApiResult
import com.ebookfrenzy.duvproject.data.remote.dto.HireRequestDto
import com.ebookfrenzy.duvproject.data.remote.dto.PaymentDto
import com.ebookfrenzy.duvproject.data.repository.HireRepository
import com.ebookfrenzy.duvproject.data.repository.PaymentRepository
import com.ebookfrenzy.duvproject.data.repository.ReviewRepository
import com.ebookfrenzy.duvproject.ui.user.hire.EntertainerPhotos
import com.ebookfrenzy.duvproject.ui.user.myevents.EventMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

/** Figma "User > Request": every request the user has sent, newest first. */
@HiltViewModel
class RequestsViewModel @Inject constructor(val repository: HireRepository) : ViewModel() {

    data class State(val loading: Boolean = false, val requests: List<HireRequestDto>? = null)

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    private val _messages = Channel<EventMessage>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    fun load() {
        if (_state.value.loading) return
        _state.value = _state.value.copy(loading = true)
        viewModelScope.launch {
            when (val result = repository.myRequests()) {
                is ApiResult.Success -> _state.value = State(requests = result.data)
                is ApiResult.Failure -> {
                    _state.value = _state.value.copy(loading = false, requests = _state.value.requests ?: emptyList())
                    _messages.send(EventMessage.Text(result.message))
                }
            }
        }
    }
}

/** One request: what was offered, the answer, and Cancel / Mark as Completed. */
@HiltViewModel
class RequestDetailViewModel @Inject constructor(
    private val repository: HireRepository,
    private val payments: PaymentRepository,
    private val reviews: ReviewRepository,
) : ViewModel() {

    /**
     * [payment] is this booking's payment record, once there is one (Pay Now creates it). [reviewed] is true once a
     * completed booking has been reviewed (it's no longer among the ones waiting for a review), so the screen stops
     * offering "Leave a Review", which the backend would refuse (one review per booking).
     */
    data class State(
        val loading: Boolean = false,
        val request: HireRequestDto? = null,
        val photo: Bitmap? = null,
        val payment: PaymentDto? = null,
        val reviewed: Boolean = false,
    )

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    private val _messages = Channel<EventMessage>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    fun load(id: Long, photoSizePx: Int) {
        _state.value = _state.value.copy(loading = true)
        viewModelScope.launch {
            when (val result = repository.hireRequest(id)) {
                is ApiResult.Success -> {
                    val payment = (payments.payments() as? ApiResult.Success)?.data?.firstOrNull { it.hireRequestId == id }
                    val reviewed = result.data.status == "COMPLETED" &&
                        (reviews.pending() as? ApiResult.Success)?.data?.none { it.id == id } == true
                    _state.value = _state.value.copy(
                        loading = false, request = result.data, payment = payment, reviewed = reviewed,
                    )
                    val path = result.data.entertainer.photoUrl
                    if (path != null && _state.value.photo == null) {
                        EntertainerPhotos.load(repository, path, photoSizePx)?.let { _state.value = _state.value.copy(photo = it) }
                    }
                }
                is ApiResult.Failure -> {
                    _state.value = _state.value.copy(loading = false)
                    _messages.send(EventMessage.Text(result.message))
                }
            }
        }
    }

    fun cancel() = act(R.string.request_cancelled) { repository.cancel(it) }

    fun complete() = act(R.string.request_completed) { repository.complete(it) }

    private fun act(done: Int, call: suspend (Long) -> ApiResult<HireRequestDto>) {
        val request = _state.value.request ?: return
        _state.value = _state.value.copy(loading = true)
        viewModelScope.launch {
            when (val result = call(request.id)) {
                is ApiResult.Success -> {
                    _state.value = _state.value.copy(loading = false, request = result.data)
                    _messages.send(EventMessage.Res(done))
                }
                is ApiResult.Failure -> {
                    _state.value = _state.value.copy(loading = false)
                    _messages.send(EventMessage.Text(result.message))
                }
            }
        }
    }
}
