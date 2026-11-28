package com.ebookfrenzy.duvproject.ui.user.account

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ebookfrenzy.duvproject.R
import com.ebookfrenzy.duvproject.data.remote.ApiResult
import com.ebookfrenzy.duvproject.data.remote.dto.ReferralSummaryDto
import com.ebookfrenzy.duvproject.data.remote.dto.UpdateProfileBody
import com.ebookfrenzy.duvproject.data.remote.dto.UserDto
import com.ebookfrenzy.duvproject.data.repository.AccountRepository
import com.ebookfrenzy.duvproject.ui.entertainer.setup.decodePhoto
import com.ebookfrenzy.duvproject.ui.user.myevents.EventMessage
import com.ebookfrenzy.duvproject.util.Validator
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What the Edit Profile form holds. Password fields are all empty unless the user is changing it. */
data class ProfileForm(
    val firstName: String,
    val lastName: String,
    val phone: String,
    val alternatePhone: String,
    val oldPassword: String,
    val newPassword: String,
    val confirmPassword: String,
)

/** Figma "Edit Profile": name and phones, photo, and (optionally) a new password. */
@HiltViewModel
class EditProfileViewModel @Inject constructor(private val repository: AccountRepository) : ViewModel() {

    data class State(val loading: Boolean = false, val user: UserDto? = null, val photo: Bitmap? = null)

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    private val _messages = Channel<EventMessage>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    /** Set once the form has been filled, so rotating doesn't overwrite what the user typed. */
    var prefilled = false

    /** Fires after a successful save so the screen can clear the password fields. */
    private val _saved = Channel<Unit>(Channel.BUFFERED)
    val saved = _saved.receiveAsFlow()

    fun load(photoSizePx: Int) {
        if (_state.value.user != null) return
        _state.value = State(loading = true)
        viewModelScope.launch {
            when (val result = repository.me()) {
                is ApiResult.Success -> {
                    _state.value = State(user = result.data)
                    if (result.data.photoUrl != null) loadPhoto(photoSizePx)
                }
                is ApiResult.Failure -> {
                    _state.value = State()
                    _messages.send(EventMessage.Text(result.message))
                }
            }
        }
    }

    private suspend fun loadPhoto(sizePx: Int) {
        val bytes = (repository.photo() as? ApiResult.Success)?.data ?: return
        withContext(Dispatchers.Default) { decodePhoto(bytes, sizePx) }?.let { _state.value = _state.value.copy(photo = it) }
    }

    fun uploadPhoto(jpeg: ByteArray, sizePx: Int) {
        _state.value = _state.value.copy(loading = true)
        viewModelScope.launch {
            when (val result = repository.uploadPhoto(jpeg)) {
                is ApiResult.Success -> {
                    _state.value = _state.value.copy(user = result.data)
                    loadPhoto(sizePx)
                    _messages.send(EventMessage.Res(R.string.profile_photo_saved))
                }
                is ApiResult.Failure -> _messages.send(EventMessage.Text(result.message))
            }
            _state.value = _state.value.copy(loading = false)
        }
    }

    fun save(form: ProfileForm) {
        if (_state.value.loading) return
        val phone = form.phone.filterNot { it.isWhitespace() || it == '-' }
        val alternate = form.alternatePhone.filterNot { it.isWhitespace() || it == '-' }
        if (!Validator.mobileValidate(phone)) return reject(R.string.invalid_phone_number)
        if (alternate.isNotEmpty() && !Validator.mobileValidate(alternate)) return reject(R.string.invalid_phone_number)
        val changingPassword = listOf(form.oldPassword, form.newPassword, form.confirmPassword).any { it.isNotEmpty() }
        if (changingPassword) {
            if (form.oldPassword.isEmpty()) return reject(R.string.profile_error_password_old)
            if (form.newPassword.length < MIN_PASSWORD) return reject(R.string.profile_error_password_short)
            if (form.newPassword != form.confirmPassword) return reject(R.string.profile_error_password_match)
        }
        _state.value = _state.value.copy(loading = true)
        viewModelScope.launch {
            val body = UpdateProfileBody(form.firstName.trim(), form.lastName.trim(), phone, alternate)
            when (val result = repository.update(body)) {
                is ApiResult.Success -> {
                    _state.value = _state.value.copy(user = result.data)
                    if (!changingPassword) {
                        _messages.send(EventMessage.Res(R.string.profile_saved))
                        _saved.send(Unit)
                    } else {
                        when (val password = repository.changePassword(form.oldPassword, form.newPassword)) {
                            is ApiResult.Success -> {
                                _messages.send(EventMessage.Res(R.string.profile_saved_with_password))
                                _saved.send(Unit)
                            }
                            // The profile is saved; the password message says what went wrong (e.g. wrong old password).
                            is ApiResult.Failure -> _messages.send(EventMessage.Text(password.message))
                        }
                    }
                }
                is ApiResult.Failure -> _messages.send(EventMessage.Text(result.message))
            }
            _state.value = _state.value.copy(loading = false)
        }
    }

    private fun reject(message: Int) {
        viewModelScope.launch { _messages.send(EventMessage.Res(message)) }
    }

    private companion object {
        const val MIN_PASSWORD = 6
    }
}

/** Figma "Invite Friends" and Home's "Recommend a Friend": referral code and email invites. */
@HiltViewModel
class InviteViewModel @Inject constructor(private val repository: AccountRepository) : ViewModel() {

    private val _summary = MutableStateFlow<ReferralSummaryDto?>(null)
    val summary: StateFlow<ReferralSummaryDto?> = _summary.asStateFlow()

    private val _sending = MutableStateFlow(false)
    val sending: StateFlow<Boolean> = _sending.asStateFlow()

    private val _messages = Channel<EventMessage>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    /** The invited email, once sent, so the form can clear. */
    private val _sent = Channel<String>(Channel.BUFFERED)
    val sent = _sent.receiveAsFlow()

    fun load() {
        viewModelScope.launch { (repository.referrals() as? ApiResult.Success)?.let { _summary.value = it.data } }
    }

    /** [recommendAs] is "USER" or "ENTERTAINER", or null when not chosen. */
    fun invite(email: String, recommendAs: String?) {
        if (_sending.value) return
        val address = email.trim()
        if (!Validator.emailValidate(address)) return reject(R.string.invalid_email)
        if (recommendAs == null) return reject(R.string.invite_error_as)
        _sending.value = true
        viewModelScope.launch {
            when (val result = repository.invite(address, recommendAs)) {
                is ApiResult.Success -> {
                    _summary.value = result.data
                    _sent.send(address)
                }
                is ApiResult.Failure -> _messages.send(EventMessage.Text(result.message))
            }
            _sending.value = false
        }
    }

    private fun reject(message: Int) {
        viewModelScope.launch { _messages.send(EventMessage.Res(message)) }
    }
}
