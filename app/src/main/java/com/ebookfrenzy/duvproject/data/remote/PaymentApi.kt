package com.ebookfrenzy.duvproject.data.remote

import com.ebookfrenzy.duvproject.data.remote.dto.CheckoutDto
import com.ebookfrenzy.duvproject.data.remote.dto.PageDto
import com.ebookfrenzy.duvproject.data.remote.dto.PaymentDto
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/** Pay Now and Payments History (backend PaymentController). */
interface PaymentApi {

    /** Payments for the user's bookings, newest first. */
    @GET("api/v1/payments")
    suspend fun mine(@Query("as") side: String = "CLIENT", @Query("size") size: Int = 100): PageDto<PaymentDto>

    /** Starts a Paystack checkout for an accepted booking. */
    @POST("api/v1/hire-requests/{id}/payment/checkout")
    suspend fun checkout(@Path("id") hireRequestId: Long): CheckoutDto

    /** After the checkout page: the backend confirms with Paystack. */
    @POST("api/v1/payments/{id}/verify")
    suspend fun verify(@Path("id") paymentId: Long): PaymentDto
}
