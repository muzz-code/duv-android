package com.ebookfrenzy.duvproject.ui.user.publicevents

import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.ebookfrenzy.duvproject.R
import com.ebookfrenzy.duvproject.data.remote.dto.EventDto
import com.ebookfrenzy.duvproject.databinding.ItemPublicEventCardBinding
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Figma "Your Public Events" cards. [showStatus] adds the status chip (the user's own events); [loadPhoto] fetches
 * an event's photo at a given width.
 */
class PublicEventCardAdapter(
    private val scope: CoroutineScope,
    private val showStatus: Boolean,
    private val loadPhoto: suspend (eventId: Long, sizePx: Int) -> Bitmap?,
    private val onOpen: (EventDto) -> Unit,
) : ListAdapter<EventDto, PublicEventCardAdapter.Holder>(Diff) {

    class Holder(val binding: ItemPublicEventCardBinding) : RecyclerView.ViewHolder(binding.root) {
        var photoJob: Job? = null
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemPublicEventCardBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) = with(holder.binding) {
        val event = getItem(position)
        val context = root.context
        publicCardTitle.text = event.title
        publicCardDates.text = PublicEventFormat.dates(event)
        val status = PublicStatus.of(event)
        publicCardStatus.isVisible = showStatus
        publicCardStatus.setText(status.label)
        publicCardStatus.backgroundTintList = ColorStateList.valueOf(
            ContextCompat.getColor(context, when (status) {
                PublicStatus.APPROVED -> R.color.public_chip_approved
                PublicStatus.REJECTED -> R.color.public_chip_rejected
                else -> R.color.public_chip
            }),
        )
        root.contentDescription = context.getString(
            R.string.public_card_description, event.title, PublicEventFormat.dates(event),
            if (showStatus) context.getString(status.label) else event.cityLga,
        )
        root.setOnClickListener { onOpen(event) }

        publicCardPhoto.setImageDrawable(null)
        holder.photoJob?.cancel()
        if (event.photoUrl == null) return@with
        val width = context.resources.displayMetrics.widthPixels / 2
        holder.photoJob = scope.launch { loadPhoto(event.id, width)?.let(publicCardPhoto::setImageBitmap) }
    }

    private object Diff : DiffUtil.ItemCallback<EventDto>() {
        override fun areItemsTheSame(a: EventDto, b: EventDto) = a.id == b.id
        override fun areContentsTheSame(a: EventDto, b: EventDto) = a == b
    }
}
