package com.ebookfrenzy.duvproject.ui.user.auctions

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AlertDialog
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.ebookfrenzy.duvproject.R
import com.ebookfrenzy.duvproject.data.remote.dto.AuctionDto
import com.ebookfrenzy.duvproject.data.remote.dto.BidDto
import com.ebookfrenzy.duvproject.databinding.FragmentAuctionDetailBinding
import com.ebookfrenzy.duvproject.databinding.ItemAuctionRowBinding
import com.ebookfrenzy.duvproject.ui.common.collectWhenStarted
import com.ebookfrenzy.duvproject.ui.common.loadingOverlay
import com.ebookfrenzy.duvproject.ui.entertainer.setup.SetupOptions
import com.ebookfrenzy.duvproject.ui.entertainer.setup.showSnackbar
import com.ebookfrenzy.duvproject.ui.user.hire.EntertainerPhotos
import com.ebookfrenzy.duvproject.ui.user.myevents.EventMessage
import dagger.hilt.android.AndroidEntryPoint

/** One auction: the event, what was asked for, and the bids (cheapest first) to choose from. */
@AndroidEntryPoint
class AuctionDetailFragment : Fragment() {

    private var _binding: FragmentAuctionDetailBinding? = null
    private val binding get() = _binding!!
    private val viewModel: AuctionDetailViewModel by viewModels()
    private val auctionId get() = requireArguments().getLong(ARG_AUCTION_ID)
    private lateinit var bids: BidAdapter

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentAuctionDetailBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val loader = loadingOverlay()
        bids = BidAdapter(
            scope = viewLifecycleOwner.lifecycleScope,
            loadPhoto = { path, size -> EntertainerPhotos.load(viewModel.hire, path, size) },
            onChoose = ::confirmChoice,
        )
        with(binding) {
            setupHeader.setupHeaderTitle.setText(R.string.auction_detail_title)
            setupHeader.setupBack.setOnClickListener { findNavController().navigateUp() }
            auctionBids.layoutManager = LinearLayoutManager(requireContext())
            auctionBids.adapter = bids
            auctionRefresh.setColorSchemeResources(R.color.setup_button)
            auctionRefresh.setOnRefreshListener { viewModel.load(auctionId) }
            auctionViewRequests.setOnClickListener { findNavController().navigate(R.id.requestsFragment) }
            auctionCancel.setOnClickListener {
                AlertDialog.Builder(requireContext())
                    .setMessage(R.string.auction_cancel_confirm)
                    .setPositiveButton(R.string.auction_cancel_yes) { _, _ -> viewModel.cancel() }
                    .setNegativeButton(R.string.auction_cancel_no, null)
                    .show()
            }
        }
        collectWhenStarted(viewModel.state) { state ->
            binding.auctionRefresh.isRefreshing = state.loading && state.auction != null
            loader.setLoading(state.loading && state.auction == null)
            state.auction?.let { show(it, state.bids) }
        }
        collectWhenStarted(viewModel.messages) { message ->
            when (message) {
                is EventMessage.Res -> requireActivity().showSnackbar(message.text)
                is EventMessage.Text -> requireActivity().showSnackbar(message.text)
            }
        }
        viewModel.load(auctionId)
    }

    private fun show(auction: AuctionDto, bidList: List<BidDto>) = with(binding) {
        auctionContent.isVisible = true
        val stage = AuctionStage.of(auction)
        auctionEventTitle.text = auction.event.title
        auctionEventWhen.text = AuctionFormat.eventWhen(auction)

        auctionRows.removeAllViews()
        fun row(label: Int, value: String?) {
            if (value.isNullOrBlank()) return
            ItemAuctionRowBinding.inflate(layoutInflater, auctionRows, true).apply {
                auctionRowLabel.setText(label)
                auctionRowValue.text = value
            }
        }
        row(R.string.auction_label_status, getString(stage.label))
        row(R.string.auction_label_window, getString(R.string.auction_window,
            auction.opensAt?.let(AuctionFormat::moment) ?: getString(R.string.auction_now),
            AuctionFormat.moment(auction.closesAt)))
        row(R.string.auction_label_budget, AuctionFormat.budget(auction) { res, a, b -> getString(res, a, b) })
        row(R.string.auction_label_type, AuctionFormat.typeLabel(auction.entertainerType) ?: getString(R.string.auction_any_type))
        row(R.string.auction_label_place, auction.placeOfEvent)
        row(R.string.auction_label_audience, auction.audienceSize)
        row(R.string.auction_label_age, auction.ageGroup)
        row(R.string.auction_label_genre, auction.preferredGenre)
        row(R.string.auction_label_language, auction.preferredLanguage)

        auctionBidsHeading.text = getString(R.string.auction_bids_heading, bidList.size)
        bids.submitList(bidList)
        bids.canChoose = viewModel.canChoose(auction)
        bids.winnerId = auction.winningBidId
        auctionBidsEmpty.isVisible = bidList.isEmpty()
        auctionBidsEmpty.setText(if (stage == AuctionStage.SCHEDULED) R.string.auction_bids_waiting else R.string.auction_bids_empty)
        auctionViewRequests.isVisible = stage == AuctionStage.AWARDED
        auctionCancel.isVisible = stage in setOf(AuctionStage.SCHEDULED, AuctionStage.OPEN, AuctionStage.CLOSED)
    }

    private fun confirmChoice(bid: BidDto) {
        val auction = viewModel.state.value.auction ?: return
        AlertDialog.Builder(requireContext())
            .setMessage(getString(R.string.auction_choose_confirm, bid.stageName ?: getString(R.string.auction_any_type),
                auction.event.title, SetupOptions.naira(bid.amount.toLong())))
            .setPositiveButton(R.string.auction_choose_yes) { _, _ -> viewModel.award(bid) }
            .setNegativeButton(R.string.auction_cancel_no, null)
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        const val ARG_AUCTION_ID = "auctionId"
    }
}
