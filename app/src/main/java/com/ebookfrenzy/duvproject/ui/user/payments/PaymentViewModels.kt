package com.ebookfrenzy.duvproject.ui.user.payments

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ebookfrenzy.duvproject.R
import com.ebookfrenzy.duvproject.data.remote.ApiResult
import com.ebookfrenzy.duvproject.data.remote.dto.CheckoutDto
import com.ebookfrenzy.duvproject.data.remote.dto.PaymentDto
import com.ebookfrenzy.duvproject.data.repository.PaymentRepository
import com.ebookfrenzy.duvproject.ui.user.myevents.EventMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

/** Pay Now: start a Paystack checkout, then confirm it with the backend when the page returns. */
@HiltViewModel
class CheckoutViewModel @Inject constructor(private val repository: PaymentRepository) : ViewModel() {

    private val _checkout = MutableStateFlow<CheckoutDto?>(null)
    val checkout: StateFlow<CheckoutDto?> = _checkout.asStateFlow()

    private val _verifying = MutableStateFlow(false)
    val verifying: StateFlow<Boolean> = _verifying.asStateFlow()

    /** The paid payment, so the screen can show its receipt. */
    private val _paid = Channel<PaymentDto>(Channel.BUFFERED)
    val paid = _paid.receiveAsFlow()

    /** Something went wrong; the screen shows it and closes. */
    private val _failed = Channel<EventMessage>(Channel.BUFFERED)
    val failed = _failed.receiveAsFlow()

    fun start(hireRequestId: Long) {
        if (_checkout.value != null) return
        viewModelScope.launch {
            when (val result = repository.checkout(hireRequestId)) {
                is ApiResult.Success -> _checkout.value = result.data
                is ApiResult.Failure -> _failed.send(EventMessage.Text(result.message))
            }
        }
    }

    /** Called when the checkout page reaches the callback URL (or the user leaves it). */
    fun verify() {
        val checkout = _checkout.value ?: return
        if (_verifying.value) return
        _verifying.value = true
        viewModelScope.launch {
            when (val result = repository.verify(checkout.paymentId)) {
                is ApiResult.Success -> _paid.send(result.data)
                is ApiResult.Failure -> _failed.send(
                    if (result.isNetworkError) EventMessage.Text(result.message) else EventMessage.Res(R.string.payments_not_finished),
                )
            }
            _verifying.value = false
        }
    }
}

/** Figma "Payment History" and the receipt (which reads from the same list). */
@HiltViewModel
class PaymentHistoryViewModel @Inject constructor(private val repository: PaymentRepository) : ViewModel() {

    data class State(val loading: Boolean = false, val payments: List<PaymentDto>? = null)

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    private val _messages = Channel<EventMessage>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    /** [side]: [PaymentRepository.CLIENT] for Payment History, [PaymentRepository.ENTERTAINER] for Earnings. */
    fun load(side: String = PaymentRepository.CLIENT) {
        if (_state.value.loading) return
        _state.value = _state.value.copy(loading = true)
        viewModelScope.launch {
            when (val result = repository.payments(side)) {
                is ApiResult.Success -> _state.value = State(payments = result.data)
                is ApiResult.Failure -> {
                    _state.value = _state.value.copy(loading = false, payments = _state.value.payments ?: emptyList())
                    _messages.send(EventMessage.Text(result.message))
                }
            }
        }
    }
}
