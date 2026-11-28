package com.ebookfrenzy.duvproject.data.repository

import com.ebookfrenzy.duvproject.data.remote.ApiResult
import com.ebookfrenzy.duvproject.data.remote.HireApi
import com.ebookfrenzy.duvproject.data.remote.apiCall
import com.ebookfrenzy.duvproject.data.remote.dto.CreateHireRequest
import com.ebookfrenzy.duvproject.data.remote.dto.EntertainerDto
import com.ebookfrenzy.duvproject.data.remote.dto.HireRequestDto
import com.google.gson.Gson
import javax.inject.Inject

/** What the user filters on in Figma "Hire Entertainers > Recommended". Nulls mean "any". */
data class EntertainerFilters(
    val type: String? = null,
    val state: String? = null,
    val minPrice: Long? = null,
    val maxPrice: Long? = null,
)

interface HireRepository {
    suspend fun search(filters: EntertainerFilters): ApiResult<List<EntertainerDto>>
    suspend fun entertainer(id: Long): ApiResult<EntertainerDto>
    suspend fun photo(path: String): ApiResult<ByteArray>
    suspend fun request(eventId: Long, entertainerId: Long, offeredPrice: Long, note: String?): ApiResult<HireRequestDto>
}

class NetworkHireRepository @Inject constructor(
    private val api: HireApi,
    private val gson: Gson,
) : HireRepository {

    override suspend fun search(filters: EntertainerFilters) = apiCall(gson) {
        api.search(filters.type, filters.state, filters.minPrice, filters.maxPrice).items
    }

    override suspend fun entertainer(id: Long) = apiCall(gson) { api.entertainer(id) }

    override suspend fun photo(path: String) = apiCall(gson) { api.photo(path).use { it.bytes() } }

    override suspend fun request(eventId: Long, entertainerId: Long, offeredPrice: Long, note: String?) =
        apiCall(gson) { api.request(CreateHireRequest(eventId, entertainerId, offeredPrice, note)) }
}
