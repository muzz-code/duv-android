package com.ebookfrenzy.duvproject.ui.user.payments

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import com.ebookfrenzy.duvproject.R
import com.ebookfrenzy.duvproject.data.remote.dto.PaymentDto
import com.ebookfrenzy.duvproject.databinding.FragmentPaymentReceiptBinding
import com.ebookfrenzy.duvproject.ui.common.collectWhenStarted
import com.ebookfrenzy.duvproject.ui.common.loadingOverlay
import com.ebookfrenzy.duvproject.ui.entertainer.setup.showSnackbar
import com.ebookfrenzy.duvproject.ui.user.myevents.EventMessage
import com.ebookfrenzy.duvproject.data.repository.PaymentRepository
import dagger.hilt.android.AndroidEntryPoint

/** Figma "User > Payment Receipt" for one paid booking. */
@AndroidEntryPoint
class PaymentReceiptFragment : Fragment() {

    private var _binding: FragmentPaymentReceiptBinding? = null
    private val binding get() = _binding!!
    private val viewModel: PaymentHistoryViewModel by viewModels()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentPaymentReceiptBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val loader = loadingOverlay()
        val id = requireArguments().getLong(ARG_PAYMENT_ID)
        binding.setupHeader.setupHeaderTitle.setText(R.string.receipt_title)
        binding.setupHeader.setupBack.setOnClickListener { findNavController().navigateUp() }
        collectWhenStarted(viewModel.state) { state ->
            loader.setLoading(state.loading && state.payments == null)
            state.payments?.firstOrNull { it.id == id }?.let(::show)
        }
        collectWhenStarted(viewModel.messages) { message ->
            when (message) {
                is EventMessage.Res -> requireActivity().showSnackbar(message.text)
                is EventMessage.Text -> requireActivity().showSnackbar(message.text)
            }
        }
        viewModel.load(
            if (arguments?.getBoolean(PaymentHistoryFragment.ARG_EARNINGS) == true) PaymentRepository.ENTERTAINER
            else PaymentRepository.CLIENT,
        )
    }

    private fun show(payment: PaymentDto) = with(binding) {
        receiptCard.visibility = View.VISIBLE
        val paidOn = PaymentText.paidOn(payment).orEmpty()
        receiptDate.text = getString(R.string.receipt_date_issued, paidOn)
        receiptNumber.text = getString(R.string.receipt_number, payment.receiptNumber.orEmpty())
        receiptRef.text = getString(R.string.receipt_ref, payment.reference.orEmpty())
        receiptRef.isVisible = payment.reference != null
        receiptPaymentTo.text = getString(R.string.receipt_payment_to, payment.entertainerStageName.orEmpty(), PaymentText.entertainerType(payment))
        receiptEventName.text = getString(R.string.receipt_event_name, payment.eventTitle.orEmpty())
        val hours = PaymentText.hours(payment)
        receiptDuration.text = hours?.let { getString(R.string.receipt_duration, resources.getQuantityString(R.plurals.events_hours, it, it)) }
        receiptDuration.isVisible = hours != null
        receiptPlace.text = getString(R.string.receipt_place, PaymentText.place(payment))
        receiptTotal.text = PaymentText.amount(payment)
        receiptBank.text = PaymentText.method(payment).replace("\n", " (") + if ('\n' in PaymentText.method(payment)) ")" else ""
        receiptCardNumber.text = payment.cardLast4?.let { getString(R.string.receipt_card, it) }
        receiptCardNumber.isVisible = payment.cardLast4 != null
        receiptPaidOn.text = paidOn
        receiptPaidTotal.text = PaymentText.amount(payment)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        const val ARG_PAYMENT_ID = "paymentId"
    }
}
