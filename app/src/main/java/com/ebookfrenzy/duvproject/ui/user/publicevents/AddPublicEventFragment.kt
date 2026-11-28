package com.ebookfrenzy.duvproject.ui.user.publicevents

import android.app.DatePickerDialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.ebookfrenzy.duvproject.R
import com.ebookfrenzy.duvproject.data.remote.dto.EventDto
import com.ebookfrenzy.duvproject.databinding.FragmentAddPublicEventBinding
import com.ebookfrenzy.duvproject.ui.common.collectWhenStarted
import com.ebookfrenzy.duvproject.ui.common.loadingOverlay
import com.ebookfrenzy.duvproject.ui.entertainer.setup.NigeriaLocations
import com.ebookfrenzy.duvproject.ui.entertainer.setup.SetupOptions
import com.ebookfrenzy.duvproject.ui.entertainer.setup.compressForUpload
import com.ebookfrenzy.duvproject.ui.entertainer.setup.decodePhoto
import com.ebookfrenzy.duvproject.ui.entertainer.setup.pickOneOf
import com.ebookfrenzy.duvproject.ui.entertainer.setup.requireFilled
import com.ebookfrenzy.duvproject.ui.entertainer.setup.showSnackbar
import com.ebookfrenzy.duvproject.ui.user.myevents.EventFormat
import com.ebookfrenzy.duvproject.ui.user.myevents.EventMessage
import dagger.hilt.android.AndroidEntryPoint
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Figma "Add Public Event". With [ARG_EVENT_ID] it edits that event (which then goes back to DUV for review). */
@AndroidEntryPoint
class AddPublicEventFragment : Fragment() {

    private var _binding: FragmentAddPublicEventBinding? = null
    private val binding get() = _binding!!
    private val viewModel: AddPublicEventViewModel by viewModels()
    private val eventId get() = arguments?.getLong(ARG_EVENT_ID, NO_EVENT) ?: NO_EVENT
    private val photoSize get() = resources.getDimensionPixelSize(R.dimen.public_add_photo)

    /** System photo picker: no storage permission needed. The photo is sent once the event is saved. */
    private val pickPhoto = registerForActivityResult(PickVisualMedia()) { uri ->
        if (uri == null) return@registerForActivityResult
        val context = requireContext().applicationContext
        viewLifecycleOwner.lifecycleScope.launch {
            val jpeg = withContext(Dispatchers.IO) { compressForUpload(context, uri) }
            if (jpeg == null) {
                requireActivity().showSnackbar(R.string.setup_photo_failed)
            } else {
                viewModel.photo = jpeg
                showChosenPhoto(jpeg)
            }
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentAddPublicEventBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val context = requireContext()
        val loader = loadingOverlay()
        // Just the time ("7:00PM"): the time boxes are half width, too narrow for "(Evening)".
        val timeLabels = EventFormat.startTimes.map(PublicEventFormat::time)

        with(binding) {
            setupHeader.setupHeaderTitle.setText(if (eventId == NO_EVENT) R.string.public_add else R.string.public_edit_title)
            publicHeading.isVisible = eventId == NO_EVENT
            setupHeader.setupBack.setOnClickListener { findNavController().navigateUp() }
            publicPhotoFrame.setOnClickListener { pickPhoto.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) }
            publicStartDate.pickFutureDate()
            publicEndDate.pickFutureDate()
            publicStartTime.pickOneOf(timeLabels)
            publicEndTime.pickOneOf(timeLabels)
            publicState.pickOneOf(onPicked = { state ->
                if (publicLga.text.toString() !in NigeriaLocations.lgas(context, state)) publicLga.text = null
            }) { NigeriaLocations.states(context) }
            publicLga.pickOneOf {
                val state = publicState.text.toString()
                if (state.isBlank()) {
                    publicState.error = getString(R.string.setup_pick_state_first)
                    requireActivity().showSnackbar(R.string.setup_pick_state_first)
                    null
                } else {
                    NigeriaLocations.lgas(context, state)
                }
            }
            publicSave.setOnClickListener {
                val filled = requireFilled(
                    publicName, publicStartDate, publicStartTime, publicEndDate, publicEndTime, publicState, publicLga,
                    publicVenue,
                )
                if (!filled) return@setOnClickListener
                fun time(field: EditText) = EventFormat.startTimes.getOrNull(timeLabels.indexOf(field.text.toString()))
                viewModel.save(
                    PublicEventForm(
                        name = publicName.text.toString(),
                        startDate = SetupOptions.parseUiDate(publicStartDate.text.toString()),
                        startTime = time(publicStartTime),
                        endDate = SetupOptions.parseUiDate(publicEndDate.text.toString()),
                        endTime = time(publicEndTime),
                        organizer = publicOrganizer.text.toString(),
                        address = publicAddress.text.toString(),
                        state = publicState.text.toString(),
                        lga = publicLga.text.toString(),
                        venue = publicVenue.text.toString(),
                        link = publicLink.text.toString(),
                        moreInfo = publicMoreInfo.text.toString(),
                    ),
                )
            }
        }

        viewModel.photo?.let(::showChosenPhoto)
        collectWhenStarted(viewModel.loading, loader::setLoading)
        collectWhenStarted(viewModel.editing) { event ->
            if (event != null && !viewModel.prefilled) {
                prefill(event, timeLabels)
                viewModel.prefilled = true
            }
        }
        collectWhenStarted(viewModel.saved) { id ->
            EventPhotos.forget(id)
            requireActivity().showSnackbar(R.string.public_saved)
            findNavController().navigateUp()
        }
        collectWhenStarted(viewModel.messages) { message ->
            when (message) {
                is EventMessage.Res -> requireActivity().showSnackbar(message.text)
                is EventMessage.Text -> requireActivity().showSnackbar(message.text)
            }
        }
        if (eventId != NO_EVENT) viewModel.loadForEdit(eventId)
    }

    private fun showChosenPhoto(jpeg: ByteArray) {
        viewLifecycleOwner.lifecycleScope.launch {
            withContext(Dispatchers.Default) { decodePhoto(jpeg, photoSize) }?.let { binding.publicPhoto.setImageBitmap(it) }
        }
    }

    private fun prefill(event: EventDto, timeLabels: List<String>) = with(binding) {
        val start = EventFormat.start(event)
        val end = EventFormat.end(event)
        publicName.setText(event.title)
        publicStartDate.setText(start.toLocalDate().format(SetupOptions.uiDate))
        publicEndDate.setText(end.toLocalDate().format(SetupOptions.uiDate))
        EventFormat.startTimes.indexOf(start.toLocalTime()).takeIf { it >= 0 }?.let { publicStartTime.setText(timeLabels[it]) }
        EventFormat.startTimes.indexOf(end.toLocalTime()).takeIf { it >= 0 }?.let { publicEndTime.setText(timeLabels[it]) }
        publicOrganizer.setText(event.organizer)
        publicAddress.setText(event.streetAddress)
        publicState.setText(event.state)
        publicLga.setText(event.cityLga)
        publicVenue.setText(event.venue)
        publicLink.setText(event.eventLink)
        publicMoreInfo.setText(event.description)
        if (event.photoUrl != null && viewModel.photo == null) {
            viewLifecycleOwner.lifecycleScope.launch {
                EventPhotos.load(viewModel.repository, event.id, photoSize)?.let(publicPhoto::setImageBitmap)
            }
        }
    }

    /** Date picker that starts today: public events can't be in the past. */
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
