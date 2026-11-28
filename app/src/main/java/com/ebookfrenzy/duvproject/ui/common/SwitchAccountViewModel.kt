package com.ebookfrenzy.duvproject.ui.common

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ebookfrenzy.duvproject.data.remote.ApiResult
import com.ebookfrenzy.duvproject.data.repository.AccountSwitchRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

/** The drawer's "Switch to …" item on both sides of the app. */
@HiltViewModel
class SwitchAccountViewModel @Inject constructor(private val repository: AccountSwitchRepository) : ViewModel() {

    /** A user switching for the first time becomes an entertainer, so the screen asks before doing it. */
    val needsEntertainerRole: Boolean get() = !repository.hasEntertainerRole

    private val _switching = MutableStateFlow(false)
    val switching: StateFlow<Boolean> = _switching.asStateFlow()

    /** Fires with the side to open: true for the entertainer screens. */
    private val _switched = Channel<Boolean>(Channel.BUFFERED)
    val switched = _switched.receiveAsFlow()

    private val _errors = Channel<String>(Channel.BUFFERED)
    val errors = _errors.receiveAsFlow()

    fun switchToUser() {
        repository.switchToUser()
        viewModelScope.launch { _switched.send(false) }
    }

    fun switchToEntertainer() {
        if (_switching.value) return
        _switching.value = true
        viewModelScope.launch {
            when (val result = repository.switchToEntertainer()) {
                is ApiResult.Success -> _switched.send(true)
                is ApiResult.Failure -> _errors.send(result.message)
            }
            _switching.value = false
        }
    }
}
