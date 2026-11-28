package com.ebookfrenzy.duvproject.ui.user.myevents

import android.app.DatePickerDialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import com.ebookfrenzy.duvproject.R
import com.ebookfrenzy.duvproject.data.remote.dto.EventDto
import com.ebookfrenzy.duvproject.databinding.FragmentAddEventBinding
import com.ebookfrenzy.duvproject.ui.common.collectWhenStarted
import com.ebookfrenzy.duvproject.ui.common.loadingOverlay
import com.ebookfrenzy.duvproject.ui.entertainer.setup.NigeriaLocations
import com.ebookfrenzy.duvproject.ui.entertainer.setup.SetupOptions
import com.ebookfrenzy.duvproject.ui.entertainer.setup.labels
import com.ebookfrenzy.duvproject.ui.entertainer.setup.pickOneOf
import com.ebookfrenzy.duvproject.ui.entertainer.setup.requireFilled
import com.ebookfrenzy.duvproject.ui.entertainer.setup.showSnackbar
import dagger.hilt.android.AndroidEntryPoint
import java.time.LocalDate

/** Figma "User > Add Event": event details and address. With [ARG_EVENT_ID] it edits that event. */
@AndroidEntryPoint
class AddEventFragment : Fragment() {

    private var _binding: FragmentAddEventBinding? = null
    private val binding get() = _binding!!
    private val viewModel: AddEventViewModel by viewModels()
    private val eventId get() = arguments?.getLong(ARG_EVENT_ID, NO_EVENT) ?: NO_EVENT

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentAddEventBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val context = requireContext()
        val loader = loadingOverlay()
        val startLabels = EventFormat.startTimes.map { time -> EventFormat.startLabel(time) { getString(it) } }
        val durationLabels = EventFormat.durations.map { resources.getQuantityString(R.plurals.events_hours, it, it) }

        with(binding) {
            setupHeader.setupHeaderTitle.setText(if (eventId == NO_EVENT) R.string.events_add else R.string.events_edit_title)
            setupHeader.setupBack.setOnClickListener { findNavController().navigateUp() }
            eventType.pickOneOf(SetupOptions.eventTypes.labels)
            eventDate.pickFutureDate()
            eventStartTime.pickOneOf(startLabels)
            eventDuration.pickOneOf(durationLabels)
            eventState.pickOneOf(onPicked = { state ->
                if (eventLga.text.toString() !in NigeriaLocations.lgas(context, state)) eventLga.text = null
            }) { NigeriaLocations.states(context) }
            eventLga.pickOneOf {
                val state = eventState.text.toString()
                if (state.isBlank()) {
                    eventState.error = getString(R.string.setup_pick_state_first)
                    requireActivity().showSnackbar(R.string.setup_pick_state_first)
                    null
                } else {
                    NigeriaLocations.lgas(context, state)
                }
            }
            eventSave.setOnClickListener {
                val filled = requireFilled(
                    eventType, eventDate, eventStartTime, eventDuration, eventStreet, eventState, eventLga, eventCity,
                )
                if (!filled) return@setOnClickListener
                viewModel.save(
                    EventForm(
                        type = eventType.text.toString(),
                        date = eventDate.text.toString(),
                        startTime = EventFormat.startTimes.getOrNull(startLabels.indexOf(eventStartTime.text.toString())),
                        durationHours = EventFormat.durations.getOrNull(durationLabels.indexOf(eventDuration.text.toString())),
                        moreInfo = eventMoreInfo.text.toString(),
                        street = eventStreet.text.toString(),
                        state = eventState.text.toString(),
                        lga = eventLga.text.toString(),
                        city = eventCity.text.toString(),
                        landmark = eventLandmark.text.toString(),
                        addressNotes = eventAddressNotes.text.toString(),
                    ),
                )
            }
        }

        collectWhenStarted(viewModel.loading, loader::setLoading)
        collectWhenStarted(viewModel.editing) { event ->
            if (event != null && !viewModel.prefilled) {
                prefill(event, startLabels, durationLabels)
                viewModel.prefilled = true
            }
        }
        collectWhenStarted(viewModel.saved) { findNavController().navigateUp() }
        collectWhenStarted(viewModel.messages) { message ->
            when (message) {
                is EventMessage.Res -> requireActivity().showSnackbar(message.text)
                is EventMessage.Text -> requireActivity().showSnackbar(message.text)
            }
        }
        if (eventId != NO_EVENT) viewModel.loadForEdit(eventId)
    }

    private fun prefill(event: EventDto, startLabels: List<String>, durationLabels: List<String>) = with(binding) {
        val start = EventFormat.start(event)
        eventType.setText(EventFormat.typeLabel(event))
        eventDate.setText(start.toLocalDate().format(SetupOptions.uiDate))
        EventFormat.startTimes.indexOf(start.toLocalTime()).takeIf { it >= 0 }?.let { eventStartTime.setText(startLabels[it]) }
        EventFormat.durations.indexOf(EventFormat.hours(event)).takeIf { it >= 0 }
            ?.let { eventDuration.setText(durationLabels[it]) }
        eventMoreInfo.setText(event.description)
        eventStreet.setText(event.streetAddress ?: event.venue)
        eventState.setText(event.state)
        eventLga.setText(event.cityLga)
        eventCity.setText(event.city)
        eventLandmark.setText(event.landmark)
        eventAddressNotes.setText(event.addressNotes)
    }

    /** Date picker that starts today: events can't be in the past. */
    private fun EditText.pickFutureDate() = setOnClickListener {
        val today = LocalDate.now(EventFormat.zone())
        val current = SetupOptions.parseUiDate(text.toString())?.takeIf { !it.isBefore(today) } ?: today
        DatePickerDialog(context, { _, y, m, d ->
            setText(LocalDate.of(y, m + 1, d).format(SetupOptions.uiDate))
            error = null
        }, current.year, current.monthValue - 1, current.dayOfMonth).apply {
            datePicker.minDate = today.atStartOfDay(EventFormat.zone()).toInstant().toEpochMilli()
        }.show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        const val ARG_EVENT_ID = "eventId"
        private const val NO_EVENT = -1L
    }
}
