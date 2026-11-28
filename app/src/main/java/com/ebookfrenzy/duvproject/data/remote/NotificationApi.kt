package com.ebookfrenzy.duvproject.data.remote

import com.ebookfrenzy.duvproject.data.remote.dto.NotificationDto
import com.ebookfrenzy.duvproject.data.remote.dto.PageDto
import com.ebookfrenzy.duvproject.data.remote.dto.UnreadCountDto
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/** In-app notifications (backend NotificationController). */
interface NotificationApi {

    /** Newest first. */
    @GET("api/v1/notifications")
    suspend fun list(@Query("size") size: Int = 50): PageDto<NotificationDto>

    @GET("api/v1/notifications/unread-count")
    suspend fun unreadCount(): UnreadCountDto

    @POST("api/v1/notifications/{id}/read")
    suspend fun markRead(@Path("id") id: Long): Response<Unit>

    @POST("api/v1/notifications/read-all")
    suspend fun markAllRead(): Response<Unit>
}
