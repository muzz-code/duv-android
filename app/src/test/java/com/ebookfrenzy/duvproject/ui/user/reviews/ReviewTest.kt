package com.ebookfrenzy.duvproject.ui.user.reviews

import com.ebookfrenzy.duvproject.MainDispatcherRule
import com.ebookfrenzy.duvproject.R
import com.ebookfrenzy.duvproject.data.remote.ApiResult
import com.ebookfrenzy.duvproject.data.remote.dto.EntertainerDto
import com.ebookfrenzy.duvproject.data.remote.dto.HireRequestDto
import com.ebookfrenzy.duvproject.data.remote.dto.ReviewBody
import com.ebookfrenzy.duvproject.data.remote.dto.ReviewDto
import com.ebookfrenzy.duvproject.data.repository.EntertainerFilters
import com.ebookfrenzy.duvproject.data.repository.HireRepository
import com.ebookfrenzy.duvproject.data.repository.ReviewRepository
import com.ebookfrenzy.duvproject.ui.user.myevents.EventMessage
import java.util.TimeZone
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class ReviewTest {

    @get:Rule val mainRule = MainDispatcherRule()
    private lateinit var savedZone: TimeZone
    @Before fun lagos() { savedZone = TimeZone.getDefault(); TimeZone.setDefault(TimeZone.getTimeZone("Africa/Lagos")) }
    @After fun restore() { TimeZone.setDefault(savedZone) }

    private val request = HireRequestDto(
        id = 9, status = "COMPLETED",
        event = HireRequestDto.HireEventSummary(3, "Wedding", "2026-11-30T06:00:00Z", "2026-11-30T12:00:00Z", null, "Anambra", "Awka-South"),
        entertainer = HireRequestDto.HireEntertainerSummary(7, "dax", "DJ"),
    )

    private class FakeReviews : ReviewRepository {
        var sent: Pair<Long, ReviewBody>? = null
        override suspend fun pending() = ApiResult.Success(emptyList<HireRequestDto>())
        override suspend fun review(hireRequestId: Long, body: ReviewBody): ApiResult<ReviewDto> {
            sent = hireRequestId to body
            return ApiResult.Success(ReviewDto(1, 5, body.comment, "Kemi A.", null))
        }
    }

    private inner class FakeHire : HireRepository {
        override suspend fun search(filters: EntertainerFilters) = ApiResult.Success(emptyList<EntertainerDto>())
        override suspend fun entertainer(id: Long): ApiResult<EntertainerDto> = ApiResult.Failure("not used")
        override suspend fun photo(path: String): ApiResult<ByteArray> = ApiResult.Failure("no photo")
        override suspend fun request(eventId: Long, entertainerId: Long, offeredPrice: Long, note: String?):
            ApiResult<HireRequestDto> = ApiResult.Failure("not used")
        override suspend fun myRequests() = ApiResult.Success(emptyList<HireRequestDto>())
        override suspend fun hireRequest(id: Long) = ApiResult.Success(request)
        override suspend fun cancel(id: Long): ApiResult<HireRequestDto> = ApiResult.Failure("not used")
        override suspend fun complete(id: Long): ApiResult<HireRequestDto> = ApiResult.Failure("not used")
    }

    @Test
    fun `line reads like Figma`() {
        assertEquals("DJ at Wedding on Mon, Nov 30, 2026", reviewLine(request) { t, e, d -> "$t at $e on $d" })
    }

    @Test
    fun `all four ratings are needed`() = runTest {
        val reviews = FakeReviews()
        val vm = ReviewEntertainerViewModel(reviews, FakeHire())
        vm.load(9, 100)

        vm.submit(5, 4, 0, 5, "")

        assertNull(reviews.sent)
        assertEquals(EventMessage.Res(R.string.review_rate_all), vm.messages.first())
    }

    @Test
    fun `a full review is sent with the comment trimmed`() = runTest {
        val reviews = FakeReviews()
        val vm = ReviewEntertainerViewModel(reviews, FakeHire())
        vm.load(9, 100)

        vm.submit(5, 4, 5, 3, "  Kept the floor full  ")

        assertEquals(9L to ReviewBody(5, 4, 5, 3, "Kept the floor full"), reviews.sent)
        assertEquals("dax", vm.done.first())
    }
}
