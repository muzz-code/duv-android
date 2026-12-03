package com.ebookfrenzy.duvproject.ui.entertainer.gigs

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.annotation.StringRes
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import com.ebookfrenzy.duvproject.R
import com.ebookfrenzy.duvproject.data.remote.dto.HireRequestDto
import com.ebookfrenzy.duvproject.databinding.DialogReasonBinding
import com.ebookfrenzy.duvproject.databinding.FragmentGigDetailBinding
import com.ebookfrenzy.duvproject.databinding.ItemAuctionRowBinding
import com.ebookfrenzy.duvproject.ui.common.collectWhenStarted
import com.ebookfrenzy.duvproject.ui.common.loadingOverlay
import com.ebookfrenzy.duvproject.ui.entertainer.setup.showSnackbar
import com.ebookfrenzy.duvproject.ui.user.myevents.EventFormat
import com.ebookfrenzy.duvproject.ui.user.myevents.EventMessage
import com.ebookfrenzy.duvproject.ui.user.requests.RequestText
import dagger.hilt.android.AndroidEntryPoint
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.util.Locale

/** One request an entertainer received: the offer, the event and where it is, the organiser, and the answer. */
@AndroidEntryPoint
class GigDetailFragment : Fragment() {

    private var _binding: FragmentGigDetailBinding? = null
    private val binding get() = _binding!!
    private val viewModel: GigDetailViewModel by viewModels()
    private val requestId get() = requireArguments().getLong(ARG_REQUEST_ID)

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentGigDetailBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val loader = loadingOverlay()
        with(binding) {
            setupHeader.setupHeaderTitle.setText(R.string.gig_title)
            setupHeader.setupBack.setOnClickListener { findNavController().navigateUp() }
            gigAccept.setOnClickListener { viewModel.accept() }
            gigDecline.setOnClickListener { askReason(R.string.gig_decline_title, null, R.string.gig_decline, viewModel::decline) }
            gigCancel.setOnClickListener {
                askReason(R.string.gig_cancel_title, R.string.gig_cancel_message, R.string.gig_cancel, viewModel::cancel)
            }
        }
        collectWhenStarted(viewModel.state) { state ->
            loader.setLoading(state.loading)
            state.request?.let(::show)
        }
        collectWhenStarted(viewModel.messages) { message ->
            when (message) {
                is EventMessage.Res -> requireActivity().showSnackbar(message.text)
                is EventMessage.Text -> requireActivity().showSnackbar(message.text)
            }
        }
        if (viewModel.state.value.request == null) viewModel.load(requestId)
    }

    private fun show(request: HireRequestDto) = with(binding) {
        gigContent.isVisible = true
        gigEventTitle.text = request.event.title
        gigStatus.setText(RequestText.statusLabel(request.status))
        gigStatus.setTextColor(ContextCompat.getColor(requireContext(), RequestText.statusColor(request.status)))
        gigMessage.text = message(request)
        gigPrice.text = RequestText.price(request)
        gigNote.text = request.note
        gigNoteLabel.isVisible = !request.note.isNullOrBlank()
        gigNote.isVisible = !request.note.isNullOrBlank()

        val event = request.event
        gigEventRows.rows(
            R.string.gig_label_date to RequestText.start(request)?.format(DAY),
            R.string.gig_label_time to time(request),
            R.string.gig_label_venue to event.venue,
            R.string.gig_label_address to listOfNotNull(event.streetAddress, event.city).filter { it.isNotBlank() }
                .joinToString(", ").ifEmpty { null },
            R.string.gig_label_landmark to event.landmark,
            R.string.gig_label_directions to event.addressNotes,
            R.string.gig_label_area to RequestText.cardWhere(request).replace("\n", " "),
            R.string.gig_label_about to event.description,
        )
        val phone = request.client?.phone?.takeIf { it.isNotBlank() }
        gigOrganiserRows.rows(
            R.string.gig_label_name to request.client?.name,
            R.string.gig_label_phone to (phone ?: getString(R.string.gig_phone_after).takeIf { request.status == "PENDING" }),
        )
        gigCall.isVisible = phone != null
        gigCall.text = getString(R.string.gig_call, request.client?.name.orEmpty())
        gigCall.setOnClickListener { phone?.let(::call) }

        gigAccept.isVisible = GigRules.canAnswer(request)
        gigDecline.isVisible = GigRules.canAnswer(request)
        gigCancel.isVisible = GigRules.canCancel(request)
    }

    private fun message(request: HireRequestDto): String {
        val reason = request.statusReason?.takeIf { it.isNotBlank() }
        return when (request.status) {
            "ACCEPTED" -> getString(R.string.gig_status_message_accepted, RequestText.price(request))
            "DECLINED" -> getString(R.string.gig_status_message_declined)
            "CANCELLED" -> reason?.let { getString(R.string.gig_status_message_cancelled_reason, it) }
                ?: getString(R.string.gig_status_message_cancelled)
            "COMPLETED" -> getString(R.string.gig_status_message_completed)
            else -> getString(R.string.gig_status_message_pending, request.client?.name.orEmpty(), RequestText.price(request))
        }
    }

    /** "6:00PM – 10:00PM". */
    private fun time(request: HireRequestDto): String? {
        val start = RequestText.start(request) ?: return null
        val end = request.event.endsAt?.let { Instant.parse(it).atZone(EventFormat.zone()) } ?: return start.format(TIME)
        return getString(R.string.gig_time_range, start.format(TIME), end.format(TIME))
    }

    /** Label/value lines, skipping empty values. */
    private fun LinearLayout.rows(vararg pairs: Pair<Int, String?>) {
        removeAllViews()
        pairs.filter { !it.second.isNullOrBlank() }.forEach { (label, value) ->
            ItemAuctionRowBinding.inflate(layoutInflater, this, true).apply {
                auctionRowLabel.setText(label)
                auctionRowValue.text = value
            }
        }
    }

    private fun askReason(@StringRes title: Int, @StringRes message: Int?, @StringRes confirm: Int, then: (String) -> Unit) {
        val box = DialogReasonBinding.inflate(layoutInflater)
        AlertDialog.Builder(requireContext())
            .setTitle(title)
            .apply { message?.let(::setMessage) }
            .setView(box.root)
            .setPositiveButton(confirm) { _, _ -> then(box.reason.text?.toString().orEmpty()) }
            .setNegativeButton(R.string.gig_keep, null)
            .show()
    }

    private fun call(phone: String) {
        try {
            startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone")))
        } catch (e: ActivityNotFoundException) {
            requireActivity().showSnackbar(R.string.settings_no_app)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        const val ARG_REQUEST_ID = "requestId"
        private val DAY = DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.ENGLISH)
        private val TIME = DateTimeFormatter.ofPattern("h:mma", Locale.ENGLISH)
    }
}
