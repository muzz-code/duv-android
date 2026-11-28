package com.ebookfrenzy.duvproject.ui.entertainer.bidding

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.os.bundleOf
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.ebookfrenzy.duvproject.R
import com.ebookfrenzy.duvproject.databinding.FragmentBiddingBinding
import com.ebookfrenzy.duvproject.ui.common.collectWhenStarted
import com.ebookfrenzy.duvproject.ui.entertainer.setup.showSnackbar
import com.ebookfrenzy.duvproject.ui.user.auctions.AuctionCardAdapter
import com.ebookfrenzy.duvproject.ui.user.myevents.EventMessage
import dagger.hilt.android.AndroidEntryPoint

/** Entertainer "Auctions": Open (auctions they can bid on) and My Bids (how their bids went). */
@AndroidEntryPoint
class BiddingFragment : Fragment() {

    private var _binding: FragmentBiddingBinding? = null
    private val binding get() = _binding!!
    private val viewModel: BiddingListViewModel by viewModels()
    private lateinit var openAdapter: AuctionCardAdapter
    private lateinit var mineAdapter: MyBidAdapter

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentBiddingBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val open = { id: Long -> findNavController().navigate(R.id.bidFragment, bundleOf(BidFragment.ARG_AUCTION_ID to id)) }
        openAdapter = AuctionCardAdapter { open(it.id) }
        mineAdapter = MyBidAdapter { open(it.auction.id) }
        with(binding) {
            setupHeader.setupHeaderTitle.setText(R.string.bidding_title)
            setupHeader.setupBack.setOnClickListener { findNavController().navigateUp() }
            biddingList.layoutManager = LinearLayoutManager(requireContext())
            biddingRefresh.setColorSchemeResources(R.color.setup_button)
            biddingRefresh.setOnRefreshListener { viewModel.load() }
            biddingTabOpen.setOnClickListener { showTab(mine = false) }
            biddingTabMine.setOnClickListener { showTab(mine = true) }
        }
        collectWhenStarted(viewModel.state) { render() }
        collectWhenStarted(viewModel.messages) { message ->
            when (message) {
                is EventMessage.Res -> requireActivity().showSnackbar(message.text)
                is EventMessage.Text -> requireActivity().showSnackbar(message.text)
            }
        }
        showTab(viewModel.showingMine)
    }

    private fun showTab(mine: Boolean) = with(binding) {
        viewModel.showingMine = mine
        val selected = ContextCompat.getColor(requireContext(), R.color.setup_title)
        val other = ContextCompat.getColor(requireContext(), R.color.setup_field_hint)
        biddingTabOpen.setTextColor(if (mine) other else selected)
        biddingTabMine.setTextColor(if (mine) selected else other)
        biddingTabOpen.isSelected = !mine
        biddingTabMine.isSelected = mine
        biddingIndicatorOpen.visibility = if (mine) View.INVISIBLE else View.VISIBLE
        biddingIndicatorMine.visibility = if (mine) View.VISIBLE else View.INVISIBLE
        biddingList.adapter = if (mine) mineAdapter else openAdapter
        render()
    }

    private fun render() = with(binding) {
        val state = viewModel.state.value
        val mine = viewModel.showingMine
        biddingRefresh.isRefreshing = state.loading && (state.open != null || state.myBids != null)
        if (state.notApproved) {
            biddingContent.isVisible = false
            biddingEmpty.isVisible = true
            biddingEmptyText.setText(R.string.bidding_not_approved)
            return@with
        }
        val count = if (mine) state.myBids?.also(mineAdapter::submitList)?.size
        else state.open?.also(openAdapter::submitList)?.size
        count ?: return@with
        biddingContent.isVisible = count > 0
        biddingEmpty.isVisible = count == 0
        biddingEmptyText.setText(if (mine) R.string.bidding_empty_mine else R.string.bidding_empty_open)
    }

    /** Back from an auction: a bid may have changed. */
    override fun onResume() {
        super.onResume()
        viewModel.load()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
