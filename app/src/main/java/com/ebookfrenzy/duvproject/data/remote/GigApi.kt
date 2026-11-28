package com.ebookfrenzy.duvproject.data.remote

import com.ebookfrenzy.duvproject.data.remote.dto.HireRequestDto
import com.ebookfrenzy.duvproject.data.remote.dto.PageDto
import com.ebookfrenzy.duvproject.data.remote.dto.ReasonBody
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/** The entertainer's side of hire requests ("gigs"): what organisers asked them to do, and answering. */
interface GigApi {

    /** Requests this entertainer received, newest first. */
    @GET("api/v1/hire-requests")
    suspend fun received(@Query("as") side: String = "ENTERTAINER", @Query("size") size: Int = 100): PageDto<HireRequestDto>

    @GET("api/v1/hire-requests/{id}")
    suspend fun get(@Path("id") id: Long): HireRequestDto

    /** Fails with a clear message if it clashes with another booking. */
    @POST("api/v1/hire-requests/{id}/accept")
    suspend fun accept(@Path("id") id: Long): HireRequestDto

    @POST("api/v1/hire-requests/{id}/decline")
    suspend fun decline(@Path("id") id: Long, @Body body: ReasonBody): HireRequestDto

    /** An accepted booking, before the event starts. */
    @POST("api/v1/hire-requests/{id}/cancel")
    suspend fun cancel(@Path("id") id: Long, @Body body: ReasonBody): HireRequestDto
}
