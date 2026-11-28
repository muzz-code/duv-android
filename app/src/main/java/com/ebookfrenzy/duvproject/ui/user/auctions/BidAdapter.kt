package com.ebookfrenzy.duvproject.ui.user.auctions

import android.graphics.Bitmap
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.ebookfrenzy.duvproject.R
import com.ebookfrenzy.duvproject.data.remote.dto.BidDto
import com.ebookfrenzy.duvproject.databinding.ItemBidBinding
import com.ebookfrenzy.duvproject.ui.entertainer.setup.SetupOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Bids, cheapest first. [canChoose] shows Choose on each; [winnerId] marks the chosen bid. [loadPhoto] fetches an
 * entertainer's photo by path and size.
 */
class BidAdapter(
    private val scope: CoroutineScope,
    private val loadPhoto: suspend (path: String, sizePx: Int) -> Bitmap?,
    private val onChoose: (BidDto) -> Unit,
) : ListAdapter<BidDto, BidAdapter.Holder>(Diff) {

    var canChoose = false
        set(value) { field = value; notifyDataSetChanged() }
    var winnerId: Long? = null
        set(value) { field = value; notifyDataSetChanged() }

    class Holder(val binding: ItemBidBinding) : RecyclerView.ViewHolder(binding.root) {
        var photoJob: Job? = null
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemBidBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) = with(holder.binding) {
        val bid = getItem(position)
        val context = root.context
        val name = bid.stageName ?: context.getString(R.string.auction_any_type)
        bidName.text = listOfNotNull(name, AuctionFormat.typeLabel(bid.entertainerType)).joinToString(" · ")
        bidRating.text = bid.averageRating?.let { context.getString(R.string.auction_rating, it, bid.reviewCount.toInt()) }
            ?: context.getString(R.string.auction_no_reviews)
        bidAmount.text = SetupOptions.naira(bid.amount.toLong())
        bidMessage.text = bid.message
        bidMessage.isVisible = !bid.message.isNullOrBlank()
        val winner = bid.id == winnerId
        bidChoose.isVisible = canChoose || winner
        bidChoose.isEnabled = canChoose
        bidChoose.setText(if (winner) R.string.auction_winner else R.string.auction_choose)
        bidChoose.setOnClickListener { onChoose(bid) }

        bidPhoto.setImageResource(R.drawable.img_setup_photo_placeholder)
        holder.photoJob?.cancel()
        val path = bid.photoUrl ?: return@with
        val size = context.resources.getDimensionPixelSize(R.dimen.auction_bid_photo)
        holder.photoJob = scope.launch { loadPhoto(path, size)?.let(bidPhoto::setImageBitmap) }
    }

    private object Diff : DiffUtil.ItemCallback<BidDto>() {
        override fun areItemsTheSame(a: BidDto, b: BidDto) = a.id == b.id
        override fun areContentsTheSame(a: BidDto, b: BidDto) = a == b
    }
}
