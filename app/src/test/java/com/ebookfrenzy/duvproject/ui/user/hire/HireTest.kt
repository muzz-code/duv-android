package com.ebookfrenzy.duvproject.ui.user.hire

import com.ebookfrenzy.duvproject.MainDispatcherRule
import com.ebookfrenzy.duvproject.R
import com.ebookfrenzy.duvproject.data.remote.ApiResult
import com.ebookfrenzy.duvproject.data.remote.dto.EntertainerDto
import com.ebookfrenzy.duvproject.data.remote.dto.EventDto
import com.ebookfrenzy.duvproject.data.remote.dto.EventRequest
import com.ebookfrenzy.duvproject.data.remote.dto.HireRequestDto
import com.ebookfrenzy.duvproject.data.repository.EntertainerFilters
import com.ebookfrenzy.duvproject.data.repository.EventRepository
import com.ebookfrenzy.duvproject.data.repository.HireRepository
import com.ebookfrenzy.duvproject.ui.user.myevents.EventMessage
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class HireTest {

    @get:Rule val mainRule = MainDispatcherRule()

    private val dj = EntertainerDto(
        id = 7, stageName = "DJ Test", entertainerType = "DJ", yearStarted = 2018, baseCharge = 100_000.0,
        highestCharge = 500_000.0, state = "Lagos", cityLga = "Ikeja", travelsToOtherStates = true,
        availableFor = listOf("WEDDING", "ANNIVERSARY"), youtubeUrl = null, about = null, photoUrl = null,
        averageRating = null, reviewCount = 0,
    )

    private val event = EventDto(
        id = 3, title = "Anniversary", eventType = "ANNIVERSARY", startsAt = "2030-11-30T18:00:00Z",
        endsAt = "2030-11-30T20:00:00Z", venue = null, state = "Abia", cityLga = "Aba North", description = null,
        isPublic = false, status = "ACTIVE", streetAddress = null, city = null, landmark = null, addressNotes = null,
    )

    private class FakeHire(private val entertainer: EntertainerDto) : HireRepository {
        var sent: Triple<Long, Long, Long>? = null
        var note: String? = "unset"
        override suspend fun search(filters: EntertainerFilters) = ApiResult.Success(listOf(entertainer))
        override suspend fun entertainer(id: Long) = ApiResult.Success(entertainer)
        override suspend fun photo(path: String): ApiResult<ByteArray> = ApiResult.Failure("no photo")
        override suspend fun request(eventId: Long, entertainerId: Long, offeredPrice: Long, note: String?):
            ApiResult<HireRequestDto> {
            sent = Triple(eventId, entertainerId, offeredPrice)
            this.note = note
            return ApiResult.Success(
                HireRequestDto(1, "PENDING", HireRequestDto.HireEventSummary(eventId),
                    HireRequestDto.HireEntertainerSummary(entertainerId, entertainer.stageName, entertainer.entertainerType)),
            )
        }
        override suspend fun myRequests() = ApiResult.Success(emptyList<HireRequestDto>())
        override suspend fun hireRequest(id: Long): ApiResult<HireRequestDto> = ApiResult.Failure("not used")
        override suspend fun cancel(id: Long): ApiResult<HireRequestDto> = ApiResult.Failure("not used")
        override suspend fun complete(id: Long): ApiResult<HireRequestDto> = ApiResult.Failure("not used")
    }

    private class FakeEvents(private val event: EventDto) : EventRepository {
        override suspend fun myEvents() = ApiResult.Success(listOf(event))
        override suspend fun event(id: Long) = ApiResult.Success(event)
        override suspend fun save(id: Long?, request: EventRequest): ApiResult<EventDto> = ApiResult.Failure("not used")
        override suspend fun cancel(id: Long): ApiResult<EventDto> = ApiResult.Failure("not used")
        override suspend fun requestsFor(eventId: Long) = ApiResult.Success(emptyList<HireRequestDto>())
    }

    @Test
    fun `lowest budget above highest is refused`() {
        val vm = HireFormViewModel(FakeEvents(event))
        assertEquals(R.string.hire_error_budget, vm.validate(500_000, 100_000))
        assertNull(vm.validate(100_000, 500_000))
        assertNull("either can be left empty", vm.validate(null, 100_000))
    }

    @Test
    fun `a request sends the event, entertainer and offer`() = runTest {
        val hire = FakeHire(dj)
        val vm = HireProfileViewModel(hire, FakeEvents(event))
        vm.load(entertainerId = 7, eventId = 3, photoSizePx = 100)

        assertTrue(vm.request("₦150,000", "  Please play Afrobeats  "))

        assertEquals(Triple(3L, 7L, 150_000L), hire.sent)
        assertEquals("Please play Afrobeats", hire.note)
        assertEquals(3L, vm.sent.first())
    }

    @Test
    fun `an empty or zero offer is refused`() = runTest {
        val hire = FakeHire(dj)
        val vm = HireProfileViewModel(hire, FakeEvents(event))
        vm.load(entertainerId = 7, eventId = 3, photoSizePx = 100)

        assertFalse(vm.request("", ""))
        assertFalse(vm.request("0", ""))

        assertNull(hire.sent)
        assertEquals(EventMessage.Res(R.string.hire_error_offer), vm.messages.first())
    }
}
