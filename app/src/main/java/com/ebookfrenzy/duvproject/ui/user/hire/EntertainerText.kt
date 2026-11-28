package com.ebookfrenzy.duvproject.ui.user.hire

import android.content.Context
import com.ebookfrenzy.duvproject.R
import com.ebookfrenzy.duvproject.data.remote.dto.EntertainerDto
import com.ebookfrenzy.duvproject.ui.entertainer.setup.SetupOptions
import com.ebookfrenzy.duvproject.ui.entertainer.setup.labelFor

/** How an entertainer is described on the results list and their profile. */
object EntertainerText {

    fun type(entertainer: EntertainerDto): String =
        SetupOptions.entertainmentTypes.labelFor(entertainer.entertainerType) ?: entertainer.entertainerType

    /** "DJ · Lagos" (or just the type when the place isn't known). */
    fun typeAndPlace(context: Context, entertainer: EntertainerDto): String {
        val place = entertainer.state?.takeIf { it.isNotBlank() } ?: return type(entertainer)
        return context.getString(R.string.hire_type_place, type(entertainer), place)
    }

    /** "₦100,000 – ₦500,000". */
    fun charges(context: Context, entertainer: EntertainerDto): String {
        val base = entertainer.baseCharge?.toLong() ?: return ""
        val highest = entertainer.highestCharge?.toLong() ?: base
        return if (base == highest) SetupOptions.naira(base)
        else context.getString(R.string.hire_charges, SetupOptions.naira(base), SetupOptions.naira(highest))
    }

    fun rating(context: Context, entertainer: EntertainerDto): String {
        val average = entertainer.averageRating
        return if (average == null || entertainer.reviewCount == 0L) context.getString(R.string.hire_rating_new)
        else context.getString(R.string.hire_rating, average, entertainer.reviewCount.toInt())
    }

    fun availableFor(entertainer: EntertainerDto): String =
        entertainer.availableFor.orEmpty().mapNotNull { SetupOptions.eventTypes.labelFor(it) }.joinToString(", ")
}
