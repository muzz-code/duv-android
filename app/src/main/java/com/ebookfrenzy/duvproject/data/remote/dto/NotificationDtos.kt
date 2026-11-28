package com.ebookfrenzy.duvproject.data.remote.dto

/**
 * An in-app notification (backend NotificationResponse). [referenceType] / [referenceId] say what it's about:
 * "HIRE_REQUEST", "PAYMENT" or "ENTERTAINER_PROFILE".
 */
data class NotificationDto(
    val id: Long,
    val type: String,
    val title: String,
    val body: String?,
    val referenceType: String?,
    val referenceId: Long?,
    val read: Boolean,
    val createdAt: String,
)

data class UnreadCountDto(val unread: Long)
