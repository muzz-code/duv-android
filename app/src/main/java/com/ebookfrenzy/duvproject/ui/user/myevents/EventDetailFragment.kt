package com.ebookfrenzy.duvproject.ui.user.myevents

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.PopupMenu
import androidx.core.os.bundleOf
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import com.ebookfrenzy.duvproject.R
import com.ebookfrenzy.duvproject.data.remote.dto.EventDto
import com.ebookfrenzy.duvproject.data.remote.dto.HireRequestDto
import com.ebookfrenzy.duvproject.databinding.FragmentEventDetailBinding
import com.ebookfrenzy.duvproject.databinding.ItemEventRequestBinding
import com.ebookfrenzy.duvproject.ui.common.collectWhenStarted
import com.ebookfrenzy.duvproject.ui.common.loadingOverlay
import com.ebookfrenzy.duvproject.ui.entertainer.setup.SetupOptions
import com.ebookfrenzy.duvproject.ui.entertainer.setup.labelFor
import com.ebookfrenzy.duvproject.ui.entertainer.setup.showSnackbar
import com.ebookfrenzy.duvproject.ui.user.requests.RequestDetailFragment
import com.ebookfrenzy.duvproject.ui.user.requests.RequestText
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import dagger.hilt.android.AndroidEntryPoint

/** Figma "User > Your Events": one event, the entertainer requests made for it, and Edit / Delete / Share. */
@AndroidEntryPoint
class EventDetailFragment : Fragment() {

    private var _binding: FragmentEventDetailBinding? = null
    private val binding get() = _binding!!
    private val viewModel: EventDetailViewModel by viewModels()
    private val eventId get() = requireArguments().getLong(ARG_EVENT_ID)

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentEventDetailBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val loader = loadingOverlay()
        with(binding) {
            setupHeader.setupHeaderTitle.setText(R.string.events_your_events)
            setupHeader.setupBack.setOnClickListener { findNavController().navigateUp() }
            eventDetailMore.setOnClickListener { showMenu(it) }
            eventDetailMore.isEnabled = false
        }
        collectWhenStarted(viewModel.state) { state ->
            loader.setLoading(state.loading)
            if (state.deleted) {
                findNavController().navigateUp()
                return@collectWhenStarted
            }
            state.event?.let { show(it, state.requests) }
        }
        collectWhenStarted(viewModel.messages) { message ->
            when (message) {
                is EventMessage.Res -> requireActivity().showSnackbar(message.text)
                is EventMessage.Text -> requireActivity().showSnackbar(message.text)
            }
        }
    }

    /** Back from editing: show the saved changes. */
    override fun onResume() {
        super.onResume()
        viewModel.load(eventId)
    }

    private fun show(event: EventDto, requests: List<HireRequestDto>) = with(binding) {
        val context = requireContext()
        eventDetailCard.visibility = View.VISIBLE
        eventDetailMore.isEnabled = true
        eventDetailTitle.text = EventFormat.typeLabel(event)
        eventDetailDate.text = EventFormat.detailDate(event)
        eventDetailPlace.text = EventFormat.detailPlace(event)
        eventDetailStart.text = EventFormat.startLabel(EventFormat.start(event).toLocalTime()) { context.getString(it) }
        val hours = EventFormat.hours(event)
        eventDetailDuration.text = resources.getQuantityString(R.plurals.events_hours, hours, hours)
        eventDetailNotes.text = event.description
        eventDetailNotes.isVisible = !event.description.isNullOrBlank()

        eventDetailRequests.removeAllViews()
        requests.forEach { request ->
            val row = ItemEventRequestBinding.inflate(layoutInflater, eventDetailRequests, true)
            val type = SetupOptions.entertainmentTypes.labelFor(request.entertainer.type) ?: request.entertainer.type
            row.requestType.text = listOfNotNull(type, request.entertainer.stageName?.let { "($it)" }).joinToString(" ")
            row.requestHireType.setText(R.string.events_hire_type_direct)
            row.requestStatus.setText(RequestText.statusLabel(request.status))
            row.requestViewDetails.setOnClickListener {
                findNavController().navigate(R.id.requestDetailFragment, bundleOf(RequestDetailFragment.ARG_REQUEST_ID to request.id))
            }
        }
        eventDetailNoRequests.isVisible = requests.isEmpty()
    }

    private fun showMenu(anchor: View) {
        val event = viewModel.state.value.event ?: return
        PopupMenu(requireContext(), anchor).apply {
            menu.add(0, EDIT, 0, R.string.events_edit)
            menu.add(0, DELETE, 1, R.string.events_delete)
            menu.add(0, SHARE, 2, R.string.events_share)
            setOnMenuItemClickListener { item ->
                when (item.itemId) {
                    EDIT -> findNavController().navigate(
                        R.id.addEventFragment, bundleOf(AddEventFragment.ARG_EVENT_ID to event.id),
                    )
                    DELETE -> confirmDelete()
                    SHARE -> share(event)
                }
                true
            }
        }.show()
    }

    private fun confirmDelete() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.events_delete_title)
            .setMessage(R.string.events_delete_message)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.events_delete) { _, _ -> viewModel.delete() }
            .show()
    }

    private fun share(event: EventDto) {
        val context = requireContext()
        val text = getString(
            R.string.events_share_text,
            EventFormat.typeLabel(event),
            EventFormat.detailDate(event).replace('\n', ' '),
            EventFormat.startLabel(EventFormat.start(event).toLocalTime()) { context.getString(it) },
            EventFormat.detailPlace(event).replace('\n', ' '),
        )
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        startActivity(Intent.createChooser(send, getString(R.string.events_share)))
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        const val ARG_EVENT_ID = "eventId"
        private const val EDIT = 1
        private const val DELETE = 2
        private const val SHARE = 3
    }
}
