package com.ebookfrenzy.duvproject.ui.common

import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Event, request and booking cards show the date and time on the left and the place on the right (Figma). With the
 * phone's text size turned up, the date takes almost the whole card and the place gets broken mid-word
 * ("Ikej / a,…"), so then the place goes under the date instead.
 */
object CardMeta {
    /** Text sizes above this (Android's "Large" is 1.15) stack the place under the date. */
    private const val STACK_ABOVE_FONT_SCALE = 1.1f

    fun fit(where: TextView) {
        val row = where.parent as? LinearLayout ?: return
        val stacked = where.resources.configuration.fontScale > STACK_ABOVE_FONT_SCALE
        row.orientation = if (stacked) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL
        val params = where.layoutParams as LinearLayout.LayoutParams
        if (stacked) {
            params.width = LinearLayout.LayoutParams.MATCH_PARENT
            params.weight = 0f
            params.marginStart = 0
            where.gravity = Gravity.START
        }
        where.layoutParams = params
    }
}
