package com.ebookfrenzy.duvproject.ui.entertainer.work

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
import com.ebookfrenzy.duvproject.databinding.FragmentBookingsBinding
import com.ebookfrenzy.duvproject.ui.common.collectWhenStarted
import com.ebookfrenzy.duvproject.ui.entertainer.gigs.GigCardAdapter
import com.ebookfrenzy.duvproject.ui.entertainer.gigs.GigDetailFragment
import com.ebookfrenzy.duvproject.ui.entertainer.setup.showSnackbar
import com.ebookfrenzy.duvproject.ui.user.myevents.EventMessage
import dagger.hilt.android.AndroidEntryPoint

/** Entertainer "Bookings": upcoming (accepted) and past (done) performances; each opens the request. */
@AndroidEntryPoint
class BookingsFragment : Fragment() {

    private var _binding: FragmentBookingsBinding? = null
    private val binding get() = _binding!!
    private val viewModel: BookingsViewModel by viewModels()
    private lateinit var adapter: GigCardAdapter

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentBookingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        adapter = GigCardAdapter { request ->
            findNavController().navigate(R.id.gigDetailFragment, bundleOf(GigDetailFragment.ARG_REQUEST_ID to request.id))
        }
        with(binding) {
            setupHeader.setupHeaderTitle.setText(R.string.bookings_title)
            setupHeader.setupBack.setOnClickListener { findNavController().navigateUp() }
            bookingsList.layoutManager = LinearLayoutManager(requireContext())
            bookingsList.adapter = adapter
            bookingsRefresh.setColorSchemeResources(R.color.setup_button)
            bookingsRefresh.setOnRefreshListener { viewModel.load() }
            bookingsTabUpcoming.setOnClickListener { showTab(past = false) }
            bookingsTabPast.setOnClickListener { showTab(past = true) }
        }
        collectWhenStarted(viewModel.state) { render() }
        collectWhenStarted(viewModel.messages) { message ->
            when (message) {
                is EventMessage.Res -> requireActivity().showSnackbar(message.text)
                is EventMessage.Text -> requireActivity().showSnackbar(message.text)
            }
        }
        showTab(viewModel.showingPast)
    }

    private fun showTab(past: Boolean) = with(binding) {
        viewModel.showingPast = past
        val selected = ContextCompat.getColor(requireContext(), R.color.setup_title)
        val other = ContextCompat.getColor(requireContext(), R.color.setup_field_hint)
        bookingsTabUpcoming.setTextColor(if (past) other else selected)
        bookingsTabPast.setTextColor(if (past) selected else other)
        bookingsTabUpcoming.isSelected = !past
        bookingsTabPast.isSelected = past
        bookingsIndicatorUpcoming.visibility = if (past) View.INVISIBLE else View.VISIBLE
        bookingsIndicatorPast.visibility = if (past) View.VISIBLE else View.INVISIBLE
        render()
    }

    private fun render() = with(binding) {
        val state = viewModel.state.value
        bookingsRefresh.isRefreshing = state.loading && state.bookings != null
        val split = state.bookings ?: return@with
        val shown = if (viewModel.showingPast) split.past else split.upcoming
        adapter.submitList(shown)
        bookingsContent.isVisible = shown.isNotEmpty()
        bookingsEmpty.isVisible = shown.isEmpty()
        bookingsEmptyText.setText(if (viewModel.showingPast) R.string.bookings_empty_past else R.string.bookings_empty_upcoming)
    }

    override fun onResume() {
        super.onResume()
        viewModel.load()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
