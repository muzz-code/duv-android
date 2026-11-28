package com.ebookfrenzy.duvproject.ui.user.auctions

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.ebookfrenzy.duvproject.R
import com.ebookfrenzy.duvproject.data.remote.dto.AuctionDto
import com.ebookfrenzy.duvproject.databinding.ItemAuctionCardBinding

/** The user's auctions: event, status, bidding window, bid count and budget. */
class AuctionCardAdapter(private val onOpen: (AuctionDto) -> Unit) :
    ListAdapter<AuctionDto, AuctionCardAdapter.Holder>(Diff) {

    class Holder(val binding: ItemAuctionCardBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemAuctionCardBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) = with(holder.binding) {
        val auction = getItem(position)
        val context = root.context
        val stage = AuctionStage.of(auction)
        auctionTitle.text = auction.event.title
        auctionStatus.setText(stage.label)
        auctionStatus.setTextColor(ContextCompat.getColor(context, AuctionFormat.colour(stage)))
        auctionEventWhen.text = AuctionFormat.eventWhen(auction)
        auctionWindow.text = AuctionFormat.window(auction, { res, arg -> context.getString(res, arg) })
        auctionBids.text = context.resources.getQuantityString(R.plurals.auction_bids, auction.bidCount.toInt(),
            auction.bidCount.toInt())
        val budget = AuctionFormat.budget(auction) { res, a, b -> context.getString(res, a, b) }
        auctionBudget.text = budget
        auctionBudget.isVisible = budget != null
        root.contentDescription = context.getString(R.string.auction_card_description, auction.event.title,
            context.getString(stage.label), auctionBids.text)
        root.setOnClickListener { onOpen(auction) }
    }

    private object Diff : DiffUtil.ItemCallback<AuctionDto>() {
        override fun areItemsTheSame(a: AuctionDto, b: AuctionDto) = a.id == b.id
        override fun areContentsTheSame(a: AuctionDto, b: AuctionDto) = a == b
    }
}
