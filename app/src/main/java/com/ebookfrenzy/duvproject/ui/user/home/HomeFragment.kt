package com.ebookfrenzy.duvproject.ui.user.home

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import androidx.core.os.bundleOf
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.ebookfrenzy.duvproject.R
import com.ebookfrenzy.duvproject.databinding.FragmentHomeBinding
import com.ebookfrenzy.duvproject.ui.common.collectWhenStarted
import com.ebookfrenzy.duvproject.ui.entertainer.setup.showSnackbar
import com.ebookfrenzy.duvproject.ui.user.account.InviteViewModel
import com.ebookfrenzy.duvproject.ui.user.hire.EntertainerPhotos
import com.ebookfrenzy.duvproject.ui.user.hire.HireEntertainersFragment
import com.ebookfrenzy.duvproject.ui.user.myevents.EventCardAdapter
import com.ebookfrenzy.duvproject.ui.user.myevents.EventDetailFragment
import com.ebookfrenzy.duvproject.ui.user.myevents.EventMessage
import com.ebookfrenzy.duvproject.ui.user.requests.RequestCardAdapter
import com.ebookfrenzy.duvproject.ui.user.requests.RequestDetailFragment
import dagger.hilt.android.AndroidEntryPoint

/**
 * Figma "User > Dashboard": a row of upcoming events and a row of requests (or "You have no Upcoming Events" /
 * "No Request Found."), then Recommend a Friend. + adds an event.
 */
@AndroidEntryPoint
class HomeFragment : Fragment() {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!
    private val viewModel: HomeViewModel by viewModels()
    private val invite: InviteViewModel by viewModels()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val nav = findNavController()
        val gap = resources.getDimensionPixelSize(R.dimen.home_row_gap)
        val events = EventCardAdapter(
            showAddEntertainer = true,
            onOpen = { nav.navigate(R.id.eventDetailFragment, bundleOf(EventDetailFragment.ARG_EVENT_ID to it.id)) },
            onAddEntertainer = {
                nav.navigate(R.id.hireEntertainersFragment, bundleOf(HireEntertainersFragment.ARG_EVENT_ID to it.id))
            },
            fixedWidthPx = resources.getDimensionPixelSize(R.dimen.home_event_card_width),
        )
        val requests = RequestCardAdapter(
            scope = viewLifecycleOwner.lifecycleScope,
            loadPhoto = { path, size -> EntertainerPhotos.load(viewModel.hire, path, size) },
            onOpen = { nav.navigate(R.id.requestDetailFragment, bundleOf(RequestDetailFragment.ARG_REQUEST_ID to it.id)) },
            fixedWidthPx = resources.getDimensionPixelSize(R.dimen.home_request_card_width),
        )
        with(binding) {
            homeEvents.setUpRow(events, gap)
            homeRequests.setUpRow(requests, gap)
            homeEventsAll.setOnClickListener { nav.navigate(R.id.myEventsFragment) }
            homeRequestsAll.setOnClickListener { nav.navigate(R.id.requestsFragment) }
            plusFab.setOnClickListener { nav.navigate(R.id.addEventFragment) }
            homeRefresh.setColorSchemeResources(R.color.setup_button)
            homeRefresh.setOnRefreshListener { viewModel.load() }
            ArrayAdapter.createFromResource(requireContext(), R.array.recommendation_array, android.R.layout.simple_spinner_item)
                .also { it.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }
                .let { recomendationSpinner.adapter = it }
            homeRecommendSend.setOnClickListener {
                // Spinner items: 0 is the "Select Relationship" prompt, then event organiser, then entertainer.
                val choice = when (recomendationSpinner.selectedItemPosition) {
                    1 -> "USER"
                    2 -> "ENTERTAINER"
                    else -> null
                }
                invite.invite(textInputLayout.text.toString(), choice)
            }
        }
        collectWhenStarted(invite.sending) { binding.homeRecommendSend.isEnabled = !it }
        collectWhenStarted(invite.sent) { email ->
            requireActivity().showSnackbar(getString(R.string.invite_sent, email))
            binding.textInputLayout.text = null
            binding.recomendationSpinner.setSelection(0)
        }
        collectWhenStarted(invite.messages) { message ->
            when (message) {
                is EventMessage.Res -> requireActivity().showSnackbar(message.text)
                is EventMessage.Text -> requireActivity().showSnackbar(message.text)
            }
        }
        collectWhenStarted(viewModel.state) { state ->
            binding.homeRefresh.isRefreshing = state.loading && state.upcoming != null
            state.upcoming?.let {
                events.submitList(it)
                binding.homeEvents.isVisible = it.isNotEmpty()
                binding.homeEventsEmpty.isVisible = it.isEmpty()
                binding.homeEventsAll.isVisible = it.isNotEmpty()
            }
            state.requests?.let {
                requests.submitList(it)
                binding.homeRequests.isVisible = it.isNotEmpty()
                binding.homeRequestsEmpty.isVisible = it.isEmpty()
                binding.homeRequestsAll.isVisible = it.isNotEmpty()
            }
        }
        collectWhenStarted(viewModel.messages) { message ->
            when (message) {
                is EventMessage.Res -> requireActivity().showSnackbar(message.text)
                is EventMessage.Text -> requireActivity().showSnackbar(message.text)
            }
        }
    }

    /** Back from another screen: events or requests may have changed. */
    override fun onResume() {
        super.onResume()
        viewModel.load()
    }

    private fun RecyclerView.setUpRow(adapter: RecyclerView.Adapter<*>, gap: Int) {
        layoutManager = LinearLayoutManager(context, LinearLayoutManager.HORIZONTAL, false)
        this.adapter = adapter
        addItemDecoration(object : RecyclerView.ItemDecoration() {
            override fun getItemOffsets(out: android.graphics.Rect, view: View, parent: RecyclerView, state: RecyclerView.State) {
                if (parent.getChildAdapterPosition(view) > 0) out.left = gap
            }
        })
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
