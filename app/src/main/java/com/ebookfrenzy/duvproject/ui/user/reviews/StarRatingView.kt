package com.ebookfrenzy.duvproject.ui.user.reviews

import android.content.Context
import android.util.AttributeSet
import android.view.Gravity
import android.widget.ImageButton
import android.widget.LinearLayout
import com.ebookfrenzy.duvproject.R

/**
 * Five tappable stars (Figma "Review Entertainer"). Each star is its own 40dp tap target and is announced by
 * screen readers ("Rate Professionalism 3 of 5"). [rating] is 0 until the user picks.
 */
class StarRatingView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) :
    LinearLayout(context, attrs) {

    /** What's being rated, for screen readers. */
    var label: String = ""
        set(value) {
            field = value
            render()
        }

    var rating: Int = 0
        set(value) {
            field = value.coerceIn(0, STARS)
            render()
            onChange?.invoke(field)
        }

    var onChange: ((Int) -> Unit)? = null

    private val stars = (1..STARS).map { index ->
        ImageButton(context).apply {
            val touch = resources.getDimensionPixelSize(R.dimen.review_star_touch)
            layoutParams = LayoutParams(touch, touch)
            background = null
            scaleType = android.widget.ImageView.ScaleType.CENTER_INSIDE
            val pad = (touch - resources.getDimensionPixelSize(R.dimen.review_star_size)) / 2
            setPadding(pad, pad, pad, pad)
            setOnClickListener { rating = index }
        }
    }

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        stars.forEach(::addView)
        render()
    }

    private fun render() {
        stars.forEachIndexed { i, star ->
            star.setImageResource(if (i < rating) R.drawable.ic_star_filled else R.drawable.ic_star_outline)
            star.contentDescription = context.getString(R.string.review_star_set, label, i + 1)
        }
        contentDescription = context.getString(R.string.review_star_description, label, rating)
    }

    private companion object {
        const val STARS = 5
    }
}
