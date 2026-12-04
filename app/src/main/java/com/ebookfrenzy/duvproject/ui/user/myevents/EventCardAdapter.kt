package com.ebookfrenzy.duvproject.ui.user.myevents

import com.ebookfrenzy.duvproject.ui.common.CardMeta
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.ebookfrenzy.duvproject.R
import com.ebookfrenzy.duvproject.data.remote.dto.EventDto
import com.ebookfrenzy.duvproject.databinding.ItemEventCardBinding

/** Two-column event cards (Figma "Upcoming Events"); [showAddEntertainer] adds the pill on upcoming events. */
class EventCardAdapter(
    private val showAddEntertainer: Boolean,
    private val onOpen: (EventDto) -> Unit,
    private val onAddEntertainer: (EventDto) -> Unit,
    /** Card width for a horizontal row (Home); null fills the grid column. */
    private val fixedWidthPx: Int? = null,
) : ListAdapter<EventDto, EventCardAdapter.Holder>(Diff) {

    class Holder(val binding: ItemEventCardBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val binding = ItemEventCardBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        CardMeta.fit(binding.eventWhere)
        fixedWidthPx?.let { binding.root.layoutParams.width = it }
        return Holder(binding)
    }

    override fun onBindViewHolder(holder: Holder, position: Int) = with(holder.binding) {
        val event = getItem(position)
        val context = root.context
        val type = EventFormat.typeLabel(event)
        val whenText = EventFormat.cardWhen(event) { context.getString(it) }
        val whereText = EventFormat.cardWhere(event)
        eventTitle.text = type
        eventWhen.text = whenText
        eventWhere.text = whereText
        eventAddEntertainer.isVisible = showAddEntertainer
        eventAddEntertainer.setOnClickListener { onAddEntertainer(event) }
        root.setOnClickListener { onOpen(event) }
        root.contentDescription = context.getString(
            R.string.events_card_description, type, whenText.replace('\n', ' '), whereText.replace('\n', ' '),
        )
    }

    private object Diff : DiffUtil.ItemCallback<EventDto>() {
        override fun areItemsTheSame(a: EventDto, b: EventDto) = a.id == b.id
        override fun areContentsTheSame(a: EventDto, b: EventDto) = a == b
    }
}
