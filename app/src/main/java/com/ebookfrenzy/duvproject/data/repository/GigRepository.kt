package com.ebookfrenzy.duvproject.data.repository

import com.ebookfrenzy.duvproject.data.remote.ApiResult
import com.ebookfrenzy.duvproject.data.remote.GigApi
import com.ebookfrenzy.duvproject.data.remote.apiCall
import com.ebookfrenzy.duvproject.data.remote.dto.HireRequestDto
import com.ebookfrenzy.duvproject.data.remote.dto.ReasonBody
import com.google.gson.Gson
import javax.inject.Inject

/** Entertainer side: requests received, accepting, declining and cancelling a booking. */
interface GigRepository {
    suspend fun received(): ApiResult<List<HireRequestDto>>
    suspend fun request(id: Long): ApiResult<HireRequestDto>
    suspend fun accept(id: Long): ApiResult<HireRequestDto>
    suspend fun decline(id: Long, reason: String?): ApiResult<HireRequestDto>
    suspend fun cancel(id: Long, reason: String?): ApiResult<HireRequestDto>
}

class NetworkGigRepository @Inject constructor(private val api: GigApi, private val gson: Gson) : GigRepository {
    override suspend fun received() = apiCall(gson) { api.received().items }
    override suspend fun request(id: Long) = apiCall(gson) { api.get(id) }
    override suspend fun accept(id: Long) = apiCall(gson) { api.accept(id) }
    override suspend fun decline(id: Long, reason: String?) = apiCall(gson) { api.decline(id, ReasonBody(reason)) }
    override suspend fun cancel(id: Long, reason: String?) = apiCall(gson) { api.cancel(id, ReasonBody(reason)) }
}
