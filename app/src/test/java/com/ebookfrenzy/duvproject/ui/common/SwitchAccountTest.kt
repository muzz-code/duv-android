package com.ebookfrenzy.duvproject.ui.common

import com.ebookfrenzy.duvproject.MainDispatcherRule
import com.ebookfrenzy.duvproject.data.remote.ApiResult
import com.ebookfrenzy.duvproject.data.repository.AccountSwitchRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class SwitchAccountTest {

    @get:Rule val mainRule = MainDispatcherRule()

    private class FakeSwitch(
        override var hasEntertainerRole: Boolean,
        val result: ApiResult<Unit> = ApiResult.Success(Unit),
    ) : AccountSwitchRepository {
        var side: String? = null
        var becameEntertainer = false
        override fun switchToUser() { side = "USER" }
        override suspend fun switchToEntertainer(): ApiResult<Unit> {
            if (result is ApiResult.Failure) return result
            if (!hasEntertainerRole) { becameEntertainer = true; hasEntertainerRole = true }
            side = "ENTERTAINER"
            return result
        }
    }

    @Test
    fun `a user switching for the first time is asked, then becomes an entertainer`() = runTest {
        val repo = FakeSwitch(hasEntertainerRole = false)
        val vm = SwitchAccountViewModel(repo)
        assertTrue("the screen asks first", vm.needsEntertainerRole)

        vm.switchToEntertainer()

        assertTrue(repo.becameEntertainer)
        assertEquals("ENTERTAINER", repo.side)
        assertTrue(vm.switched.first())
        assertFalse("next time it just switches", vm.needsEntertainerRole)
        assertFalse(vm.switching.value)
    }

    @Test
    fun `entertainers switch back and forth without asking`() = runTest {
        val repo = FakeSwitch(hasEntertainerRole = true)
        val vm = SwitchAccountViewModel(repo)
        assertFalse(vm.needsEntertainerRole)

        vm.switchToUser()
        assertEquals("USER", repo.side)
        assertFalse(vm.switched.first())

        vm.switchToEntertainer()
        assertEquals("ENTERTAINER", repo.side)
        assertTrue(vm.switched.first())
        assertFalse(repo.becameEntertainer)
    }

    @Test
    fun `a failed switch stays put and says why`() = runTest {
        val repo = FakeSwitch(hasEntertainerRole = false, result = ApiResult.Failure("No internet connection"))
        val vm = SwitchAccountViewModel(repo)

        vm.switchToEntertainer()

        assertEquals("No internet connection", vm.errors.first())
        assertEquals(null, repo.side)
        assertFalse(vm.switching.value)
    }
}
