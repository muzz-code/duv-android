package com.ebookfrenzy.duvproject.data.repository

import com.ebookfrenzy.duvproject.data.local.TokenStore
import com.ebookfrenzy.duvproject.data.remote.AccountApi
import com.ebookfrenzy.duvproject.data.remote.ApiResult
import com.ebookfrenzy.duvproject.data.remote.apiCall
import com.ebookfrenzy.duvproject.data.remote.dto.ChangePasswordBody
import com.ebookfrenzy.duvproject.data.remote.dto.InviteBody
import com.ebookfrenzy.duvproject.data.remote.dto.ReferralSummaryDto
import com.ebookfrenzy.duvproject.data.remote.dto.UpdateProfileBody
import com.ebookfrenzy.duvproject.data.remote.dto.UserDto
import com.ebookfrenzy.duvproject.data.remote.requireSuccess
import com.google.gson.Gson
import javax.inject.Inject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody

/** Edit Profile, Change Password and Invite Friends. */
interface AccountRepository {
    suspend fun me(): ApiResult<UserDto>
    suspend fun update(body: UpdateProfileBody): ApiResult<UserDto>
    suspend fun uploadPhoto(jpeg: ByteArray): ApiResult<UserDto>
    suspend fun photo(): ApiResult<ByteArray>
    suspend fun changePassword(oldPassword: String, newPassword: String): ApiResult<Unit>
    suspend fun referrals(): ApiResult<ReferralSummaryDto>
    suspend fun invite(email: String, recommendAs: String): ApiResult<ReferralSummaryDto>
}

class NetworkAccountRepository @Inject constructor(
    private val api: AccountApi,
    private val tokens: TokenStore,
    private val gson: Gson,
) : AccountRepository {

    override suspend fun me() = apiCall(gson) { api.me() }

    /** Also updates the stored first name, so the "Hello, …" greeting follows. */
    override suspend fun update(body: UpdateProfileBody) =
        apiCall(gson) { api.update(body).also { tokens.saveName(it.firstName, it.lastName) } }

    override suspend fun uploadPhoto(jpeg: ByteArray) = apiCall(gson) {
        api.uploadPhoto(MultipartBody.Part.createFormData("file", "me.jpg", jpeg.toRequestBody("image/jpeg".toMediaType())))
    }

    override suspend fun photo() = apiCall(gson) { api.photo().use { it.bytes() } }

    override suspend fun changePassword(oldPassword: String, newPassword: String) =
        apiCall(gson) { api.changePassword(ChangePasswordBody(oldPassword, newPassword)).requireSuccess() }

    override suspend fun referrals() = apiCall(gson) { api.referrals() }

    override suspend fun invite(email: String, recommendAs: String) =
        apiCall(gson) { api.invite(InviteBody(email.trim(), recommendAs)) }
}
