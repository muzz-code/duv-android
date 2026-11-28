package com.ebookfrenzy.duvproject.ui.user.hire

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
import com.ebookfrenzy.duvproject.R
import com.ebookfrenzy.duvproject.data.remote.dto.EventDto
import com.ebookfrenzy.duvproject.databinding.FragmentHireEntertainersBinding
import com.ebookfrenzy.duvproject.ui.common.collectWhenStarted
import com.ebookfrenzy.duvproject.ui.entertainer.setup.NigeriaLocations
import com.ebookfrenzy.duvproject.ui.entertainer.setup.SetupOptions
import com.ebookfrenzy.duvproject.ui.entertainer.setup.labels
import com.ebookfrenzy.duvproject.ui.entertainer.setup.pickOneOf
import com.ebookfrenzy.duvproject.ui.entertainer.setup.requireFilled
import com.ebookfrenzy.duvproject.ui.entertainer.setup.showSnackbar
import com.ebookfrenzy.duvproject.ui.entertainer.setup.valueFor
import com.ebookfrenzy.duvproject.ui.user.myevents.EventFormat
import com.ebookfrenzy.duvproject.ui.user.myevents.EventMessage
import dagger.hilt.android.AndroidEntryPoint

/**
 * Figma "User > Hire Entertainers": "DUV Live" with Auction and Recommended tabs. Recommended picks the event, the
 * entertainer type, a budget range and (optionally) a state, then lists matching entertainers.
 * Opened from an event's "Add Entertainer" pill ([ARG_EVENT_ID] preselects it) or from the drawer.
 */
@AndroidEntryPoint
class HireEntertainersFragment : Fragment() {

    private var _binding: FragmentHireEntertainersBinding? = null
    private val binding get() = _binding!!
    private val viewModel: HireFormViewModel by viewModels()
    private var chosenEvent: EventDto? = null

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentHireEntertainersBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val context = requireContext()
        val typeLabels = listOf(getString(R.string.hire_any_type)) + SetupOptions.entertainmentTypes.labels
        with(binding) {
            setupHeader.setupHeaderTitle.setText(R.string.hire_title)
            setupHeader.setupBack.setOnClickListener { findNavController().navigateUp() }
            hireTabAuction.setOnClickListener { showTab(auction = true) }
            hireTabRecommended.setOnClickListener { showTab(auction = false) }
            // Recommended is the tab that works today; auctions come in a later update.
            showTab(auction = false)

            hireEvent.pickOneOf(onPicked = { label ->
                chosenEvent = viewModel.upcomingEvents.value?.firstOrNull { eventLabel(it) == label }
            }) {
                val events = viewModel.upcomingEvents.value ?: return@pickOneOf null
                if (events.isEmpty()) {
                    requireActivity().showSnackbar(R.string.hire_no_events)
                    findNavController().navigate(R.id.addEventFragment)
                    null
                } else {
                    events.map(::eventLabel)
                }
            }
            hireType.pickOneOf(typeLabels)
            hireLowest.pickOneOf(SetupOptions.chargeLabels)
            hireHighest.pickOneOf(SetupOptions.chargeLabels)
            hireLocation.pickOneOf(onPicked = {}) { listOf(getString(R.string.hire_any_location)) + NigeriaLocations.states(context) }

            hireRecommend.setOnClickListener {
                if (!requireFilled(hireEvent, hireType)) return@setOnClickListener
                val event = chosenEvent ?: return@setOnClickListener
                val lowest = SetupOptions.chargeFrom(hireLowest.text.toString())
                val highest = SetupOptions.chargeFrom(hireHighest.text.toString())
                viewModel.validate(lowest, highest)?.let { return@setOnClickListener requireActivity().showSnackbar(it) }
                val location = hireLocation.text.toString().takeUnless { it.isBlank() || it == getString(R.string.hire_any_location) }
                findNavController().navigate(
                    R.id.hireResultsFragment,
                    bundleOf(
                        HireResultsFragment.ARG_EVENT_ID to event.id,
                        HireResultsFragment.ARG_TYPE to SetupOptions.entertainmentTypes.valueFor(hireType.text.toString()),
                        HireResultsFragment.ARG_STATE to location,
                        HireResultsFragment.ARG_MIN to (lowest ?: -1L),
                        HireResultsFragment.ARG_MAX to (highest ?: -1L),
                    ),
                )
            }
        }

        collectWhenStarted(viewModel.upcomingEvents) { events ->
            events ?: return@collectWhenStarted
            val wanted = arguments?.getLong(ARG_EVENT_ID, NO_EVENT) ?: NO_EVENT
            val keep = chosenEvent?.id ?: wanted
            chosenEvent = events.firstOrNull { it.id == keep } ?: events.singleOrNull()
            chosenEvent?.let { binding.hireEvent.setText(eventLabel(it)) }
        }
        collectWhenStarted(viewModel.messages) { message ->
            when (message) {
                is EventMessage.Res -> requireActivity().showSnackbar(message.text)
                is EventMessage.Text -> requireActivity().showSnackbar(message.text)
            }
        }
    }

    /** Back from adding an event: it may now be in the list. */
    override fun onResume() {
        super.onResume()
        viewModel.load()
    }

    private fun showTab(auction: Boolean) = with(binding) {
        val context = requireContext()
        val selected = ContextCompat.getColor(context, R.color.setup_title)
        val other = ContextCompat.getColor(context, R.color.setup_field_hint)
        hireTabAuction.setTextColor(if (auction) selected else other)
        hireTabRecommended.setTextColor(if (auction) other else selected)
        hireTabAuction.isSelected = auction
        hireTabRecommended.isSelected = !auction
        hireIndicatorAuction.visibility = if (auction) View.VISIBLE else View.INVISIBLE
        hireIndicatorRecommended.visibility = if (auction) View.INVISIBLE else View.VISIBLE
        hireIntro.setText(if (auction) R.string.hire_auction_intro else R.string.hire_recommended_intro)
        hireAuctionNote.isVisible = auction
        hireRecommendedForm.isVisible = !auction
    }

    private fun eventLabel(event: EventDto): String =
        "${EventFormat.typeLabel(event)} · ${EventFormat.detailDate(event).replace('\n', ' ')}"

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        const val ARG_EVENT_ID = "eventId"
        private const val NO_EVENT = -1L
    }
}
