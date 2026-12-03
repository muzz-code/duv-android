package com.ebookfrenzy.duvproject.ui.user.notifications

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
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.ebookfrenzy.duvproject.R
import com.ebookfrenzy.duvproject.data.remote.dto.NotificationDto
import com.ebookfrenzy.duvproject.databinding.FragmentNotificationsBinding
import com.ebookfrenzy.duvproject.databinding.ItemNotificationBinding
import com.ebookfrenzy.duvproject.ui.common.collectWhenStarted
import com.ebookfrenzy.duvproject.ui.entertainer.setup.showSnackbar
import com.ebookfrenzy.duvproject.ui.user.myevents.EventFormat
import com.ebookfrenzy.duvproject.ui.user.myevents.EventMessage
import com.ebookfrenzy.duvproject.ui.user.requests.RequestDetailFragment
import com.ebookfrenzy.duvproject.ui.entertainer.bidding.BidFragment
import com.ebookfrenzy.duvproject.ui.entertainer.gigs.GigDetailFragment
import com.ebookfrenzy.duvproject.ui.user.auctions.AuctionDetailFragment
import com.ebookfrenzy.duvproject.ui.user.payments.PaymentHistoryFragment
import com.ebookfrenzy.duvproject.ui.user.publicevents.PublicEventDetailFragment
import dagger.hilt.android.AndroidEntryPoint
import java.time.Instant
import java.time.format.DateTimeFormatter

/**
 * Figma "User > Notification": cards with a title, date (dd-MM-yy) and message, newest first. Tapping one marks it
 * read and opens what it's about (a request, or Payment History).
 */
@AndroidEntryPoint
class NotificationsFragment : Fragment() {

    private var _binding: FragmentNotificationsBinding? = null
    private val binding get() = _binding!!
    private val viewModel: NotificationsViewModel by viewModels()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentNotificationsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val adapter = Adapter { notification ->
            viewModel.open(notification)
            destinationOf(notification)?.let { (id, args) -> findNavController().navigate(id, args) }
        }
        with(binding) {
            setupHeader.setupHeaderTitle.setText(R.string.notifications_title)
            setupHeader.setupBack.setOnClickListener { findNavController().navigateUp() }
            notificationsList.layoutManager = LinearLayoutManager(requireContext())
            notificationsList.adapter = adapter
            notificationsRefresh.setColorSchemeResources(R.color.setup_button)
            notificationsRefresh.setOnRefreshListener { viewModel.load() }
            notificationsMarkAll.setOnClickListener { viewModel.markAllRead() }
        }
        collectWhenStarted(viewModel.state) { state ->
            binding.notificationsRefresh.isRefreshing = state.loading && state.notifications != null
            val list = state.notifications ?: return@collectWhenStarted
            adapter.submitList(list)
            binding.notificationsEmpty.isVisible = list.isEmpty()
            binding.notificationsMarkAll.isVisible = state.hasUnread
        }
        collectWhenStarted(viewModel.messages) { message ->
            when (message) {
                is EventMessage.Res -> requireActivity().showSnackbar(message.text)
                is EventMessage.Text -> requireActivity().showSnackbar(message.text)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.load()
    }

    /**
     * Where a notification leads, or null when there's nothing to open. The same screen serves both sides of the
     * app, so it checks which navigation graph it's in.
     */
    private fun destinationOf(n: NotificationDto): Pair<Int, Bundle>? {
        val id = n.referenceId ?: return null
        val entertainerSide = findNavController().graph.findNode(R.id.gigDetailFragment) != null
        return if (entertainerSide) {
            when (n.referenceType) {
                "HIRE_REQUEST" -> R.id.gigDetailFragment to bundleOf(GigDetailFragment.ARG_REQUEST_ID to id)
                "PAYMENT" -> R.id.paymentHistoryFragment to bundleOf(PaymentHistoryFragment.ARG_EARNINGS to true)
                "AUCTION" -> R.id.bidFragment to bundleOf(BidFragment.ARG_AUCTION_ID to id)
                else -> null
            }
        } else {
            when (n.referenceType) {
                "HIRE_REQUEST" -> R.id.requestDetailFragment to bundleOf(RequestDetailFragment.ARG_REQUEST_ID to id)
                "PAYMENT" -> R.id.paymentHistoryFragment to Bundle()
                "AUCTION" -> R.id.auctionDetailFragment to bundleOf(AuctionDetailFragment.ARG_AUCTION_ID to id)
                "EVENT" -> R.id.publicEventDetailFragment to bundleOf(
                    PublicEventDetailFragment.ARG_EVENT_ID to id, PublicEventDetailFragment.ARG_MINE to true,
                )
                else -> null
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private class Adapter(private val onOpen: (NotificationDto) -> Unit) :
        ListAdapter<NotificationDto, Adapter.Holder>(Diff) {

        class Holder(val binding: ItemNotificationBinding) : RecyclerView.ViewHolder(binding.root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            Holder(ItemNotificationBinding.inflate(LayoutInflater.from(parent.context), parent, false))

        override fun onBindViewHolder(holder: Holder, position: Int) = with(holder.binding) {
            val n = getItem(position)
            notificationTitle.text = n.title
            notificationDate.text = date(n.createdAt)
            notificationBody.text = n.body
            notificationBody.isVisible = !n.body.isNullOrBlank()
            notificationDot.visibility = if (n.read) View.GONE else View.VISIBLE
            root.setOnClickListener { onOpen(n) }
            val unread = if (n.read) "" else root.context.getString(R.string.notifications_unread) + ", "
            root.contentDescription = "$unread${n.title}, ${n.body.orEmpty()}, ${notificationDate.text}"
        }
    }

    private object Diff : DiffUtil.ItemCallback<NotificationDto>() {
        override fun areItemsTheSame(a: NotificationDto, b: NotificationDto) = a.id == b.id
        override fun areContentsTheSame(a: NotificationDto, b: NotificationDto) = a == b
    }

    companion object {
        private val DATE = DateTimeFormatter.ofPattern("dd-MM-yy")

        /** "29-07-21", as on the Figma cards, in the phone's time zone. */
        fun date(iso: String): String = Instant.parse(iso).atZone(EventFormat.zone()).format(DATE)
    }
}
