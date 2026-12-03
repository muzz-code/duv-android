package com.ebookfrenzy.duvproject.data.repository

import com.ebookfrenzy.duvproject.data.remote.ApiResult
import com.ebookfrenzy.duvproject.data.remote.EntertainerApi
import com.ebookfrenzy.duvproject.data.remote.ReviewApi
import com.ebookfrenzy.duvproject.data.remote.apiCall
import com.ebookfrenzy.duvproject.data.remote.dto.ReviewDto
import com.google.gson.Gson
import javax.inject.Inject

/** The signed-in entertainer's reviews from organisers, newest first. */
interface MyReviewsRepository {
    suspend fun reviews(): ApiResult<List<ReviewDto>>
}

class NetworkMyReviewsRepository @Inject constructor(
    private val entertainers: EntertainerApi,
    private val reviews: ReviewApi,
    private val gson: Gson,
) : MyReviewsRepository {
    /** Reviews are listed by profile id, so look that up first (it's the entertainer's own profile). */
    override suspend fun reviews() = apiCall(gson) { reviews.forEntertainer(entertainers.mine().id).items }
}
