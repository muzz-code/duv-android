package com.ebookfrenzy.duvproject.data.repository

import com.ebookfrenzy.duvproject.data.remote.ApiResult
import com.ebookfrenzy.duvproject.data.remote.BiddingApi
import com.ebookfrenzy.duvproject.data.remote.apiCall
import com.ebookfrenzy.duvproject.data.remote.dto.AuctionDto
import com.ebookfrenzy.duvproject.data.remote.dto.BidBody
import com.ebookfrenzy.duvproject.data.remote.dto.BidDto
import com.ebookfrenzy.duvproject.data.remote.dto.MyBidDto
import com.google.gson.Gson
import javax.inject.Inject

/** Entertainer side of auctions: what's open, their bids, and bidding. */
interface BiddingRepository {
    suspend fun open(): ApiResult<List<AuctionDto>>
    suspend fun myBids(): ApiResult<List<MyBidDto>>
    suspend fun auction(id: Long): ApiResult<AuctionDto>
    /** Null when they haven't bid. */
    suspend fun myBid(auctionId: Long): ApiResult<BidDto?>
    suspend fun bid(auctionId: Long, amount: Long, message: String?): ApiResult<BidDto>
}

class NetworkBiddingRepository @Inject constructor(private val api: BiddingApi, private val gson: Gson) : BiddingRepository {
    override suspend fun open() = apiCall(gson) { api.open().items }
    override suspend fun myBids() = apiCall(gson) { api.myBids().items }
    override suspend fun auction(id: Long) = apiCall(gson) { api.get(id) }
    override suspend fun myBid(auctionId: Long) = apiCall(gson) { api.myBid(auctionId).firstOrNull() }
    override suspend fun bid(auctionId: Long, amount: Long, message: String?) =
        apiCall(gson) { api.bid(auctionId, BidBody(amount, message)) }
}
