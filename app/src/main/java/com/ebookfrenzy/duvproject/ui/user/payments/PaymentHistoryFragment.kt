package com.ebookfrenzy.duvproject.ui.user.payments

import android.graphics.Rect
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.os.bundleOf
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.ebookfrenzy.duvproject.R
import com.ebookfrenzy.duvproject.data.remote.dto.PaymentDto
import com.ebookfrenzy.duvproject.data.repository.PaymentRepository
import com.ebookfrenzy.duvproject.databinding.FragmentPaymentHistoryBinding
import com.ebookfrenzy.duvproject.databinding.ItemPaymentCardBinding
import com.ebookfrenzy.duvproject.ui.common.collectWhenStarted
import com.ebookfrenzy.duvproject.ui.entertainer.setup.showSnackbar
import com.ebookfrenzy.duvproject.ui.user.myevents.EventMessage
import dagger.hilt.android.AndroidEntryPoint

/** Figma "User > Payment History": payment cards; a paid one opens its receipt. */
@AndroidEntryPoint
class PaymentHistoryFragment : Fragment() {

    private var _binding: FragmentPaymentHistoryBinding? = null
    private val binding get() = _binding!!
    private val viewModel: PaymentHistoryViewModel by viewModels()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentPaymentHistoryBinding.inflate(inflater, container, false)
        return binding.root
    }

    /** The entertainer's "Earnings": the same screen, listing what they're owed and were paid. */
    private val earnings get() = arguments?.getBoolean(ARG_EARNINGS) == true

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val adapter = Adapter(earnings) { payment ->
            if (PaymentText.isPaid(payment)) {
                findNavController().navigate(
                    R.id.paymentReceiptFragment,
                    bundleOf(PaymentReceiptFragment.ARG_PAYMENT_ID to payment.id, ARG_EARNINGS to earnings),
                )
            }
        }
        with(binding) {
            setupHeader.setupHeaderTitle.setText(if (earnings) R.string.earnings_title else R.string.payments_title)
            if (earnings) paymentsEmptyText.setText(R.string.earnings_empty)
            setupHeader.setupBack.setOnClickListener { findNavController().navigateUp() }
            paymentsList.layoutManager = GridLayoutManager(requireContext(), 2)
            val gap = resources.getDimensionPixelSize(R.dimen.events_card_gap)
            paymentsList.addItemDecoration(object : RecyclerView.ItemDecoration() {
                override fun getItemOffsets(out: Rect, v: View, parent: RecyclerView, state: RecyclerView.State) {
                    val position = parent.getChildAdapterPosition(v)
                    if (position == RecyclerView.NO_POSITION) return
                    val col = position % 2
                    out.left = gap * col / 2
                    out.right = gap - gap * (col + 1) / 2
                    if (position >= 2) out.top = gap
                }
            })
            paymentsList.adapter = adapter
            paymentsRefresh.setColorSchemeResources(R.color.setup_button)
            paymentsRefresh.setOnRefreshListener { viewModel.load() }
        }
        collectWhenStarted(viewModel.state) { state ->
            binding.paymentsRefresh.isRefreshing = state.loading && state.payments != null
            val payments = state.payments ?: return@collectWhenStarted
            adapter.submitList(payments)
            binding.paymentsEmpty.isVisible = payments.isEmpty()
        }
        collectWhenStarted(viewModel.messages) { message ->
            when (message) {
                is EventMessage.Res -> requireActivity().showSnackbar(message.text)
                is EventMessage.Text -> requireActivity().showSnackbar(message.text)
            }
        }
        viewModel.load(if (earnings) PaymentRepository.ENTERTAINER else PaymentRepository.CLIENT)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    /** [earnings]: the entertainer's view, which names the event and organiser instead of the entertainer. */
    private class Adapter(private val earnings: Boolean, private val onOpen: (PaymentDto) -> Unit) :
        ListAdapter<PaymentDto, Adapter.Holder>(Diff) {
        class Holder(val binding: ItemPaymentCardBinding) : RecyclerView.ViewHolder(binding.root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            Holder(ItemPaymentCardBinding.inflate(LayoutInflater.from(parent.context), parent, false))

        override fun onBindViewHolder(holder: Holder, position: Int) = with(holder.binding) {
            val payment = getItem(position)
            val context = root.context
            paymentAmount.text = PaymentText.amount(payment)
            paymentWhen.text = PaymentText.paidOn(payment)?.let { context.getString(R.string.payments_paid_on, it) }
                ?: context.getString(R.string.payments_pending)
            paymentMethod.text = if (earnings) listOfNotNull(payment.eventTitle, payment.clientName).joinToString("\n")
            else PaymentText.method(payment).ifEmpty { payment.entertainerStageName.orEmpty() }
            root.setOnClickListener { onOpen(payment) }
            root.contentDescription = context.getString(
                R.string.payments_card_description, paymentAmount.text, paymentWhen.text, paymentMethod.text.toString().replace('\n', ' '),
            )
        }
    }

    private object Diff : DiffUtil.ItemCallback<PaymentDto>() {
        override fun areItemsTheSame(a: PaymentDto, b: PaymentDto) = a.id == b.id
        override fun areContentsTheSame(a: PaymentDto, b: PaymentDto) = a == b
    }

    companion object {
        const val ARG_EARNINGS = "earnings"
    }
}
