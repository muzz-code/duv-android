package com.ebookfrenzy.duvproject.data.repository

import com.ebookfrenzy.duvproject.data.remote.ApiResult
import com.ebookfrenzy.duvproject.data.remote.ReviewApi
import com.ebookfrenzy.duvproject.data.remote.apiCall
import com.ebookfrenzy.duvproject.data.remote.dto.HireRequestDto
import com.ebookfrenzy.duvproject.data.remote.dto.ReviewBody
import com.ebookfrenzy.duvproject.data.remote.dto.ReviewDto
import com.google.gson.Gson
import javax.inject.Inject

interface ReviewRepository {
    suspend fun pending(): ApiResult<List<HireRequestDto>>
    suspend fun review(hireRequestId: Long, body: ReviewBody): ApiResult<ReviewDto>
}

class NetworkReviewRepository @Inject constructor(
    private val api: ReviewApi,
    private val gson: Gson,
) : ReviewRepository {
    override suspend fun pending() = apiCall(gson) { api.pending() }
    override suspend fun review(hireRequestId: Long, body: ReviewBody) = apiCall(gson) { api.review(hireRequestId, body) }
}
