package com.ebookfrenzy.duvproject.ui.user.publicevents

import com.ebookfrenzy.duvproject.MainDispatcherRule
import com.ebookfrenzy.duvproject.R
import com.ebookfrenzy.duvproject.data.remote.ApiResult
import com.ebookfrenzy.duvproject.data.remote.dto.EventDto
import com.ebookfrenzy.duvproject.data.remote.dto.EventRequest
import com.ebookfrenzy.duvproject.data.repository.PublicEventRepository
import com.ebookfrenzy.duvproject.ui.user.myevents.EventMessage
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.util.TimeZone
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class PublicEventsTest {

    @get:Rule val mainRule = MainDispatcherRule()
    private lateinit var savedZone: TimeZone
    @Before fun lagos() { savedZone = TimeZone.getDefault(); TimeZone.setDefault(TimeZone.getTimeZone("Africa/Lagos")) }
    @After fun restore() { TimeZone.setDefault(savedZone) }

    private val now = Instant.parse("2027-09-01T10:00:00Z")

    private fun event(
        id: Long, start: String, end: String, review: String? = "PENDING", status: String = "ACTIVE",
    ) = EventDto(
        id = id, title = "Food Fest $id", eventType = "OTHER", startsAt = start, endsAt = end, venue = "Sadju Hall",
        state = "FCT", cityLga = "Abuja Municipal", description = null, isPublic = true, status = status,
        streetAddress = null, city = null, landmark = null, addressNotes = null, publicReview = review,
    )

    private class FakeRepo(val mineList: List<EventDto> = emptyList()) : PublicEventRepository {
        var saved: EventRequest? = null
        var uploaded: Pair<Long, Int>? = null
        override suspend fun upcoming() = ApiResult.Success(emptyList<EventDto>())
        override suspend fun mine() = ApiResult.Success(mineList)
        override suspend fun event(id: Long) = ApiResult.Failure("not used")
        override suspend fun save(id: Long?, request: EventRequest) = ApiResult.Success(
            EventDto(7, request.title, "OTHER", request.startsAt, request.endsAt, request.venue, request.state,
                request.cityLga, request.description, true, "ACTIVE", request.streetAddress, null, null, null),
        ).also { saved = request }
        override suspend fun uploadPhoto(id: Long, jpeg: ByteArray) =
            ApiResult.Success(mineList.firstOrNull() ?: placeholder(id)).also { uploaded = id to jpeg.size }
        override suspend fun photo(id: Long) = ApiResult.Failure("no photo")
        override suspend fun cancel(id: Long) = ApiResult.Failure("not used")

        private fun placeholder(id: Long) = EventDto(id, "x", "OTHER", "2027-09-04T09:00:00Z", "2027-09-04T10:00:00Z", null,
            "FCT", "Abuja Municipal", null, true, "ACTIVE", null, null, null, null)
    }

    private fun form(
        startDate: LocalDate? = LocalDate.of(2027, 9, 4), startTime: LocalTime? = LocalTime.of(10, 0),
        endDate: LocalDate? = LocalDate.of(2027, 9, 13), endTime: LocalTime? = LocalTime.of(18, 0), link: String = "",
    ) = PublicEventForm(" Food Fest ", startDate, startTime, endDate, endTime, " John Doe ", "4th Street", "FCT",
        "Abuja Municipal", "Sadju Hall", link, "")

    @Test
    fun `saving sends a public event in Lagos time, then its photo`() = runTest {
        val repo = FakeRepo()
        val vm = AddPublicEventViewModel(repo)
        vm.photo = ByteArray(3)

        vm.save(form(link = "https://duvlive.com/e/1"), now)

        val sent = repo.saved!!
        assertEquals("Food Fest", sent.title)
        assertNull("public events have no type on the form", sent.eventType)
        assertEquals(true, sent.isPublic)
        assertEquals("2027-09-04T09:00:00Z", sent.startsAt)
        assertEquals("2027-09-13T17:00:00Z", sent.endsAt)
        assertEquals("John Doe", sent.organizer)
        assertEquals("https://duvlive.com/e/1", sent.eventLink)
        assertEquals(7L to 3, repo.uploaded)
        assertEquals(7L, vm.saved.first())
    }

    @Test
    fun `form needs both times, an end after the start and a web link`() = runTest {
        val repo = FakeRepo()
        val vm = AddPublicEventViewModel(repo)

        vm.save(form(endTime = null), now)
        assertEquals(EventMessage.Res(R.string.public_error_dates), vm.messages.first())
        vm.save(form(endDate = LocalDate.of(2027, 9, 4), endTime = LocalTime.of(9, 0)), now)
        assertEquals(EventMessage.Res(R.string.public_error_end_before_start), vm.messages.first())
        vm.save(form(startDate = LocalDate.of(2027, 8, 30)), now)
        assertEquals(EventMessage.Res(R.string.events_error_start_passed), vm.messages.first())
        vm.save(form(link = "duvlive.com"), now)
        assertEquals(EventMessage.Res(R.string.public_error_link), vm.messages.first())
        assertNull(repo.saved)
    }

    @Test
    fun `status chip follows DUV's review until the event is cancelled or over`() {
        val upcoming = "2027-09-04T09:00:00Z" to "2027-09-13T17:00:00Z"
        assertEquals(PublicStatus.PENDING, PublicStatus.of(event(1, upcoming.first, upcoming.second, "PENDING"), now))
        assertEquals(PublicStatus.APPROVED, PublicStatus.of(event(1, upcoming.first, upcoming.second, "APPROVED"), now))
        assertEquals(PublicStatus.REJECTED, PublicStatus.of(event(1, upcoming.first, upcoming.second, "REJECTED"), now))
        assertEquals(PublicStatus.CANCELLED,
            PublicStatus.of(event(1, upcoming.first, upcoming.second, "APPROVED", status = "CANCELLED"), now))
        assertEquals(PublicStatus.ENDED, PublicStatus.of(event(1, "2027-08-01T09:00:00Z", "2027-08-02T09:00:00Z", "APPROVED"), now))
    }

    @Test
    fun `your public events list live ones first, soonest first`() = runTest {
        val far = "2099-10-01T09:00:00Z" to "2099-10-02T09:00:00Z"
        val soon = "2099-09-01T09:00:00Z" to "2099-09-02T09:00:00Z"
        val repo = FakeRepo(listOf(
            event(1, "2020-01-01T09:00:00Z", "2020-01-02T09:00:00Z"),
            event(2, far.first, far.second),
            event(3, soon.first, soon.second, status = "CANCELLED"),
            event(4, soon.first, soon.second),
        ))
        val vm = PublicEventsViewModel(repo)

        vm.load()

        assertEquals(listOf(4L, 2L, 1L, 3L), vm.state.value.mine!!.map { it.id })
    }

    @Test
    fun `card dates read like Figma`() {
        assertEquals("Sep. 4 – Sep. 13", PublicEventFormat.dates(event(1, "2027-09-04T09:00:00Z", "2027-09-13T17:00:00Z")))
        assertEquals("Sep. 4", PublicEventFormat.dates(event(1, "2027-09-04T09:00:00Z", "2027-09-04T17:00:00Z")))
    }
}
