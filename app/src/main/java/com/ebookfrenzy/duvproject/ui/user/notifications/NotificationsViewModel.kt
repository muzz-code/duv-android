package com.ebookfrenzy.duvproject.ui.user.notifications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ebookfrenzy.duvproject.data.remote.ApiResult
import com.ebookfrenzy.duvproject.data.remote.dto.NotificationDto
import com.ebookfrenzy.duvproject.data.repository.NotificationRepository
import com.ebookfrenzy.duvproject.ui.user.myevents.EventMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

/** Figma "Notification": the list, marking one or all as read. */
@HiltViewModel
class NotificationsViewModel @Inject constructor(private val repository: NotificationRepository) : ViewModel() {

    data class State(val loading: Boolean = false, val notifications: List<NotificationDto>? = null) {
        val hasUnread get() = notifications.orEmpty().any { !it.read }
    }

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    private val _messages = Channel<EventMessage>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    fun load() {
        if (_state.value.loading) return
        _state.value = _state.value.copy(loading = true)
        viewModelScope.launch {
            when (val result = repository.notifications()) {
                is ApiResult.Success -> _state.value = State(notifications = result.data)
                is ApiResult.Failure -> {
                    _state.value = _state.value.copy(loading = false, notifications = _state.value.notifications ?: emptyList())
                    _messages.send(EventMessage.Text(result.message))
                }
            }
        }
    }

    /** Shows it as read straight away; the server is told in the background. */
    fun open(notification: NotificationDto) {
        if (notification.read) return
        markLocally { it.id == notification.id }
        viewModelScope.launch { repository.markRead(notification.id) }
    }

    fun markAllRead() {
        markLocally { true }
        viewModelScope.launch {
            (repository.markAllRead() as? ApiResult.Failure)?.let { _messages.send(EventMessage.Text(it.message)) }
        }
    }

    private fun markLocally(which: (NotificationDto) -> Boolean) {
        val list = _state.value.notifications ?: return
        _state.value = _state.value.copy(notifications = list.map { if (which(it)) it.copy(read = true) else it })
    }
}

/** Unread count for the app bar bell. */
@HiltViewModel
class UnreadCountViewModel @Inject constructor(private val repository: NotificationRepository) : ViewModel() {

    private val _unread = MutableStateFlow(0L)
    val unread: StateFlow<Long> = _unread.asStateFlow()

    fun refresh() {
        viewModelScope.launch { (repository.unreadCount() as? ApiResult.Success)?.let { _unread.value = it.data } }
    }
}
