package com.ebookfrenzy.duvproject.data.repository

import com.ebookfrenzy.duvproject.data.remote.ApiResult
import com.ebookfrenzy.duvproject.data.remote.PaymentApi
import com.ebookfrenzy.duvproject.data.remote.apiCall
import com.ebookfrenzy.duvproject.data.remote.dto.CheckoutDto
import com.ebookfrenzy.duvproject.data.remote.dto.PaymentDto
import com.google.gson.Gson
import javax.inject.Inject

interface PaymentRepository {
    companion object {
        const val CLIENT = "CLIENT"
        const val ENTERTAINER = "ENTERTAINER"
    }

    /** [side] "CLIENT" (what the user paid) or "ENTERTAINER" (what the entertainer is owed and was paid). */
    suspend fun payments(side: String = CLIENT): ApiResult<List<PaymentDto>>
    suspend fun checkout(hireRequestId: Long): ApiResult<CheckoutDto>
    suspend fun verify(paymentId: Long): ApiResult<PaymentDto>
}

class NetworkPaymentRepository @Inject constructor(
    private val api: PaymentApi,
    private val gson: Gson,
) : PaymentRepository {
    override suspend fun payments(side: String) = apiCall(gson) { api.mine(side).items }
    override suspend fun checkout(hireRequestId: Long) = apiCall(gson) { api.checkout(hireRequestId) }
    override suspend fun verify(paymentId: Long) = apiCall(gson) { api.verify(paymentId) }
}
