package com.ebookfrenzy.duvproject.ui.entertainer.bidding

import com.ebookfrenzy.duvproject.MainDispatcherRule
import com.ebookfrenzy.duvproject.R
import com.ebookfrenzy.duvproject.data.remote.ApiResult
import com.ebookfrenzy.duvproject.data.remote.dto.AuctionDto
import com.ebookfrenzy.duvproject.data.remote.dto.AuctionEventDto
import com.ebookfrenzy.duvproject.data.remote.dto.BidDto
import com.ebookfrenzy.duvproject.data.remote.dto.MyBidDto
import com.ebookfrenzy.duvproject.data.repository.BiddingRepository
import com.ebookfrenzy.duvproject.ui.user.auctions.AuctionFormat
import com.ebookfrenzy.duvproject.ui.user.myevents.EventMessage
import java.time.Instant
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

class BiddingTest {

    @get:Rule val mainRule = MainDispatcherRule()
    private lateinit var savedZone: TimeZone
    @Before fun lagos() { savedZone = TimeZone.getDefault(); TimeZone.setDefault(TimeZone.getTimeZone("Africa/Lagos")) }
    @After fun restore() { TimeZone.setDefault(savedZone) }

    private val now = Instant.parse("2026-12-01T10:00:00Z")

    private fun auction(status: String = "OPEN", winner: Long? = null, opensAt: String? = null) = AuctionDto(
        id = 9, status = status, entertainerType = null, maxBudget = 500_000.0, closesAt = "2099-12-20T22:59:00Z",
        bidCount = 1, winningBidId = winner,
        event = AuctionEventDto(5, "Wedding", "WEDDING", "2099-12-24T17:00:00Z", "2099-12-24T21:00:00Z", null, "Lagos", "Yaba"),
        opensAt = opensAt, minBudget = 100_000.0, preferredGenre = "Afrobeats", placeOfEvent = " ",
    )

    private val bid = BidDto(3, 7, "dax", "DJ", 150_000.0, null, "2026-12-02T10:00:00Z")

    @Test
    fun `outcome of a bid`() {
        assertEquals(BidOutcome.WON, BidOutcome.of(MyBidDto(auction("AWARDED", winner = 3), bid, won = true)))
        assertEquals(BidOutcome.LOST, BidOutcome.of(MyBidDto(auction("AWARDED", winner = 4), bid, won = false)))
        assertEquals(BidOutcome.CANCELLED, BidOutcome.of(MyBidDto(auction("CANCELLED"), bid, won = false)))
        assertEquals(BidOutcome.WAITING, BidOutcome.of(MyBidDto(auction("CLOSED"), bid, won = false)))
    }

    @Test
    fun `auction details skip what the organiser left blank`() {
        val labels = AuctionFormat.details(auction(), { "s$it" }, format = { r, a, b -> "$r|$a|$b" }, now = now).map { it.first }
        assertTrue(R.string.auction_label_genre in labels)
        assertTrue(R.string.auction_label_budget in labels)
        assertFalse("blank place is left out", R.string.auction_label_place in labels)
        assertFalse(R.string.auction_label_language in labels)
    }

    private class FakeBidding(
        val openResult: ApiResult<List<AuctionDto>> = ApiResult.Success(emptyList()),
        var mine: BidDto? = null,
    ) : BiddingRepository {
        var sent: Pair<Long, String?>? = null
        override suspend fun open() = openResult
        override suspend fun myBids() = if (openResult is ApiResult.Failure) openResult else ApiResult.Success(emptyList<MyBidDto>())
        override suspend fun auction(id: Long) = ApiResult.Success(
            AuctionDto(9, "OPEN", null, 500_000.0, "2099-12-20T22:59:00Z", 0, null,
                AuctionEventDto(5, "Wedding", "WEDDING", "2099-12-24T17:00:00Z", "2099-12-24T21:00:00Z", null, "Lagos", "Yaba")),
        )
        override suspend fun myBid(auctionId: Long) = ApiResult.Success(mine)
        override suspend fun bid(auctionId: Long, amount: Long, message: String?) =
            ApiResult.Success(BidDto(3, 7, "dax", "DJ", amount.toDouble(), message, "2026-12-02T10:00:00Z")).also {
                sent = amount to message; mine = it.data
            }
    }

    @Test
    fun `an entertainer who isn't approved sees the explanation, not an error`() = runTest {
        val vm = BiddingListViewModel(FakeBidding(ApiResult.Failure("Only approved entertainers can bid", code = "FORBIDDEN")))
        vm.load()
        assertTrue(vm.state.value.notApproved)
    }

    @Test
    fun `placing then changing a bid`() = runTest {
        val repo = FakeBidding()
        val vm = BidViewModel(repo)
        vm.load(9)
        assertNull(vm.state.value.myBid)

        vm.bid(null, "")
        assertEquals(EventMessage.Res(R.string.bidding_error_amount), vm.messages.first())

        vm.bid(150_000, "  Full set  ")
        assertEquals(150_000L to "Full set", repo.sent)
        assertEquals(EventMessage.Res(R.string.bidding_placed), vm.messages.first())

        vm.bid(140_000, "")
        assertEquals(140_000L to null, repo.sent)
        assertEquals(EventMessage.Res(R.string.bidding_updated), vm.messages.first())
    }
}
