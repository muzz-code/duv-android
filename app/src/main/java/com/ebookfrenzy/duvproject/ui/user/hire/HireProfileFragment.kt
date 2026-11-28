package com.ebookfrenzy.duvproject.ui.user.hire

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.os.bundleOf
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.NavOptions
import androidx.navigation.fragment.findNavController
import com.ebookfrenzy.duvproject.R
import com.ebookfrenzy.duvproject.data.remote.dto.EntertainerDto
import com.ebookfrenzy.duvproject.databinding.DialogHireRequestBinding
import com.ebookfrenzy.duvproject.databinding.FragmentHireProfileBinding
import com.ebookfrenzy.duvproject.ui.common.collectWhenStarted
import com.ebookfrenzy.duvproject.ui.common.loadingOverlay
import com.ebookfrenzy.duvproject.ui.entertainer.setup.showSnackbar
import com.ebookfrenzy.duvproject.ui.user.myevents.EventDetailFragment
import com.ebookfrenzy.duvproject.ui.user.myevents.EventMessage
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import dagger.hilt.android.AndroidEntryPoint

/** An approved entertainer's profile; "Hire" sends them a request (offer + note) for the chosen event. */
@AndroidEntryPoint
class HireProfileFragment : Fragment() {

    private var _binding: FragmentHireProfileBinding? = null
    private val binding get() = _binding!!
    private val viewModel: HireProfileViewModel by viewModels()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentHireProfileBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val args = requireArguments()
        val loader = loadingOverlay()
        binding.setupHeader.setupHeaderTitle.setText(R.string.hire_profile_title)
        binding.setupHeader.setupBack.setOnClickListener { findNavController().navigateUp() }

        collectWhenStarted(viewModel.state) { state ->
            loader.setLoading(state.loading)
            state.entertainer?.let { show(it) }
            state.photo?.let(binding.hireProfilePhoto::setImageBitmap)
            binding.hireProfileHire.isEnabled = state.entertainer != null && state.event != null && !state.loading
            binding.hireProfileHire.isVisible = !args.getBoolean(ARG_VIEW_ONLY)
        }
        collectWhenStarted(viewModel.messages) { message ->
            when (message) {
                is EventMessage.Res -> requireActivity().showSnackbar(message.text)
                is EventMessage.Text -> requireActivity().showSnackbar(message.text)
            }
        }
        collectWhenStarted(viewModel.sent) { eventId ->
            val name = viewModel.state.value.entertainer?.stageName.orEmpty()
            requireActivity().showSnackbar(getString(R.string.hire_sent, name))
            // Show the event with its new request, leaving the hiring screens behind.
            findNavController().navigate(
                R.id.eventDetailFragment,
                bundleOf(EventDetailFragment.ARG_EVENT_ID to eventId),
                NavOptions.Builder().setPopUpTo(R.id.hireEntertainersFragment, true).build(),
            )
        }
        viewModel.load(
            args.getLong(ARG_ENTERTAINER_ID),
            args.getLong(ARG_EVENT_ID),
            resources.getDimensionPixelSize(R.dimen.hire_profile_photo),
        )
    }

    private fun show(entertainer: EntertainerDto) = with(binding) {
        val context = requireContext()
        hireProfileContent.visibility = View.VISIBLE
        hireProfilePhoto.contentDescription = getString(R.string.hire_photo_description, entertainer.stageName)
        hireProfileName.text = entertainer.stageName
        hireProfileMeta.text = EntertainerText.typeAndPlace(context, entertainer)
        hireProfileRating.text = EntertainerText.rating(context, entertainer)
        hireProfileAbout.text = entertainer.about
        hireProfileAbout.isVisible = !entertainer.about.isNullOrBlank()
        hireProfileAboutLabel.isVisible = hireProfileAbout.isVisible
        hireProfileCharges.text = EntertainerText.charges(context, entertainer)
        hireProfileTravels.setText(if (entertainer.travelsToOtherStates) R.string.hire_travels else R.string.hire_stays_local)
        val available = EntertainerText.availableFor(entertainer)
        hireProfileAvailable.text = available
        hireProfileAvailable.isVisible = available.isNotEmpty()
        hireProfileAvailableLabel.isVisible = available.isNotEmpty()
        hireProfileSince.text = entertainer.yearStarted?.let { getString(R.string.hire_years, it) }
        hireProfileSince.isVisible = entertainer.yearStarted != null
        val youtube = entertainer.youtubeUrl
        hireProfileYoutube.isVisible = !youtube.isNullOrBlank()
        hireProfileYoutube.setOnClickListener { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(youtube))) }
        hireProfileHire.text = getString(R.string.hire_request_button, entertainer.stageName)
        hireProfileHire.setOnClickListener { askForOffer(entertainer) }
    }

    private fun askForOffer(entertainer: EntertainerDto) {
        val event = viewModel.state.value.event ?: return
        val dialogBinding = DialogHireRequestBinding.inflate(layoutInflater)
        dialogBinding.hireDialogEvent.text = getString(R.string.hire_dialog_event, viewModel.eventLabel(event))
        entertainer.baseCharge?.toLong()?.let { dialogBinding.hireDialogOffer.setText(it.toString()) }
        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle(getString(R.string.hire_dialog_title, entertainer.stageName))
            .setView(dialogBinding.root)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.hire_send, null)
            .show()
        // Keep the dialog open when the amount is invalid.
        dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val ok = viewModel.request(dialogBinding.hireDialogOffer.text.toString(), dialogBinding.hireDialogNote.text.toString())
            if (ok) dialog.dismiss() else dialogBinding.hireDialogOffer.error = getString(R.string.hire_error_offer)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        const val ARG_ENTERTAINER_ID = "entertainerId"
        const val ARG_EVENT_ID = "eventId"
        /** Opened from a request: show the profile without "Hire". */
        const val ARG_VIEW_ONLY = "viewOnly"
    }
}
