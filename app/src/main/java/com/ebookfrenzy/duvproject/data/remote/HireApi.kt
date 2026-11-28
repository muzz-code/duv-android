package com.ebookfrenzy.duvproject.data.remote

import com.ebookfrenzy.duvproject.data.remote.dto.CreateHireRequest
import com.ebookfrenzy.duvproject.data.remote.dto.EntertainerDto
import com.ebookfrenzy.duvproject.data.remote.dto.HireRequestDto
import com.ebookfrenzy.duvproject.data.remote.dto.PageDto
import okhttp3.ResponseBody
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Url

/** Finding approved entertainers and sending them a hire request (backend EntertainerController, HireRequestController). */
interface HireApi {

    /** Price filters match entertainers whose [base, highest] range overlaps [minPrice, maxPrice]. */
    @GET("api/v1/entertainers")
    suspend fun search(
        @Query("type") type: String?,
        @Query("state") state: String?,
        @Query("minPrice") minPrice: Long?,
        @Query("maxPrice") maxPrice: Long?,
        @Query("size") size: Int = 50,
    ): PageDto<EntertainerDto>

    @GET("api/v1/entertainers/{id}")
    suspend fun entertainer(@Path("id") id: Long): EntertainerDto

    /** [path] is an entertainer's photoUrl. */
    @GET
    suspend fun photo(@Url path: String): ResponseBody

    @POST("api/v1/hire-requests")
    suspend fun request(@Body body: CreateHireRequest): HireRequestDto
}
