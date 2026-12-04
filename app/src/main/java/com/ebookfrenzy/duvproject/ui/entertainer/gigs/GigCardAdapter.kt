package com.ebookfrenzy.duvproject.ui.entertainer.gigs

import com.ebookfrenzy.duvproject.ui.common.CardMeta
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.ebookfrenzy.duvproject.R
import com.ebookfrenzy.duvproject.data.remote.dto.HireRequestDto
import com.ebookfrenzy.duvproject.databinding.ItemGigCardBinding
import com.ebookfrenzy.duvproject.ui.user.requests.RequestText

/** Requests an entertainer received (and, on Bookings, their accepted ones). */
class GigCardAdapter(private val onOpen: (HireRequestDto) -> Unit) :
    ListAdapter<HireRequestDto, GigCardAdapter.Holder>(Diff) {

    class Holder(val binding: ItemGigCardBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemGigCardBinding.inflate(LayoutInflater.from(parent.context), parent, false).also { CardMeta.fit(it.gigWhere) })

    override fun onBindViewHolder(holder: Holder, position: Int) = with(holder.binding) {
        val request = getItem(position)
        val context = root.context
        gigTitle.text = request.event.title
        gigStatus.setText(RequestText.statusLabel(request.status))
        gigStatus.setTextColor(ContextCompat.getColor(context, RequestText.statusColor(request.status)))
        gigClient.text = context.getString(R.string.gig_from, request.client?.name.orEmpty())
        gigPrice.text = RequestText.price(request)
        gigWhen.text = RequestText.cardWhen(context, request)
        gigWhere.text = RequestText.cardWhere(request)
        root.contentDescription = context.getString(R.string.gig_card_description, request.event.title.orEmpty(),
            context.getString(RequestText.statusLabel(request.status)), gigClient.text, gigPrice.text)
        root.setOnClickListener { onOpen(request) }
    }

    private object Diff : DiffUtil.ItemCallback<HireRequestDto>() {
        override fun areItemsTheSame(a: HireRequestDto, b: HireRequestDto) = a.id == b.id
        override fun areContentsTheSame(a: HireRequestDto, b: HireRequestDto) = a == b
    }
}
