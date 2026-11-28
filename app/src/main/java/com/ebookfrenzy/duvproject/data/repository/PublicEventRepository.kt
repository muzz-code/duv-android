package com.ebookfrenzy.duvproject.data.repository

import com.ebookfrenzy.duvproject.data.remote.ApiResult
import com.ebookfrenzy.duvproject.data.remote.EventApi
import com.ebookfrenzy.duvproject.data.remote.apiCall
import com.ebookfrenzy.duvproject.data.remote.dto.EventDto
import com.ebookfrenzy.duvproject.data.remote.dto.EventRequest
import com.google.gson.Gson
import javax.inject.Inject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody

/** "Public Events": everyone's approved upcoming events, the user's own public events, and adding one. */
interface PublicEventRepository {
    suspend fun upcoming(): ApiResult<List<EventDto>>
    /** All of the user's public events (any status), soonest first. */
    suspend fun mine(): ApiResult<List<EventDto>>
    suspend fun event(id: Long): ApiResult<EventDto>
    suspend fun save(id: Long?, request: EventRequest): ApiResult<EventDto>
    suspend fun uploadPhoto(id: Long, jpeg: ByteArray): ApiResult<EventDto>
    suspend fun photo(id: Long): ApiResult<ByteArray>
    suspend fun cancel(id: Long): ApiResult<EventDto>
}

class NetworkPublicEventRepository @Inject constructor(
    private val api: EventApi,
    private val gson: Gson,
) : PublicEventRepository {

    override suspend fun upcoming() = apiCall(gson) { api.publicEvents().items }

    override suspend fun mine() = apiCall(gson) { api.mine(status = null, isPublic = true).items }

    override suspend fun event(id: Long) = apiCall(gson) { api.get(id) }

    override suspend fun save(id: Long?, request: EventRequest) =
        apiCall(gson) { if (id == null) api.create(request) else api.update(id, request) }

    override suspend fun uploadPhoto(id: Long, jpeg: ByteArray) = apiCall(gson) {
        api.uploadPhoto(id, MultipartBody.Part.createFormData("file", "event.jpg", jpeg.toRequestBody("image/jpeg".toMediaType())))
    }

    override suspend fun photo(id: Long) = apiCall(gson) { api.photo(id).use { it.bytes() } }

    override suspend fun cancel(id: Long) = apiCall(gson) { api.cancel(id) }
}
