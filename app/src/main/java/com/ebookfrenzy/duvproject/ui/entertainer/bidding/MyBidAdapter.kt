package com.ebookfrenzy.duvproject.ui.entertainer.bidding

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.ebookfrenzy.duvproject.R
import com.ebookfrenzy.duvproject.data.remote.dto.MyBidDto
import com.ebookfrenzy.duvproject.databinding.ItemMyBidBinding
import com.ebookfrenzy.duvproject.ui.entertainer.setup.SetupOptions
import com.ebookfrenzy.duvproject.ui.user.auctions.AuctionFormat

/** Auctions the entertainer bid on, with how each went. */
class MyBidAdapter(private val onOpen: (MyBidDto) -> Unit) : ListAdapter<MyBidDto, MyBidAdapter.Holder>(Diff) {

    class Holder(val binding: ItemMyBidBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemMyBidBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) = with(holder.binding) {
        val item = getItem(position)
        val context = root.context
        val outcome = BidOutcome.of(item)
        myBidTitle.text = item.auction.event.title
        myBidOutcome.setText(outcome.label)
        myBidOutcome.setTextColor(ContextCompat.getColor(context, when (outcome) {
            BidOutcome.WON -> R.color.auction_open
            BidOutcome.LOST, BidOutcome.CANCELLED -> R.color.auction_cancelled
            BidOutcome.WAITING -> R.color.auction_scheduled
        }))
        myBidEventWhen.text = AuctionFormat.eventWhen(item.auction)
        myBidWindow.text = AuctionFormat.window(item.auction, { res, arg -> context.getString(res, arg) })
        myBidAmount.text = context.getString(R.string.bidding_your_bid, SetupOptions.naira(item.bid.amount.toLong()))
        root.setOnClickListener { onOpen(item) }
    }

    private object Diff : DiffUtil.ItemCallback<MyBidDto>() {
        override fun areItemsTheSame(a: MyBidDto, b: MyBidDto) = a.bid.id == b.bid.id
        override fun areContentsTheSame(a: MyBidDto, b: MyBidDto) = a == b
    }
}
