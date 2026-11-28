package com.ebookfrenzy.duvproject.ui.user.publicevents

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.os.bundleOf
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.GridLayoutManager
import com.ebookfrenzy.duvproject.R
import com.ebookfrenzy.duvproject.databinding.FragmentPublicEventsBinding
import com.ebookfrenzy.duvproject.ui.common.collectWhenStarted
import com.ebookfrenzy.duvproject.ui.entertainer.setup.showSnackbar
import com.ebookfrenzy.duvproject.ui.user.myevents.EventMessage
import com.ebookfrenzy.duvproject.ui.user.myevents.MyEventsFragment
import dagger.hilt.android.AndroidEntryPoint

/**
 * Figma "Your Public Events" with an Upcoming tab: everyone's approved upcoming public events, and the user's own
 * public events with DUV's review status. + opens Add Public Event.
 */
@AndroidEntryPoint
class PublicEventsFragment : Fragment() {

    private var _binding: FragmentPublicEventsBinding? = null
    private val binding get() = _binding!!
    private val viewModel: PublicEventsViewModel by viewModels()
    private lateinit var upcomingAdapter: PublicEventCardAdapter
    private lateinit var mineAdapter: PublicEventCardAdapter

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentPublicEventsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        upcomingAdapter = adapter(mine = false)
        mineAdapter = adapter(mine = true)

        with(binding) {
            setupHeader.setupHeaderTitle.setText(R.string.public_title)
            setupHeader.setupBack.setOnClickListener { findNavController().navigateUp() }
            publicList.layoutManager = GridLayoutManager(requireContext(), 2)
            publicList.addItemDecoration(
                MyEventsFragment.GridGap(
                    resources.getDimensionPixelSize(R.dimen.events_card_gap),
                    resources.getDimensionPixelSize(R.dimen.events_card_row_gap),
                ),
            )
            publicRefresh.setColorSchemeResources(R.color.setup_button)
            publicRefresh.setOnRefreshListener { viewModel.load() }
            publicTabUpcoming.setOnClickListener { showTab(mine = false) }
            publicTabMine.setOnClickListener { showTab(mine = true) }
            publicAdd.setOnClickListener { findNavController().navigate(R.id.addPublicEventFragment) }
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

    /** Cards for one tab; only the user's own events show the review status chip. */
    private fun adapter(mine: Boolean) = PublicEventCardAdapter(
        scope = viewLifecycleOwner.lifecycleScope,
        showStatus = mine,
        loadPhoto = { id, size -> EventPhotos.load(viewModel.repository, id, size) },
        onOpen = { event ->
            findNavController().navigate(
                R.id.publicEventDetailFragment,
                bundleOf(PublicEventDetailFragment.ARG_EVENT_ID to event.id, PublicEventDetailFragment.ARG_MINE to mine),
            )
        },
    )

    private fun showTab(mine: Boolean) = with(binding) {
        viewModel.showingMine = mine
        val context = requireContext()
        val selected = ContextCompat.getColor(context, R.color.setup_title)
        val other = ContextCompat.getColor(context, R.color.setup_field_hint)
        publicTabUpcoming.setTextColor(if (mine) other else selected)
        publicTabMine.setTextColor(if (mine) selected else other)
        publicTabUpcoming.isSelected = !mine
        publicTabMine.isSelected = mine
        publicIndicatorUpcoming.visibility = if (mine) View.INVISIBLE else View.VISIBLE
        publicIndicatorMine.visibility = if (mine) View.VISIBLE else View.INVISIBLE
        render()
    }

    private fun render() = with(binding) {
        val state = viewModel.state.value
        val mine = viewModel.showingMine
        publicRefresh.isRefreshing = state.loading && (state.upcoming != null || state.mine != null)
        val adapter = if (mine) mineAdapter else upcomingAdapter
        if (publicList.adapter !== adapter) publicList.adapter = adapter
        val shown = (if (mine) state.mine else state.upcoming) ?: return@with
        adapter.submitList(shown)
        publicContent.isVisible = shown.isNotEmpty()
        publicEmpty.isVisible = shown.isEmpty()
        publicEmptyText.setText(if (mine) R.string.public_empty_mine else R.string.public_empty_upcoming)
    }

    /** Back from a detail or the form: the lists may have changed. */
    override fun onResume() {
        super.onResume()
        viewModel.load()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
