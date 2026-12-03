package com.ebookfrenzy.duvproject.ui.entertainer.work

import com.ebookfrenzy.duvproject.MainDispatcherRule
import com.ebookfrenzy.duvproject.data.remote.ApiResult
import com.ebookfrenzy.duvproject.data.remote.dto.CheckoutDto
import com.ebookfrenzy.duvproject.data.remote.dto.HireRequestDto
import com.ebookfrenzy.duvproject.data.remote.dto.PaymentDto
import com.ebookfrenzy.duvproject.data.remote.dto.ReviewDto
import com.ebookfrenzy.duvproject.data.repository.MyReviewsRepository
import com.ebookfrenzy.duvproject.data.repository.PaymentRepository
import com.ebookfrenzy.duvproject.ui.user.payments.PaymentHistoryViewModel
import java.time.Instant
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

class WorkTest {

    @get:Rule val mainRule = MainDispatcherRule()

    private val now = Instant.parse("2026-12-10T10:00:00Z")

    private fun request(id: Long, status: String, start: String, end: String) = HireRequestDto(
        id, status, HireRequestDto.HireEventSummary(id, "Event $id", start, end),
        HireRequestDto.HireEntertainerSummary(1, "dax", "DJ"),
    )

    @Test
    fun `bookings split into upcoming and past`() {
        val split = Bookings.split(listOf(
            request(1, "ACCEPTED", "2026-12-20T17:00:00Z", "2026-12-20T21:00:00Z"),
            request(2, "ACCEPTED", "2026-12-15T17:00:00Z", "2026-12-15T21:00:00Z"),
            request(3, "COMPLETED", "2026-11-25T17:00:00Z", "2026-11-25T21:00:00Z"),
            request(4, "ACCEPTED", "2026-11-30T17:00:00Z", "2026-11-30T21:00:00Z"), // over but not marked done
            request(5, "PENDING", "2026-12-22T17:00:00Z", "2026-12-22T21:00:00Z"),
            request(6, "DECLINED", "2026-12-23T17:00:00Z", "2026-12-23T21:00:00Z"),
        ), now)
        assertEquals(listOf(2L, 1L), split.upcoming.map { it.id })
        assertEquals(listOf(4L, 3L), split.past.map { it.id })
    }

    @Test
    fun `stars read like a rating`() {
        assertEquals("★★★★☆", MyReviewsFragment.stars(4))
        assertEquals("☆☆☆☆☆", MyReviewsFragment.stars(0))
    }

    @Test
    fun `average of my reviews`() = runTest {
        val vm = MyReviewsViewModel(object : MyReviewsRepository {
            override suspend fun reviews() = ApiResult.Success(listOf(
                ReviewDto(1, 5, "Great", "Kemi Ade", "2026-12-02T10:00:00Z"),
                ReviewDto(2, 4, null, "Sam", "2026-12-01T10:00:00Z"),
            ))
        })
        assertNull(vm.state.value.average)
        vm.load()
        assertEquals(4.5, vm.state.value.average!!, 0.001)
    }

    @Test
    fun `earnings load the entertainer's side`() = runTest {
        var asked: String? = null
        val vm = PaymentHistoryViewModel(object : PaymentRepository {
            override suspend fun payments(side: String) = ApiResult.Success(emptyList<PaymentDto>()).also { asked = side }
            override suspend fun checkout(hireRequestId: Long): ApiResult<CheckoutDto> = ApiResult.Failure("unused")
            override suspend fun verify(paymentId: Long): ApiResult<PaymentDto> = ApiResult.Failure("unused")
        })
        vm.load(PaymentRepository.ENTERTAINER)
        assertEquals("ENTERTAINER", asked)
    }
}
