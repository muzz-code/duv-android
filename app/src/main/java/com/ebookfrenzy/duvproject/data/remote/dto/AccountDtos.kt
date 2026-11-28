package com.ebookfrenzy.duvproject.data.remote.dto

/** PATCH /users/me: null fields are left unchanged; an empty alternatePhone removes it. */
data class UpdateProfileBody(
    val firstName: String?,
    val lastName: String?,
    val phone: String?,
    val alternatePhone: String?,
)

data class ChangePasswordBody(val oldPassword: String, val newPassword: String)

/** "Recommend a Friend": [recommendAs] is USER or ENTERTAINER. */
data class InviteBody(val email: String, val recommendAs: String)

/** The user's referral code and the friends they've invited. */
data class ReferralSummaryDto(
    val referralCode: String,
    val invitesSent: Int,
    val friendsJoined: Int,
)

/** "Delete my account" confirmation: the account's password. */
data class DeleteAccountBody(val password: String)
