package com.ebookfrenzy.duvproject.ui.user.publicevents

import android.content.res.ColorStateList
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.core.os.bundleOf
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import com.ebookfrenzy.duvproject.R
import com.ebookfrenzy.duvproject.data.remote.dto.EventDto
import com.ebookfrenzy.duvproject.databinding.FragmentPublicEventDetailBinding
import com.ebookfrenzy.duvproject.ui.common.collectWhenStarted
import com.ebookfrenzy.duvproject.ui.common.loadingOverlay
import com.ebookfrenzy.duvproject.ui.entertainer.setup.showSnackbar
import com.ebookfrenzy.duvproject.ui.user.myevents.EventFormat
import com.ebookfrenzy.duvproject.ui.user.myevents.EventMessage
import dagger.hilt.android.AndroidEntryPoint

/**
 * Figma public event detail. Opened from "Your Public Events" ([ARG_MINE]) it also shows DUV's review and lets the
 * organiser edit or cancel the event.
 */
@AndroidEntryPoint
class PublicEventDetailFragment : Fragment() {

    private var _binding: FragmentPublicEventDetailBinding? = null
    private val binding get() = _binding!!
    private val viewModel: PublicEventDetailViewModel by viewModels()
    private val eventId get() = requireArguments().getLong(ARG_EVENT_ID)
    private val mine get() = arguments?.getBoolean(ARG_MINE) == true

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentPublicEventDetailBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val loader = loadingOverlay()
        with(binding) {
            setupHeader.setupHeaderTitle.setText(R.string.public_detail_title)
            setupHeader.setupBack.setOnClickListener { findNavController().navigateUp() }
            publicDetailEdit.setOnClickListener {
                findNavController().navigate(R.id.addPublicEventFragment, bundleOf(AddPublicEventFragment.ARG_EVENT_ID to eventId))
            }
            publicDetailCancel.setOnClickListener {
                AlertDialog.Builder(requireContext())
                    .setMessage(R.string.public_cancel_confirm)
                    .setPositiveButton(R.string.public_cancel_yes) { _, _ -> viewModel.cancel() }
                    .setNegativeButton(R.string.public_cancel_no, null)
                    .show()
            }
        }
        collectWhenStarted(viewModel.state) { state ->
            loader.setLoading(state.loading)
            state.event?.let(::show)
            binding.publicDetailPhoto.setImageBitmap(state.photo)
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
        viewModel.load(eventId, resources.displayMetrics.widthPixels)
    }

    private fun show(event: EventDto) = with(binding) {
        publicDetailContent.isVisible = true
        publicDetailPhoto.isVisible = event.photoUrl != null
        publicDetailName.text = event.title
        publicDetailDay.text = PublicEventFormat.day(event)
        publicDetailCity.text = event.cityLga
        publicDetailStart.text = PublicEventFormat.moment(EventFormat.start(event))
        publicDetailEnd.text = PublicEventFormat.moment(EventFormat.end(event))
        publicDetailVenue.text = PublicEventFormat.venue(event)
        publicDetailOrganizer.text = event.organizer
        publicDetailOrganizerBox.visibility = if (event.organizer.isNullOrBlank()) View.INVISIBLE else View.VISIBLE
        publicDetailMore.text = event.description
        publicDetailMoreLabel.isVisible = !event.description.isNullOrBlank()
        publicDetailMore.isVisible = !event.description.isNullOrBlank()
        publicDetailLink.text = event.eventLink
        publicDetailLinkLabel.isVisible = !event.eventLink.isNullOrBlank()
        publicDetailLink.isVisible = !event.eventLink.isNullOrBlank()

        val status = PublicStatus.of(event)
        val live = status != PublicStatus.CANCELLED && status != PublicStatus.ENDED
        publicDetailEdit.isVisible = mine && live
        publicDetailCancel.isVisible = mine && live
        val review = when (status) {
            PublicStatus.PENDING -> getString(R.string.public_review_pending) to R.color.public_review_pending
            PublicStatus.REJECTED ->
                getString(R.string.public_review_rejected, event.publicReviewNote.orEmpty()) to R.color.public_review_rejected
            PublicStatus.APPROVED -> getString(R.string.public_review_approved) to R.color.public_review_approved
            PublicStatus.CANCELLED -> getString(R.string.public_cancelled) to R.color.public_review_rejected
            PublicStatus.ENDED -> null
        }
        publicDetailReview.isVisible = mine && review != null
        review?.let { (text, color) ->
            publicDetailReview.text = text
            publicDetailReview.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(requireContext(), color))
            publicDetailReview.setTextColor(ContextCompat.getColor(requireContext(), R.color.public_text))
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        const val ARG_EVENT_ID = "eventId"
        const val ARG_MINE = "mine"
    }
}
