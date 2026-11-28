package com.ebookfrenzy.duvproject.ui.user.myevents

import android.graphics.Rect
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.os.bundleOf
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.ebookfrenzy.duvproject.R
import com.ebookfrenzy.duvproject.databinding.FragmentMyEventsBinding
import com.ebookfrenzy.duvproject.ui.common.collectWhenStarted
import com.ebookfrenzy.duvproject.ui.entertainer.setup.showSnackbar
import com.ebookfrenzy.duvproject.ui.user.hire.HireEntertainersFragment
import dagger.hilt.android.AndroidEntryPoint

/**
 * Figma "User > My Events" (empty), "Upcoming Events" and, with [ARG_PAST], "Past Events": two-column cards, a link to
 * the other list, and + to add an event.
 */
@AndroidEntryPoint
class MyEventsFragment : Fragment() {

    private var _binding: FragmentMyEventsBinding? = null
    private val binding get() = _binding!!
    private val viewModel: MyEventsViewModel by viewModels()
    private val past get() = arguments?.getBoolean(ARG_PAST) == true

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentMyEventsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val adapter = EventCardAdapter(
            showAddEntertainer = !past,
            onOpen = { event ->
                findNavController().navigate(R.id.eventDetailFragment, bundleOf(EventDetailFragment.ARG_EVENT_ID to event.id))
            },
            onAddEntertainer = { event ->
                findNavController().navigate(
                    R.id.hireEntertainersFragment, bundleOf(HireEntertainersFragment.ARG_EVENT_ID to event.id),
                )
            },
        )
        with(binding) {
            setupHeader.setupBack.setOnClickListener { findNavController().navigateUp() }
            eventsList.layoutManager = GridLayoutManager(requireContext(), COLUMNS)
            eventsList.addItemDecoration(GridGap(resources.getDimensionPixelSize(R.dimen.events_card_gap),
                resources.getDimensionPixelSize(R.dimen.events_card_row_gap)))
            eventsList.adapter = adapter
            eventsRefresh.setColorSchemeResources(R.color.setup_button)
            eventsRefresh.setOnRefreshListener { viewModel.load() }
            eventsAdd.isVisible = !past
            eventsAdd.setOnClickListener { findNavController().navigate(R.id.addEventFragment) }
            eventsSwitchList.setText(if (past) R.string.events_view_upcoming else R.string.events_view_past)
            eventsSwitchList.setOnClickListener {
                if (past) findNavController().navigateUp()
                else findNavController().navigate(R.id.myEventsFragment, bundleOf(ARG_PAST to true))
            }
        }

        collectWhenStarted(viewModel.state) { state ->
            binding.eventsRefresh.isRefreshing = state.loading && state.upcoming != null
            val upcoming = state.upcoming ?: return@collectWhenStarted
            val pastEvents = state.past.orEmpty()
            val shown = if (past) pastEvents else upcoming
            adapter.submitList(shown)
            val nothingAtAll = upcoming.isEmpty() && pastEvents.isEmpty()
            binding.setupHeader.setupHeaderTitle.setText(
                when {
                    past -> R.string.events_past
                    nothingAtAll -> R.string.events_my_events
                    else -> R.string.events_upcoming
                },
            )
            binding.eventsEmpty.isVisible = shown.isEmpty()
            binding.eventsEmptyText.setText(if (past) R.string.events_empty_past else R.string.events_empty)
            binding.eventsContent.isVisible = shown.isNotEmpty() || (!past && pastEvents.isNotEmpty())
            // The link only makes sense when the other list has something in it.
            binding.eventsSwitchList.isVisible = if (past) true else pastEvents.isNotEmpty()
        }
        collectWhenStarted(viewModel.messages) { message ->
            when (message) {
                is EventMessage.Res -> requireActivity().showSnackbar(message.text)
                is EventMessage.Text -> requireActivity().showSnackbar(message.text)
            }
        }
        if (savedInstanceState == null) binding.setupHeader.setupHeaderTitle.setText(
            if (past) R.string.events_past else R.string.events_my_events,
        )
    }

    /** Back from a detail or the form: the list may have changed. */
    override fun onResume() {
        super.onResume()
        viewModel.load()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    /** Equal gaps between the two columns and between rows. */
    internal class GridGap(private val column: Int, private val row: Int) : RecyclerView.ItemDecoration() {
        override fun getItemOffsets(out: Rect, view: View, parent: RecyclerView, state: RecyclerView.State) {
            val position = parent.getChildAdapterPosition(view)
            if (position == RecyclerView.NO_POSITION) return
            val col = position % COLUMNS
            out.left = column * col / COLUMNS
            out.right = column - column * (col + 1) / COLUMNS
            if (position >= COLUMNS) out.top = row
        }
    }

    companion object {
        const val ARG_PAST = "past"
        private const val COLUMNS = 2
    }
}
