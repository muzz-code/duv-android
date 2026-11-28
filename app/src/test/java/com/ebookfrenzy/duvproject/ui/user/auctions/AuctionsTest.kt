package com.ebookfrenzy.duvproject.ui.user.auctions

import com.ebookfrenzy.duvproject.MainDispatcherRule
import com.ebookfrenzy.duvproject.R
import com.ebookfrenzy.duvproject.data.remote.ApiResult
import com.ebookfrenzy.duvproject.data.remote.dto.AuctionDto
import com.ebookfrenzy.duvproject.data.remote.dto.AuctionEventDto
import com.ebookfrenzy.duvproject.data.remote.dto.BidDto
import com.ebookfrenzy.duvproject.data.remote.dto.CreateAuctionBody
import com.ebookfrenzy.duvproject.data.remote.dto.EventDto
import com.ebookfrenzy.duvproject.data.repository.AuctionRepository
import com.ebookfrenzy.duvproject.data.repository.EntertainerFilters
import com.ebookfrenzy.duvproject.data.repository.HireRepository
import com.ebookfrenzy.duvproject.ui.user.myevents.EventMessage
import java.time.Instant
import java.time.LocalDate
import java.util.TimeZone
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class AuctionsTest {

    @get:Rule val mainRule = MainDispatcherRule()
    private lateinit var savedZone: TimeZone
    @Before fun lagos() { savedZone = TimeZone.getDefault(); TimeZone.setDefault(TimeZone.getTimeZone("Africa/Lagos")) }
    @After fun restore() { TimeZone.setDefault(savedZone) }

    /** 1 Dec 2026, 11:00 in Lagos. */
    private val now = Instant.parse("2026-12-01T10:00:00Z")

    /** The event starts 24 Dec at 18:00 in Lagos. */
    private val event = EventDto(
        id = 5, title = "Anniversary", eventType = "ANNIVERSARY", startsAt = "2026-12-24T17:00:00Z",
        endsAt = "2026-12-24T21:00:00Z", venue = null, state = "Lagos", cityLga = "Yaba", description = null,
        isPublic = false, status = "ACTIVE", streetAddress = null, city = null, landmark = null, addressNotes = null,
    )

    private fun form(
        start: LocalDate? = LocalDate.of(2026, 12, 1), end: LocalDate? = LocalDate.of(2026, 12, 20),
        base: Long? = 100_000, highest: Long? = 500_000,
    ) = AuctionForm(event, "DJ", "Hotel or hall", "100 – 300 guests", "Mixed ages", "Afrobeats", " Yoruba ",
        start, end, base, highest)

    private fun auction(status: String = "OPEN", opensAt: String? = null, winner: Long? = null) = AuctionDto(
        id = 9, status = status, entertainerType = "DJ", maxBudget = 500_000.0, closesAt = "2026-12-20T23:00:00Z",
        bidCount = 1, winningBidId = winner, event = AuctionEventDto(5, "Anniversary", "ANNIVERSARY",
            event.startsAt, event.endsAt, null, "Lagos", "Yaba"),
        opensAt = opensAt,
    )

    private val bid = BidDto(3, 7, "DJ Dax", "DJ", 200_000.0, "Full set", "2026-12-02T10:00:00Z")

    private class FakeRepo(val auction: AuctionDto) : AuctionRepository {
        var created: Pair<Long, CreateAuctionBody>? = null
        var awarded: Long? = null
        override suspend fun myAuctions() = ApiResult.Success(listOf(auction))
        override suspend fun create(eventId: Long, body: CreateAuctionBody) =
            ApiResult.Success(auction).also { created = eventId to body }
        override suspend fun auction(id: Long) = ApiResult.Success(auction)
        override suspend fun bids(id: Long) = ApiResult.Success(emptyList<BidDto>())
        override suspend fun award(id: Long, bidId: Long) =
            ApiResult.Success(auction.copy(status = "AWARDED", winningBidId = bidId)).also { awarded = bidId }
        override suspend fun cancel(id: Long) = ApiResult.Success(auction.copy(status = "CANCELLED"))
    }

    /** Bid photos aren't loaded in these tests. */
    private object NoHire : HireRepository {
        private val none = ApiResult.Failure("not used")
        override suspend fun search(filters: EntertainerFilters) = none
        override suspend fun entertainer(id: Long) = none
        override suspend fun photo(path: String) = none
        override suspend fun request(eventId: Long, entertainerId: Long, offeredPrice: Long, note: String?) = none
        override suspend fun myRequests() = none
        override suspend fun hireRequest(id: Long) = none
        override suspend fun cancel(id: Long) = none
        override suspend fun complete(id: Long) = none
    }

    @Test
    fun `bidding today opens now and closes at 11-59 PM on the end date in Lagos`() {
        val body = (CreateAuctionViewModel.build(form(), now) as CreateAuctionViewModel.Built.Body).body
        assertNull("starting today means straight away", body.opensAt)
        assertEquals("2026-12-20T22:59:00Z", body.closesAt)
        assertEquals(100_000L, body.minBudget)
        assertEquals(500_000L, body.maxBudget)
        assertEquals("DJ", body.entertainerType)
        assertEquals("Yoruba", body.preferredLanguage)
        assertEquals("Afrobeats", body.preferredGenre)
    }

    @Test
    fun `a later start date opens at its midnight, and the event day closes when the event starts`() {
        val body = (CreateAuctionViewModel.build(form(LocalDate.of(2026, 12, 5), LocalDate.of(2026, 12, 24)), now)
            as CreateAuctionViewModel.Built.Body).body
        assertEquals("2026-12-04T23:00:00Z", body.opensAt)
        assertEquals("2026-12-24T17:00:00Z", body.closesAt)
    }

    @Test
    fun `form rules`() {
        fun error(f: AuctionForm) = (CreateAuctionViewModel.build(f, now) as CreateAuctionViewModel.Built.Error).message
        assertEquals(R.string.auction_error_event, error(form().copy(event = null)))
        assertEquals(R.string.auction_error_dates, error(form(end = null)))
        assertEquals(R.string.auction_error_end_before_start, error(form(LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 9))))
        assertEquals(R.string.auction_error_after_event, error(form(end = LocalDate.of(2026, 12, 25))))
        assertEquals(R.string.auction_error_end_passed, error(form(LocalDate.of(2026, 11, 20), LocalDate.of(2026, 11, 30))))
        assertEquals(R.string.hire_error_budget, error(form(base = 600_000)))
    }

    @Test
    fun `creating sends the auction for the chosen event`() = runTest {
        val repo = FakeRepo(auction())
        val vm = CreateAuctionViewModel(repo)

        vm.create(form(start = LocalDate.now(), end = LocalDate.now().plusDays(3)).copy(
            event = event.copy(startsAt = Instant.now().plusSeconds(30L * 86_400).toString())))

        assertEquals(5L, repo.created!!.first)
        assertEquals(9L, vm.created.first())
    }

    @Test
    fun `window says when bidding opens, closes, closed or ended early`() {
        val text: (Int, String) -> String = { res, arg -> "$res|$arg" }
        assertEquals("${R.string.auction_opens}|Dec 5, 1:00AM",
            AuctionFormat.window(auction(opensAt = "2026-12-05T00:00:00Z"), text, now))
        assertEquals("${R.string.auction_closes}|Dec 21, 12:00AM", AuctionFormat.window(auction(), text, now))
        assertEquals("${R.string.auction_ended_early}|", AuctionFormat.window(auction("AWARDED", winner = 3), text, now))
        assertEquals("${R.string.auction_closed_on}|Dec 21, 12:00AM",
            AuctionFormat.window(auction("CLOSED"), text, Instant.parse("2026-12-22T10:00:00Z")))
    }

    @Test
    fun `stage reads the start date and status`() {
        assertEquals(AuctionStage.SCHEDULED, AuctionStage.of(auction(opensAt = "2026-12-05T00:00:00Z"), now))
        assertEquals(AuctionStage.OPEN, AuctionStage.of(auction(opensAt = "2026-11-30T00:00:00Z"), now))
        assertEquals(AuctionStage.CLOSED, AuctionStage.of(auction("CLOSED"), now))
        assertEquals(AuctionStage.AWARDED, AuctionStage.of(auction("AWARDED"), now))
        assertEquals(AuctionStage.CANCELLED, AuctionStage.of(auction("CANCELLED"), now))
    }

    @Test
    fun `the organiser can choose while open or closed, and choosing books the winner`() = runTest {
        val repo = FakeRepo(auction("CLOSED"))
        val vm = AuctionDetailViewModel(repo, NoHire)
        vm.load(9)
        assertTrue(vm.canChoose(vm.state.value.auction!!, now))
        assertFalse(vm.canChoose(auction(opensAt = "2026-12-05T00:00:00Z"), now))

        vm.award(bid)

        assertEquals(3L, repo.awarded)
        assertEquals(3L, vm.state.value.auction!!.winningBidId)
        assertEquals(EventMessage.Res(R.string.auction_awarded), vm.messages.first())
        assertFalse(vm.canChoose(vm.state.value.auction!!, now))
    }
}
