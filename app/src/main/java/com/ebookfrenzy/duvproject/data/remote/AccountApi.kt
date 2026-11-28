package com.ebookfrenzy.duvproject.data.remote

import com.ebookfrenzy.duvproject.data.remote.dto.ChangePasswordBody
import com.ebookfrenzy.duvproject.data.remote.dto.DeleteAccountBody
import com.ebookfrenzy.duvproject.data.remote.dto.InviteBody
import com.ebookfrenzy.duvproject.data.remote.dto.ReferralSummaryDto
import com.ebookfrenzy.duvproject.data.remote.dto.UpdateProfileBody
import com.ebookfrenzy.duvproject.data.remote.dto.UserDto
import okhttp3.MultipartBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Part

/** The signed-in user's own account (UserController, AuthController) and referrals (ReferralController). */
interface AccountApi {

    @GET("api/v1/users/me")
    suspend fun me(): UserDto

    @PATCH("api/v1/users/me")
    suspend fun update(@Body body: UpdateProfileBody): UserDto

    @Multipart
    @POST("api/v1/users/me/photo")
    suspend fun uploadPhoto(@Part file: MultipartBody.Part): UserDto

    @GET("api/v1/users/me/photo")
    suspend fun photo(): ResponseBody

    @POST("api/v1/auth/change-password")
    suspend fun changePassword(@Body body: ChangePasswordBody): Response<Unit>

    /** Settings > Delete my account. 204 when done. */
    @POST("api/v1/users/me/delete")
    suspend fun deleteAccount(@Body body: DeleteAccountBody): Response<Unit>

    @GET("api/v1/referrals/me")
    suspend fun referrals(): ReferralSummaryDto

    @POST("api/v1/referrals")
    suspend fun invite(@Body body: InviteBody): ReferralSummaryDto
}
