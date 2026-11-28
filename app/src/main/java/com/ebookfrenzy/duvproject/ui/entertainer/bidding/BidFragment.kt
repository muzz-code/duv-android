package com.ebookfrenzy.duvproject.ui.entertainer.bidding

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import com.ebookfrenzy.duvproject.R
import com.ebookfrenzy.duvproject.data.remote.dto.AuctionDto
import com.ebookfrenzy.duvproject.data.remote.dto.BidDto
import com.ebookfrenzy.duvproject.databinding.FragmentBidBinding
import com.ebookfrenzy.duvproject.databinding.ItemAuctionRowBinding
import com.ebookfrenzy.duvproject.ui.common.collectWhenStarted
import com.ebookfrenzy.duvproject.ui.common.loadingOverlay
import com.ebookfrenzy.duvproject.ui.entertainer.setup.SetupOptions
import com.ebookfrenzy.duvproject.ui.entertainer.setup.showSnackbar
import com.ebookfrenzy.duvproject.ui.user.auctions.AuctionFormat
import com.ebookfrenzy.duvproject.ui.user.auctions.AuctionStage
import com.ebookfrenzy.duvproject.ui.user.myevents.EventMessage
import dagger.hilt.android.AndroidEntryPoint

/** One auction from the entertainer's side: what the organiser wants, and their bid. */
@AndroidEntryPoint
class BidFragment : Fragment() {

    private var _binding: FragmentBidBinding? = null
    private val binding get() = _binding!!
    private val viewModel: BidViewModel by viewModels()
    private val auctionId get() = requireArguments().getLong(ARG_AUCTION_ID)

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentBidBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val loader = loadingOverlay()
        with(binding) {
            setupHeader.setupHeaderTitle.setText(R.string.bid_title)
            setupHeader.setupBack.setOnClickListener { findNavController().navigateUp() }
            bidSubmit.setOnClickListener {
                viewModel.bid(bidAmount.text.toString().toLongOrNull(), bidMessage.text.toString())
            }
            bidViewRequests.setOnClickListener { findNavController().navigate(R.id.gigRequestsFragment) }
        }
        collectWhenStarted(viewModel.state) { state ->
            loader.setLoading(state.loading)
            state.auction?.let { show(it, state.myBid) }
        }
        collectWhenStarted(viewModel.messages) { message ->
            when (message) {
                is EventMessage.Res -> requireActivity().showSnackbar(message.text)
                is EventMessage.Text -> requireActivity().showSnackbar(message.text)
            }
        }
        if (viewModel.state.value.auction == null) viewModel.load(auctionId)
    }

    private fun show(auction: AuctionDto, myBid: BidDto?) = with(binding) {
        bidContent.isVisible = true
        bidEventTitle.text = auction.event.title
        bidEventWhen.text = AuctionFormat.eventWhen(auction)
        bidRows.removeAllViews()
        AuctionFormat.details(auction, ::getString, format = { res, a, b -> getString(res, a, b) }).forEach { (label, value) ->
            ItemAuctionRowBinding.inflate(layoutInflater, bidRows, true).apply {
                auctionRowLabel.setText(label)
                auctionRowValue.text = value
            }
        }

        val stage = AuctionStage.of(auction)
        val won = myBid != null && myBid.id == auction.winningBidId
        val mine = myBid?.amount?.toLong()?.let(SetupOptions::naira)
        bidStatus.text = when {
            stage == AuctionStage.SCHEDULED -> getString(R.string.bid_none_yet, AuctionFormat.moment(auction.opensAt!!))
            stage == AuctionStage.OPEN && mine != null -> getString(R.string.bid_current, mine)
            stage == AuctionStage.OPEN -> null
            stage == AuctionStage.CANCELLED -> getString(R.string.bid_cancelled)
            myBid == null -> getString(R.string.bid_closed_no_bid)
            won -> getString(R.string.bid_won)
            stage == AuctionStage.AWARDED -> getString(R.string.bid_lost)
            else -> getString(R.string.bid_waiting)
        }
        bidStatus.isVisible = bidStatus.text.isNotEmpty()

        bidForm.isVisible = viewModel.canBid(auction)
        bidSubmit.setText(if (myBid == null) R.string.bid_place else R.string.bid_update)
        if (myBid != null && !viewModel.prefilled) {
            bidAmount.setText(myBid.amount.toLong().toString())
            bidMessage.setText(myBid.message)
            viewModel.prefilled = true
        }
        bidViewRequests.isVisible = won
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        const val ARG_AUCTION_ID = "auctionId"
    }
}
