package com.ebookfrenzy.duvproject.data.repository

import com.ebookfrenzy.duvproject.data.remote.ApiResult
import com.ebookfrenzy.duvproject.data.remote.EventApi
import com.ebookfrenzy.duvproject.data.remote.apiCall
import com.ebookfrenzy.duvproject.data.remote.dto.EventDto
import com.ebookfrenzy.duvproject.data.remote.dto.EventRequest
import com.ebookfrenzy.duvproject.data.remote.dto.HireRequestDto
import com.google.gson.Gson
import javax.inject.Inject

/** "My Events": list, view, add, edit and cancel the user's events. */
interface EventRepository {
    suspend fun myEvents(): ApiResult<List<EventDto>>
    suspend fun event(id: Long): ApiResult<EventDto>
    suspend fun save(id: Long?, request: EventRequest): ApiResult<EventDto>
    suspend fun cancel(id: Long): ApiResult<EventDto>
    /** Hire requests the user made for [eventId]. */
    suspend fun requestsFor(eventId: Long): ApiResult<List<HireRequestDto>>
}

class NetworkEventRepository @Inject constructor(
    private val api: EventApi,
    private val gson: Gson,
) : EventRepository {

    override suspend fun myEvents() = apiCall(gson) { api.mine().items }

    override suspend fun event(id: Long) = apiCall(gson) { api.get(id) }

    override suspend fun save(id: Long?, request: EventRequest) =
        apiCall(gson) { if (id == null) api.create(request) else api.update(id, request) }

    override suspend fun cancel(id: Long) = apiCall(gson) { api.cancel(id) }

    override suspend fun requestsFor(eventId: Long) =
        apiCall(gson) { api.myHireRequests().items.filter { it.event.id == eventId } }
}
