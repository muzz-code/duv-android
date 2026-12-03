package com.ebookfrenzy.duvproject.data.remote

import com.ebookfrenzy.duvproject.data.remote.dto.HireRequestDto
import com.ebookfrenzy.duvproject.data.remote.dto.PageDto
import com.ebookfrenzy.duvproject.data.remote.dto.ReviewBody
import com.ebookfrenzy.duvproject.data.remote.dto.ReviewDto
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/** Leave A Review (backend ReviewController). */
interface ReviewApi {

    /** Completed bookings the user hasn't reviewed yet, newest first. */
    /** An entertainer's reviews, newest first. */
    @GET("api/v1/entertainers/{id}/reviews")
    suspend fun forEntertainer(@Path("id") entertainerId: Long, @Query("size") size: Int = 100): PageDto<ReviewDto>

    @GET("api/v1/reviews/pending")
    suspend fun pending(): List<HireRequestDto>

    @POST("api/v1/hire-requests/{id}/review")
    suspend fun review(@Path("id") hireRequestId: Long, @Body body: ReviewBody): ReviewDto
}
