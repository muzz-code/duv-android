package com.ebookfrenzy.duvproject.ui.user.notifications

import com.ebookfrenzy.duvproject.MainDispatcherRule
import com.ebookfrenzy.duvproject.data.remote.ApiResult
import com.ebookfrenzy.duvproject.data.remote.dto.NotificationDto
import com.ebookfrenzy.duvproject.data.repository.NotificationRepository
import java.util.TimeZone
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class NotificationsTest {

    @get:Rule val mainRule = MainDispatcherRule()
    private lateinit var savedZone: TimeZone
    @Before fun lagos() { savedZone = TimeZone.getDefault(); TimeZone.setDefault(TimeZone.getTimeZone("Africa/Lagos")) }
    @After fun restore() { TimeZone.setDefault(savedZone) }

    private fun n(id: Long, read: Boolean) =
        NotificationDto(id, "HIRE_REQUEST_ACCEPTED", "Request accepted", "dax accepted", "HIRE_REQUEST", 3, read, "2021-07-28T23:30:00Z")

    private class FakeRepo(val items: List<NotificationDto>) : NotificationRepository {
        val markedRead = mutableListOf<Long>()
        var allRead = false
        override suspend fun notifications() = ApiResult.Success(items)
        override suspend fun unreadCount() = ApiResult.Success(items.count { !it.read }.toLong())
        override suspend fun markRead(id: Long) = ApiResult.Success(Unit).also { markedRead += id }
        override suspend fun markAllRead() = ApiResult.Success(Unit).also { allRead = true }
    }

    @Test
    fun `opening an unread notification marks it read here and on the server`() = runTest {
        val repo = FakeRepo(listOf(n(1, false), n(2, false)))
        val vm = NotificationsViewModel(repo)
        vm.load()

        vm.open(vm.state.value.notifications!![0])

        assertEquals(listOf(1L), repo.markedRead)
        assertTrue(vm.state.value.notifications!![0].read)
        assertTrue("the other is still unread", vm.state.value.hasUnread)
    }

    @Test
    fun `mark all read clears every dot`() = runTest {
        val repo = FakeRepo(listOf(n(1, false), n(2, true)))
        val vm = NotificationsViewModel(repo)
        vm.load()

        vm.markAllRead()

        assertTrue(repo.allRead)
        assertFalse(vm.state.value.hasUnread)
    }

    @Test
    fun `dates read like Figma in Lagos time`() {
        // 23:30 UTC on the 28th is the 29th in Lagos.
        assertEquals("29-07-21", NotificationsFragment.date("2021-07-28T23:30:00Z"))
    }
}
