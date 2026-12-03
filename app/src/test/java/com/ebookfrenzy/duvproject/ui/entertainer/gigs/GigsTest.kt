package com.ebookfrenzy.duvproject.ui.entertainer.gigs

import com.ebookfrenzy.duvproject.MainDispatcherRule
import com.ebookfrenzy.duvproject.R
import com.ebookfrenzy.duvproject.data.remote.ApiResult
import com.ebookfrenzy.duvproject.data.remote.dto.HireRequestDto
import com.ebookfrenzy.duvproject.data.repository.GigRepository
import com.ebookfrenzy.duvproject.ui.user.myevents.EventMessage
import java.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class GigsTest {

    @get:Rule val mainRule = MainDispatcherRule()

    private val now = Instant.parse("2026-12-01T10:00:00Z")

    private fun request(id: Long, status: String, start: String, created: String = "2026-11-20T10:00:00Z") = HireRequestDto(
        id = id, status = status,
        event = HireRequestDto.HireEventSummary(id, "Event $id", start, "2099-12-31T00:00:00Z", null, "Lagos", "Ikeja"),
        entertainer = HireRequestDto.HireEntertainerSummary(1, "dax", "DJ"),
        offeredPrice = 150_000.0, createdAt = created,
        client = HireRequestDto.HireClientSummary(9, "Kemi Ade"),
    )

    @Test
    fun `answer pending ones, cancel accepted ones, only before the event`() {
        assertTrue(GigRules.canAnswer(request(1, "PENDING", "2026-12-15T17:00:00Z"), now))
        assertFalse("too late", GigRules.canAnswer(request(1, "PENDING", "2026-11-30T17:00:00Z"), now))
        assertFalse(GigRules.canAnswer(request(1, "ACCEPTED", "2026-12-15T17:00:00Z"), now))
        assertTrue(GigRules.canCancel(request(1, "ACCEPTED", "2026-12-15T17:00:00Z"), now))
        assertFalse(GigRules.canCancel(request(1, "COMPLETED", "2026-12-15T17:00:00Z"), now))
    }

    @Test
    fun `list shows requests to answer first, then bookings, then the rest newest first`() {
        val list = listOf(
            request(1, "DECLINED", "2026-12-20T17:00:00Z", created = "2026-11-10T10:00:00Z"),
            request(2, "ACCEPTED", "2026-12-18T17:00:00Z"),
            request(3, "PENDING", "2026-12-25T17:00:00Z"),
            request(4, "PENDING", "2026-12-05T17:00:00Z"),
            request(5, "CANCELLED", "2026-12-22T17:00:00Z", created = "2026-11-25T10:00:00Z"),
        )
        assertEquals(listOf(4L, 3L, 2L, 5L, 1L), GigRules.sorted(list, now).map { it.id })
    }

    private class FakeGigs(val acceptResult: ApiResult<HireRequestDto>? = null) : GigRepository {
        var current = HireRequestDto(
            7, "PENDING", HireRequestDto.HireEventSummary(7, "Wedding", "2099-12-15T17:00:00Z"),
            HireRequestDto.HireEntertainerSummary(1, "dax", "DJ"),
        )
        var declinedWith: String? = "unset"
        override suspend fun received() = ApiResult.Success(listOf(current))
        override suspend fun request(id: Long) = ApiResult.Success(current)
        override suspend fun accept(id: Long) = acceptResult ?: ApiResult.Success(current.copy(status = "ACCEPTED").also { current = it })
        override suspend fun decline(id: Long, reason: String?) =
            ApiResult.Success(current.copy(status = "DECLINED", statusReason = reason).also { current = it; declinedWith = reason })
        override suspend fun cancel(id: Long, reason: String?) = ApiResult.Success(current.copy(status = "CANCELLED"))
    }

    @Test
    fun `accepting updates the request and says so`() = runTest {
        val vm = GigDetailViewModel(FakeGigs())
        vm.load(7)

        vm.accept()

        assertEquals("ACCEPTED", vm.state.value.request!!.status)
        assertEquals(EventMessage.Res(R.string.gig_accepted), vm.messages.first())
    }

    @Test
    fun `a clash is explained and the request stays pending`() = runTest {
        val vm = GigDetailViewModel(FakeGigs(ApiResult.Failure("You're already booked at that time")))
        vm.load(7)

        vm.accept()

        assertEquals("PENDING", vm.state.value.request!!.status)
        assertEquals(EventMessage.Text("You're already booked at that time"), vm.messages.first())
        assertFalse(vm.state.value.loading)
    }

    @Test
    fun `a blank decline reason is sent as none`() = runTest {
        val repo = FakeGigs()
        val vm = GigDetailViewModel(repo)
        vm.load(7)

        vm.decline("   ")

        assertNull(repo.declinedWith)
        assertEquals("DECLINED", vm.state.value.request!!.status)
    }
}
