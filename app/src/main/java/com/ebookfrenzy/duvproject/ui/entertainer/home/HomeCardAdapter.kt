package com.ebookfrenzy.duvproject.ui.entertainer.home

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.ebookfrenzy.duvproject.R
import com.ebookfrenzy.duvproject.databinding.ItemHomeCardBinding

/** The swipeable Events / Auction / Requests cards (Figma "Entertainer > Dashboard"). */
class HomeCardAdapter(private val onOpen: (Card) -> Unit) : RecyclerView.Adapter<HomeCardAdapter.Holder>() {

    enum class Card(
        @StringRes val title: Int,
        @StringRes val label: Int,
        @ColorRes val color: Int,
        @DrawableRes val icon: Int,
        @ColorRes val iconTint: Int?,
    ) {
        EVENTS(R.string.home_card_events, R.string.home_card_events_label, R.color.home_card_events,
            R.drawable.ic_home_panel_calendar, null),
        AUCTION(R.string.home_card_auction, R.string.home_card_auction_label, R.color.home_card_auction,
            R.drawable.ic_home_card_auction, null),
        REQUESTS(R.string.home_card_requests, R.string.home_card_requests_label, R.color.home_card_requests,
            R.drawable.ic_drawer_requests, R.color.white),
    }

    /** Counts per card; null shows a dash until it has loaded. */
    var counts: Map<Card, Int?> = emptyMap()
        set(value) {
            field = value
            notifyItemRangeChanged(0, itemCount)
        }

    class Holder(val binding: ItemHomeCardBinding) : RecyclerView.ViewHolder(binding.root)

    override fun getItemCount() = Card.entries.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemHomeCardBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) = with(holder.binding) {
        val card = Card.entries[position]
        val context = root.context
        val count = counts[card]?.toString() ?: "–"
        homeCard.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(context, card.color))
        homeCardTitle.setText(card.title)
        homeCardCount.text = count
        homeCardLabel.setText(card.label)
        homeCardIcon.setImageResource(card.icon)
        homeCardIcon.imageTintList = card.iconTint?.let { ColorStateList.valueOf(ContextCompat.getColor(context, it)) }
        homeCard.contentDescription = context.getString(
            R.string.home_card_description, context.getString(card.title), count, context.getString(card.label),
        )
        homeCard.setOnClickListener { onOpen(card) }
    }
}
