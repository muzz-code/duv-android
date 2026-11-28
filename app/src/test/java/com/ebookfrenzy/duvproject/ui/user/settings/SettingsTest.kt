package com.ebookfrenzy.duvproject.ui.user.settings

import com.ebookfrenzy.duvproject.MainDispatcherRule
import com.ebookfrenzy.duvproject.R
import com.ebookfrenzy.duvproject.data.remote.ApiResult
import com.ebookfrenzy.duvproject.data.repository.AccountDeletionRepository
import com.ebookfrenzy.duvproject.ui.user.myevents.EventMessage
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

class SettingsTest {

    @get:Rule val mainRule = MainDispatcherRule()

    private class FakeDeletion(val result: ApiResult<Unit> = ApiResult.Success(Unit)) : AccountDeletionRepository {
        var sentPassword: String? = null
        override suspend fun deleteAccount(password: String) = result.also { sentPassword = password }
    }

    @Test
    fun `deleting with the password signs out`() = runTest {
        val repo = FakeDeletion()
        val vm = SettingsViewModel(repo)

        vm.deleteAccount("secret12")

        assertEquals("secret12", repo.sentPassword)
        assertEquals(Unit, vm.deleted.first())
        assertFalse(vm.deleting.value)
    }

    @Test
    fun `no password, no call`() = runTest {
        val repo = FakeDeletion()
        val vm = SettingsViewModel(repo)

        vm.deleteAccount("")

        assertNull(repo.sentPassword)
        assertEquals(EventMessage.Res(R.string.settings_delete_password_needed), vm.messages.first())
    }

    @Test
    fun `the server's reason is shown, and nothing is deleted`() = runTest {
        val vm = SettingsViewModel(FakeDeletion(ApiResult.Failure("You have an upcoming booking that's already paid.")))

        vm.deleteAccount("secret12")

        assertEquals(EventMessage.Text("You have an upcoming booking that's already paid."), vm.messages.first())
        assertFalse(vm.deleting.value)
    }
}
