package com.ebookfrenzy.duvproject.data.remote

import com.ebookfrenzy.duvproject.data.remote.dto.EventDto
import com.ebookfrenzy.duvproject.data.remote.dto.EventRequest
import com.ebookfrenzy.duvproject.data.remote.dto.HireRequestDto
import com.ebookfrenzy.duvproject.data.remote.dto.PageDto
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

/** The signed-in user's own events (backend EventController) and the hire requests made for them. */
interface EventApi {

    /** Soonest first. */
    @GET("api/v1/events")
    suspend fun mine(@Query("status") status: String = "ACTIVE", @Query("size") size: Int = 100): PageDto<EventDto>

    @GET("api/v1/events/{id}")
    suspend fun get(@Path("id") id: Long): EventDto

    @POST("api/v1/events")
    suspend fun create(@Body body: EventRequest): EventDto

    @PUT("api/v1/events/{id}")
    suspend fun update(@Path("id") id: Long, @Body body: EventRequest): EventDto

    /** "Delete" in the event menu: the backend keeps the record but marks it cancelled. */
    @POST("api/v1/events/{id}/cancel")
    suspend fun cancel(@Path("id") id: Long): EventDto

    /** Requests this user sent, newest first. */
    @GET("api/v1/hire-requests")
    suspend fun myHireRequests(@Query("as") side: String = "CLIENT", @Query("size") size: Int = 100): PageDto<HireRequestDto>
}
