package com.ebookfrenzy.duvproject.data.remote

import com.ebookfrenzy.duvproject.data.remote.dto.AuctionDto
import com.ebookfrenzy.duvproject.data.remote.dto.BidBody
import com.ebookfrenzy.duvproject.data.remote.dto.BidDto
import com.ebookfrenzy.duvproject.data.remote.dto.MyBidDto
import com.ebookfrenzy.duvproject.data.remote.dto.PageDto
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

/** The entertainer's side of auctions (approved entertainers only; others get 403). */
interface BiddingApi {

    /** Auctions open to this entertainer's type right now, closing soonest first. */
    @GET("api/v1/auctions/open")
    suspend fun open(@Query("size") size: Int = 100): PageDto<AuctionDto>

    /** Auctions they bid on, latest first. */
    @GET("api/v1/auctions/my-bids")
    suspend fun myBids(@Query("size") size: Int = 100): PageDto<MyBidDto>

    @GET("api/v1/auctions/{id}")
    suspend fun get(@Path("id") id: Long): AuctionDto

    /** For an entertainer this is just their own bid (empty if none). */
    @GET("api/v1/auctions/{id}/bids")
    suspend fun myBid(@Path("id") id: Long): List<BidDto>

    /** Places a bid, or changes the existing one, until bidding closes. */
    @PUT("api/v1/auctions/{id}/bid")
    suspend fun bid(@Path("id") id: Long, @Body body: BidBody): BidDto
}
