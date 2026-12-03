package com.ebookfrenzy.duvproject.ui.user.requests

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
import com.ebookfrenzy.duvproject.data.remote.dto.HireRequestDto
import com.ebookfrenzy.duvproject.databinding.FragmentRequestDetailBinding
import com.ebookfrenzy.duvproject.databinding.ItemRequestFieldBinding
import com.ebookfrenzy.duvproject.ui.common.collectWhenStarted
import com.ebookfrenzy.duvproject.ui.common.loadingOverlay
import com.ebookfrenzy.duvproject.ui.entertainer.setup.showSnackbar
import com.ebookfrenzy.duvproject.ui.user.hire.HireProfileFragment
import com.ebookfrenzy.duvproject.ui.user.myevents.EventFormat
import com.ebookfrenzy.duvproject.ui.user.payments.PaymentCheckoutFragment
import com.ebookfrenzy.duvproject.ui.user.payments.PaymentReceiptFragment
import com.ebookfrenzy.duvproject.ui.user.reviews.ReviewEntertainerFragment
import com.ebookfrenzy.duvproject.ui.user.myevents.EventMessage
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import dagger.hilt.android.AndroidEntryPoint
import java.time.Duration
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Figma "User > Request" detail: "Request for …", offer and answer, View Profile / Pay Now, event details. */
@AndroidEntryPoint
class RequestDetailFragment : Fragment() {

    private var _binding: FragmentRequestDetailBinding? = null
    private val binding get() = _binding!!
    private val viewModel: RequestDetailViewModel by viewModels()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentRequestDetailBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val loader = loadingOverlay()
        with(binding) {
            setupHeader.setupHeaderTitle.setText(R.string.requests_title)
            setupHeader.setupBack.setOnClickListener { findNavController().navigateUp() }
            requestCancel.setOnClickListener { confirmCancel() }
        }
        collectWhenStarted(viewModel.state) { state ->
            loader.setLoading(state.loading)
            state.request?.let { show(it) }
            state.photo?.let(binding.requestDetailPhoto::setImageBitmap)
        }
        collectWhenStarted(viewModel.messages) { message ->
            when (message) {
                is EventMessage.Res -> requireActivity().showSnackbar(message.text)
                is EventMessage.Text -> requireActivity().showSnackbar(message.text)
            }
        }
    }

    /** Back from paying: show "View Receipt". */
    override fun onResume() {
        super.onResume()
        viewModel.load(requireArguments().getLong(ARG_REQUEST_ID), resources.getDimensionPixelSize(R.dimen.request_detail_photo))
    }

    private fun show(request: HireRequestDto) = with(binding) {
        val context = requireContext()
        requestContent.visibility = View.VISIBLE
        requestTitle.text = getString(R.string.request_for, request.event.title.orEmpty())
        requestOffer.text = getString(R.string.request_your_offer, RequestText.price(request))
        requestDetailStatus.setText(RequestText.statusLabel(request.status))
        requestDetailStatus.setTextColor(ContextCompat.getColor(context, RequestText.statusColor(request.status)))
        requestDetailName.text = RequestText.name(request)
        requestDetailType.text = RequestText.type(request)
        requestDetailMessage.text = RequestText.message(context, request)
        requestViewProfile.setOnClickListener {
            findNavController().navigate(
                R.id.hireProfileFragment,
                bundleOf(
                    HireProfileFragment.ARG_ENTERTAINER_ID to request.entertainer.id,
                    HireProfileFragment.ARG_EVENT_ID to request.event.id,
                    HireProfileFragment.ARG_VIEW_ONLY to true,
                ),
            )
        }
        // Paying makes sense once the entertainer has accepted; once paid, the button opens the receipt.
        val payment = viewModel.state.value.payment?.takeIf { it.status == "PAID" }
        requestPayNow.isVisible = request.status == "ACCEPTED" || payment != null
        requestPayNow.setText(if (payment != null) R.string.payments_view_receipt else R.string.request_pay_now)
        requestPayNow.setOnClickListener {
            if (payment != null) {
                findNavController().navigate(R.id.paymentReceiptFragment, bundleOf(PaymentReceiptFragment.ARG_PAYMENT_ID to payment.id))
            } else {
                findNavController().navigate(R.id.paymentCheckoutFragment, bundleOf(PaymentCheckoutFragment.ARG_REQUEST_ID to request.id))
            }
        }
        requestCancel.isVisible = RequestText.canCancel(request)
        // After the event: confirm it happened, then review the entertainer.
        val completed = request.status == "COMPLETED"
        val reviewed = completed && viewModel.state.value.reviewed
        requestComplete.isVisible = RequestText.canComplete(request) || completed
        requestComplete.isEnabled = !reviewed
        requestComplete.setText(
            when {
                reviewed -> R.string.request_reviewed
                completed -> R.string.request_leave_review
                else -> R.string.request_complete
            },
        )
        requestComplete.setOnClickListener {
            if (completed) {
                findNavController().navigate(
                    R.id.reviewEntertainerFragment, bundleOf(ReviewEntertainerFragment.ARG_REQUEST_ID to request.id),
                )
            } else {
                viewModel.complete()
            }
        }

        requestFields.removeAllViews()
        RequestText.start(request)?.let { start ->
            field(R.string.request_date, start.format(DateTimeFormatter.ofPattern("EEE MMM d, yyyy", Locale.ENGLISH)))
            field(R.string.request_start_time, EventFormat.startLabel(start.toLocalTime()) { getString(it) })
            request.event.endsAt?.let { end ->
                val hours = Duration.between(start.toInstant(), Instant.parse(end)).toHours().toInt().coerceAtLeast(1)
                field(R.string.request_duration, resources.getQuantityString(R.plurals.events_hours, hours, hours))
            }
        }
        val address = listOfNotNull(request.event.venue, request.event.cityLga, request.event.state)
            .filter { it.isNotBlank() }.joinToString(", ")
        if (address.isNotEmpty()) field(R.string.request_address, address)
        requestRequirements.text = request.note
        requestRequirements.isVisible = !request.note.isNullOrBlank()
        requestRequirementsLabel.isVisible = requestRequirements.isVisible
    }

    private fun field(label: Int, value: String) {
        val row = ItemRequestFieldBinding.inflate(layoutInflater, binding.requestFields, true)
        row.fieldLabel.setText(label)
        row.fieldValue.text = value
    }

    private fun confirmCancel() {
        val request = viewModel.state.value.request ?: return
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.request_cancel_title)
            .setMessage(getString(R.string.request_cancel_message, RequestText.name(request)))
            .setNegativeButton(R.string.request_keep, null)
            .setPositiveButton(R.string.request_cancel) { _, _ -> viewModel.cancel() }
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        const val ARG_REQUEST_ID = "requestId"
    }
}
