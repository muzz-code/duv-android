package com.ebookfrenzy.duvproject.ui.user.account

import com.ebookfrenzy.duvproject.MainDispatcherRule
import com.ebookfrenzy.duvproject.R
import com.ebookfrenzy.duvproject.data.remote.ApiResult
import com.ebookfrenzy.duvproject.data.remote.dto.ReferralSummaryDto
import com.ebookfrenzy.duvproject.data.remote.dto.UpdateProfileBody
import com.ebookfrenzy.duvproject.data.remote.dto.UserDto
import com.ebookfrenzy.duvproject.data.repository.AccountRepository
import com.ebookfrenzy.duvproject.ui.user.myevents.EventMessage
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

class AccountTest {

    @get:Rule val mainRule = MainDispatcherRule()

    private val kemi = UserDto(1, "Kemi", "Ade", "kemi@example.com", "08031234567", "USER", listOf("USER"), true)

    private class FakeRepo(var user: UserDto, val passwordResult: ApiResult<Unit> = ApiResult.Success(Unit)) : AccountRepository {
        var updated: UpdateProfileBody? = null
        var passwordChange: Pair<String, String>? = null
        var invited: Pair<String, String>? = null
        override suspend fun me() = ApiResult.Success(user)
        override suspend fun update(body: UpdateProfileBody) = ApiResult.Success(
            user.copy(firstName = body.firstName!!, phone = body.phone, alternatePhone = body.alternatePhone?.ifEmpty { null }),
        ).also { updated = body; user = it.data }
        override suspend fun uploadPhoto(jpeg: ByteArray) = ApiResult.Success(user)
        override suspend fun photo() = ApiResult.Success(ByteArray(0))
        override suspend fun changePassword(oldPassword: String, newPassword: String) =
            passwordResult.also { passwordChange = oldPassword to newPassword }
        override suspend fun referrals() = ApiResult.Success(ReferralSummaryDto("KEMI42", 0, 0))
        override suspend fun invite(email: String, recommendAs: String) =
            ApiResult.Success(ReferralSummaryDto("KEMI42", 1, 0)).also { invited = email to recommendAs }
    }

    private fun form(phone: String = "0803 123 4567", alt: String = "", old: String = "", new: String = "", confirm: String = "") =
        ProfileForm(" Kemi ", "Ade", phone, alt, old, new, confirm)

    @Test
    fun `saving trims names, strips phone spaces and skips the password when it is blank`() = runTest {
        val repo = FakeRepo(kemi)
        val vm = EditProfileViewModel(repo)
        vm.load(100)

        vm.save(form(alt = "0905-555-1234"))

        assertEquals(UpdateProfileBody("Kemi", "Ade", "08031234567", "09055551234"), repo.updated)
        assertNull(repo.passwordChange)
        assertEquals(EventMessage.Res(R.string.profile_saved), vm.messages.first())
        assertEquals("09055551234", vm.state.value.user!!.alternatePhone)
    }

    @Test
    fun `password change needs the old password, six characters and a match`() = runTest {
        val repo = FakeRepo(kemi)
        val vm = EditProfileViewModel(repo)

        vm.save(form(new = "secret1", confirm = "secret1"))
        assertEquals(EventMessage.Res(R.string.profile_error_password_old), vm.messages.first())
        vm.save(form(old = "old", new = "abc", confirm = "abc"))
        assertEquals(EventMessage.Res(R.string.profile_error_password_short), vm.messages.first())
        vm.save(form(old = "old", new = "secret1", confirm = "secret2"))
        assertEquals(EventMessage.Res(R.string.profile_error_password_match), vm.messages.first())
        assertNull("nothing is sent while the form is wrong", repo.updated)

        vm.save(form(old = "old", new = "secret1", confirm = "secret1"))
        assertEquals("old" to "secret1", repo.passwordChange)
        assertEquals(EventMessage.Res(R.string.profile_saved_with_password), vm.messages.first())
    }

    @Test
    fun `a wrong old password still saves the profile and shows the server's reason`() = runTest {
        val repo = FakeRepo(kemi, ApiResult.Failure("Old password is incorrect"))
        val vm = EditProfileViewModel(repo)

        vm.save(form(old = "nope", new = "secret1", confirm = "secret1"))

        assertEquals("08031234567", repo.updated!!.phone)
        assertEquals(EventMessage.Text("Old password is incorrect"), vm.messages.first())
    }

    @Test
    fun `bad alternate phone is refused`() = runTest {
        val repo = FakeRepo(kemi)
        val vm = EditProfileViewModel(repo)

        vm.save(form(alt = "12345"))

        assertEquals(EventMessage.Res(R.string.invalid_phone_number), vm.messages.first())
        assertNull(repo.updated)
    }

    @Test
    fun `invites need an email and a relationship, then update the counts`() = runTest {
        val repo = FakeRepo(kemi)
        val vm = InviteViewModel(repo)
        vm.load()
        assertEquals("KEMI42", vm.summary.value!!.referralCode)

        vm.invite("not-an-email", "USER")
        assertEquals(EventMessage.Res(R.string.invalid_email), vm.messages.first())
        vm.invite("tunde@example.com", null)
        assertEquals(EventMessage.Res(R.string.invite_error_as), vm.messages.first())

        vm.invite(" tunde@example.com ", "ENTERTAINER")
        assertEquals("tunde@example.com" to "ENTERTAINER", repo.invited)
        assertEquals("tunde@example.com", vm.sent.first())
        assertEquals(1, vm.summary.value!!.invitesSent)
    }
}
