package com.ebookfrenzy.duvproject.data.repository

import com.ebookfrenzy.duvproject.data.remote.ApiResult
import com.ebookfrenzy.duvproject.data.remote.NotificationApi
import com.ebookfrenzy.duvproject.data.remote.apiCall
import com.ebookfrenzy.duvproject.data.remote.dto.NotificationDto
import com.ebookfrenzy.duvproject.data.remote.requireSuccess
import com.google.gson.Gson
import javax.inject.Inject

interface NotificationRepository {
    suspend fun notifications(): ApiResult<List<NotificationDto>>
    suspend fun unreadCount(): ApiResult<Long>
    suspend fun markRead(id: Long): ApiResult<Unit>
    suspend fun markAllRead(): ApiResult<Unit>
}

class NetworkNotificationRepository @Inject constructor(
    private val api: NotificationApi,
    private val gson: Gson,
) : NotificationRepository {
    override suspend fun notifications() = apiCall(gson) { api.list().items }
    override suspend fun unreadCount() = apiCall(gson) { api.unreadCount().unread }
    override suspend fun markRead(id: Long) = apiCall(gson) { api.markRead(id).requireSuccess() }
    override suspend fun markAllRead() = apiCall(gson) { api.markAllRead().requireSuccess() }
}
