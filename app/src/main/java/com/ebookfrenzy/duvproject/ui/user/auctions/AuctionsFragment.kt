package com.ebookfrenzy.duvproject.ui.user.auctions

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.os.bundleOf
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.ebookfrenzy.duvproject.R
import com.ebookfrenzy.duvproject.databinding.FragmentAuctionsBinding
import com.ebookfrenzy.duvproject.ui.common.collectWhenStarted
import com.ebookfrenzy.duvproject.ui.entertainer.setup.showSnackbar
import com.ebookfrenzy.duvproject.ui.user.hire.HireEntertainersFragment
import com.ebookfrenzy.duvproject.ui.user.myevents.EventMessage
import dagger.hilt.android.AndroidEntryPoint

/** Figma "User > Auctions": the user's auctions, or the empty state. + opens Hire Entertainers on its Auction tab. */
@AndroidEntryPoint
class AuctionsFragment : Fragment() {

    private var _binding: FragmentAuctionsBinding? = null
    private val binding get() = _binding!!
    private val viewModel: AuctionsViewModel by viewModels()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentAuctionsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val adapter = AuctionCardAdapter { auction ->
            findNavController().navigate(R.id.auctionDetailFragment, bundleOf(AuctionDetailFragment.ARG_AUCTION_ID to auction.id))
        }
        with(binding) {
            setupHeader.setupHeaderTitle.setText(R.string.auctions_title)
            setupHeader.setupBack.setOnClickListener { findNavController().navigateUp() }
            auctionsList.layoutManager = LinearLayoutManager(requireContext())
            auctionsList.adapter = adapter
            auctionsRefresh.setColorSchemeResources(R.color.setup_button)
            auctionsRefresh.setOnRefreshListener { viewModel.load() }
            auctionsAdd.setOnClickListener {
                findNavController().navigate(R.id.hireEntertainersFragment, bundleOf(HireEntertainersFragment.ARG_AUCTION to true))
            }
        }
        collectWhenStarted(viewModel.state) { state ->
            binding.auctionsRefresh.isRefreshing = state.loading && state.auctions != null
            val auctions = state.auctions ?: return@collectWhenStarted
            adapter.submitList(auctions)
            binding.auctionsEmpty.isVisible = auctions.isEmpty()
        }
        collectWhenStarted(viewModel.messages) { message ->
            when (message) {
                is EventMessage.Res -> requireActivity().showSnackbar(message.text)
                is EventMessage.Text -> requireActivity().showSnackbar(message.text)
            }
        }
    }

    /** Back from an auction or the form: the list may have changed. */
    override fun onResume() {
        super.onResume()
        viewModel.load()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
