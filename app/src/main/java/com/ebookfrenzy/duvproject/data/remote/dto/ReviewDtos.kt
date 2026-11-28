package com.ebookfrenzy.duvproject.data.remote.dto

/** Figma "Review Entertainer": four 1–5 ratings and an optional comment. */
data class ReviewBody(
    val professionalism: Int,
    val accommodating: Int,
    val overallTalent: Int,
    val recommend: Int,
    val comment: String?,
)

/**
 * A saved review; [rating] is the overall score (the rounded average of the four). The categories are null for
 * reviews written before Figma's four categories.
 */
data class ReviewDto(
    val id: Long,
    val rating: Int,
    val comment: String?,
    val reviewerName: String?,
    val createdAt: String?,
    val professionalism: Int? = null,
    val accommodating: Int? = null,
    val overallTalent: Int? = null,
    val recommend: Int? = null,
)
