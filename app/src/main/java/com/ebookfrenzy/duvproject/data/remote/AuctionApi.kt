package com.ebookfrenzy.duvproject.data.remote

import com.ebookfrenzy.duvproject.data.remote.dto.AuctionDto
import com.ebookfrenzy.duvproject.data.remote.dto.AwardBody
import com.ebookfrenzy.duvproject.data.remote.dto.BidDto
import com.ebookfrenzy.duvproject.data.remote.dto.CreateAuctionBody
import com.ebookfrenzy.duvproject.data.remote.dto.PageDto
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/** The organiser's side of auctions (backend AuctionController). */
interface AuctionApi {

    /** Newest first. */
    @GET("api/v1/auctions/mine")
    suspend fun mine(@Query("size") size: Int = 100): PageDto<AuctionDto>

    @POST("api/v1/events/{eventId}/auction")
    suspend fun create(@Path("eventId") eventId: Long, @Body body: CreateAuctionBody): AuctionDto

    @GET("api/v1/auctions/{id}")
    suspend fun get(@Path("id") id: Long): AuctionDto

    /** Every bid, cheapest first. */
    @GET("api/v1/auctions/{id}/bids")
    suspend fun bids(@Path("id") id: Long): List<BidDto>

    /** Picks the winner; the backend books them with an accepted hire request. */
    @POST("api/v1/auctions/{id}/award")
    suspend fun award(@Path("id") id: Long, @Body body: AwardBody): AuctionDto

    @POST("api/v1/auctions/{id}/cancel")
    suspend fun cancel(@Path("id") id: Long): AuctionDto
}
