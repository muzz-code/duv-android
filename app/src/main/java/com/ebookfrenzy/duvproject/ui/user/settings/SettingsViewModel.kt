package com.ebookfrenzy.duvproject.ui.user.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ebookfrenzy.duvproject.R
import com.ebookfrenzy.duvproject.data.remote.ApiResult
import com.ebookfrenzy.duvproject.data.repository.AccountDeletionRepository
import com.ebookfrenzy.duvproject.ui.user.myevents.EventMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

/** Settings: help and legal links (static) and "Delete my account". */
@HiltViewModel
class SettingsViewModel @Inject constructor(private val repository: AccountDeletionRepository) : ViewModel() {

    private val _deleting = MutableStateFlow(false)
    val deleting: StateFlow<Boolean> = _deleting.asStateFlow()

    private val _messages = Channel<EventMessage>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    /** Fires once the account is gone and this device is signed out. */
    private val _deleted = Channel<Unit>(Channel.BUFFERED)
    val deleted = _deleted.receiveAsFlow()

    fun deleteAccount(password: String) {
        if (_deleting.value) return
        if (password.isEmpty()) {
            viewModelScope.launch { _messages.send(EventMessage.Res(R.string.settings_delete_password_needed)) }
            return
        }
        _deleting.value = true
        viewModelScope.launch {
            when (val result = repository.deleteAccount(password)) {
                is ApiResult.Success -> _deleted.send(Unit)
                // "Password is incorrect", or why a paid booking stops it.
                is ApiResult.Failure -> _messages.send(EventMessage.Text(result.message))
            }
            _deleting.value = false
        }
    }
}
