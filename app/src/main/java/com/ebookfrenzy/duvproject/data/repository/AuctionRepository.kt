package com.ebookfrenzy.duvproject.data.repository

import com.ebookfrenzy.duvproject.data.remote.ApiResult
import com.ebookfrenzy.duvproject.data.remote.AuctionApi
import com.ebookfrenzy.duvproject.data.remote.apiCall
import com.ebookfrenzy.duvproject.data.remote.dto.AuctionDto
import com.ebookfrenzy.duvproject.data.remote.dto.AwardBody
import com.ebookfrenzy.duvproject.data.remote.dto.BidDto
import com.ebookfrenzy.duvproject.data.remote.dto.CreateAuctionBody
import com.google.gson.Gson
import javax.inject.Inject

/** "Auctions": the user's auctions, creating one for an event, its bids, and choosing a winner. */
interface AuctionRepository {
    suspend fun myAuctions(): ApiResult<List<AuctionDto>>
    suspend fun create(eventId: Long, body: CreateAuctionBody): ApiResult<AuctionDto>
    suspend fun auction(id: Long): ApiResult<AuctionDto>
    suspend fun bids(id: Long): ApiResult<List<BidDto>>
    suspend fun award(id: Long, bidId: Long): ApiResult<AuctionDto>
    suspend fun cancel(id: Long): ApiResult<AuctionDto>
}

class NetworkAuctionRepository @Inject constructor(
    private val api: AuctionApi,
    private val gson: Gson,
) : AuctionRepository {
    override suspend fun myAuctions() = apiCall(gson) { api.mine().items }
    override suspend fun create(eventId: Long, body: CreateAuctionBody) = apiCall(gson) { api.create(eventId, body) }
    override suspend fun auction(id: Long) = apiCall(gson) { api.get(id) }
    override suspend fun bids(id: Long) = apiCall(gson) { api.bids(id) }
    override suspend fun award(id: Long, bidId: Long) = apiCall(gson) { api.award(id, AwardBody(bidId)) }
    override suspend fun cancel(id: Long) = apiCall(gson) { api.cancel(id) }
}
