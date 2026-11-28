package com.ebookfrenzy.duvproject.ui.user.myevents

import com.ebookfrenzy.duvproject.MainDispatcherRule
import com.ebookfrenzy.duvproject.R
import com.ebookfrenzy.duvproject.data.remote.ApiResult
import com.ebookfrenzy.duvproject.data.remote.dto.EventDto
import com.ebookfrenzy.duvproject.data.remote.dto.EventRequest
import com.ebookfrenzy.duvproject.data.remote.dto.HireRequestDto
import com.ebookfrenzy.duvproject.data.repository.EventRepository
import com.ebookfrenzy.duvproject.ui.entertainer.setup.SetupOptions
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.TimeZone
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class EventsTest {

    @get:Rule val mainRule = MainDispatcherRule()

    private val lagos = TimeZone.getTimeZone("Africa/Lagos")
    private lateinit var savedZone: TimeZone

    @Before fun useLagosTime() { savedZone = TimeZone.getDefault(); TimeZone.setDefault(lagos) }
    @After fun restoreTime() { TimeZone.setDefault(savedZone) }

    private fun event(start: String, end: String, type: String = "ANNIVERSARY") = EventDto(
        id = 1, title = "Anniversary", eventType = type, startsAt = start, endsAt = end, venue = null,
        state = "Abia", cityLga = "Aba North", description = null, isPublic = false, status = "ACTIVE",
        streetAddress = "12 Ikwene Street", city = "Ikwene", landmark = null, addressNotes = null,
    )

    private val partOfDay: (Int) -> String = { id ->
        when (id) {
            R.string.events_morning -> "Morning"
            R.string.events_afternoon -> "Afternoon"
            R.string.events_evening -> "Evening"
            else -> "Night"
        }
    }

    // ---- Figma text formats ----

    @Test
    fun `card and detail text match the Figma formats`() {
        // 7 PM in Lagos (UTC+1) on Thursday 28 October 2021.
        val e = event("2021-10-28T18:00:00Z", "2021-10-28T20:00:00Z")
        assertEquals("OCT. 28(THU)\n7.00PM(Night)", EventFormat.cardWhen(e, partOfDay))
        assertEquals("Aba North,\nAbia State", EventFormat.cardWhere(e))
        assertEquals("Thu, OCT 28,\n2021", EventFormat.detailDate(e))
        assertEquals("Ikwene,\nAba North", EventFormat.detailPlace(e))
        assertEquals("7:00PM (Night)", EventFormat.startLabel(LocalTime.of(19, 0), partOfDay))
        assertEquals(2, EventFormat.hours(e))
        assertEquals("Anniversary", EventFormat.typeLabel(e))
    }

    @Test
    fun `an event is upcoming until it ends`() {
        val e = event("2030-01-01T10:00:00Z", "2030-01-01T12:00:00Z")
        assertEquals(true, EventFormat.isUpcoming(e, Instant.parse("2030-01-01T11:00:00Z")))
        assertEquals(false, EventFormat.isUpcoming(e, Instant.parse("2030-01-01T12:00:00Z")))
    }

    // ---- Add Event ----

    private class FakeRepo : EventRepository {
        var saved: Pair<Long?, EventRequest>? = null
        override suspend fun myEvents() = ApiResult.Success(emptyList<EventDto>())
        override suspend fun event(id: Long): ApiResult<EventDto> = ApiResult.Failure("not used")
        override suspend fun save(id: Long?, request: EventRequest): ApiResult<EventDto> {
            saved = id to request
            return ApiResult.Success(
                EventDto(9, request.title, request.eventType ?: "OTHER", request.startsAt, request.endsAt, null, request.state,
                    request.cityLga, request.description, false, "ACTIVE", request.streetAddress, request.city,
                    request.landmark, request.addressNotes),
            )
        }
        override suspend fun cancel(id: Long): ApiResult<EventDto> = ApiResult.Failure("not used")
        override suspend fun requestsFor(eventId: Long) = ApiResult.Success(emptyList<HireRequestDto>())
    }

    private fun form(date: LocalDate, time: LocalTime = LocalTime.of(19, 0)) = EventForm(
        type = "Anniversary", date = date.format(SetupOptions.uiDate), startTime = time, durationHours = 2,
        moreInfo = " ", street = " 12 Ikwene Street ", state = "Abia", lga = "Aba North", city = "Aba",
        landmark = "", addressNotes = "Second gate",
    )

    @Test
    fun `the form is sent as the backend expects`() = runTest {
        val repo = FakeRepo()
        val vm = AddEventViewModel(repo)
        val date = LocalDate.now(ZoneId.of("Africa/Lagos")).plusDays(10)

        vm.save(form(date))

        val (id, sent) = repo.saved!!
        assertNull(id)
        assertEquals("ANNIVERSARY", sent.eventType)
        assertEquals("Anniversary", sent.title)
        assertEquals(date.atTime(19, 0).atZone(ZoneId.of("Africa/Lagos")).toInstant().toString(), sent.startsAt)
        assertEquals(date.atTime(21, 0).atZone(ZoneId.of("Africa/Lagos")).toInstant().toString(), sent.endsAt)
        assertEquals("12 Ikwene Street", sent.streetAddress)
        assertNull("blank optional fields are sent as null", sent.description)
        assertNull(sent.landmark)
        assertEquals("Second gate", sent.addressNotes)
        assertEquals(EventMessage.Res(R.string.events_saved), vm.messages.first())
    }

    @Test
    fun `a start time that has passed is refused`() = runTest {
        val repo = FakeRepo()
        val vm = AddEventViewModel(repo)
        val today = LocalDate.now(ZoneId.of("Africa/Lagos"))

        vm.save(form(today, LocalTime.of(6, 0)), now = today.atTime(9, 0).atZone(ZoneId.of("Africa/Lagos")).toInstant())

        assertNull(repo.saved)
        assertEquals(EventMessage.Res(R.string.events_error_start_passed), vm.messages.first())
    }
}
