package com.ebookfrenzy.duvproject.ui.user.reviews

import android.graphics.Rect
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.os.bundleOf
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.ebookfrenzy.duvproject.R
import com.ebookfrenzy.duvproject.data.remote.dto.HireRequestDto
import com.ebookfrenzy.duvproject.databinding.FragmentLeaveReviewBinding
import com.ebookfrenzy.duvproject.databinding.ItemReviewCardBinding
import com.ebookfrenzy.duvproject.ui.common.collectWhenStarted
import com.ebookfrenzy.duvproject.ui.entertainer.setup.showSnackbar
import com.ebookfrenzy.duvproject.ui.user.hire.EntertainerPhotos
import com.ebookfrenzy.duvproject.ui.user.myevents.EventMessage
import com.ebookfrenzy.duvproject.ui.user.requests.RequestText
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Figma "User > Leave A Review": completed bookings to rate, each with Rate Now. */
@AndroidEntryPoint
class LeaveReviewFragment : Fragment() {

    private var _binding: FragmentLeaveReviewBinding? = null
    private val binding get() = _binding!!
    private val viewModel: LeaveReviewViewModel by viewModels()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentLeaveReviewBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val adapter = Adapter { request ->
            findNavController().navigate(R.id.reviewEntertainerFragment, bundleOf(ReviewEntertainerFragment.ARG_REQUEST_ID to request.id))
        }
        with(binding) {
            setupHeader.setupHeaderTitle.setText(R.string.reviews_title)
            setupHeader.setupBack.setOnClickListener { findNavController().navigateUp() }
            reviewsList.layoutManager = GridLayoutManager(requireContext(), 2)
            val gap = resources.getDimensionPixelSize(R.dimen.events_card_gap)
            reviewsList.addItemDecoration(object : RecyclerView.ItemDecoration() {
                override fun getItemOffsets(out: Rect, v: View, parent: RecyclerView, state: RecyclerView.State) {
                    val position = parent.getChildAdapterPosition(v)
                    if (position == RecyclerView.NO_POSITION) return
                    val col = position % 2
                    out.left = gap * col / 2
                    out.right = gap - gap * (col + 1) / 2
                    if (position >= 2) out.top = gap
                }
            })
            reviewsList.adapter = adapter
            reviewsRefresh.setColorSchemeResources(R.color.setup_button)
            reviewsRefresh.setOnRefreshListener { viewModel.load() }
        }
        collectWhenStarted(viewModel.state) { state ->
            binding.reviewsRefresh.isRefreshing = state.loading && state.pending != null
            val pending = state.pending ?: return@collectWhenStarted
            adapter.submitList(pending)
            binding.reviewsEmpty.isVisible = pending.isEmpty()
        }
        collectWhenStarted(viewModel.messages) { message ->
            when (message) {
                is EventMessage.Res -> requireActivity().showSnackbar(message.text)
                is EventMessage.Text -> requireActivity().showSnackbar(message.text)
            }
        }
    }

    /** Back from reviewing: that booking drops off the list. */
    override fun onResume() {
        super.onResume()
        viewModel.load()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private inner class Adapter(private val onRate: (HireRequestDto) -> Unit) :
        ListAdapter<HireRequestDto, Adapter.Holder>(Diff) {

        inner class Holder(val binding: ItemReviewCardBinding) : RecyclerView.ViewHolder(binding.root) {
            var photoJob: Job? = null
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            Holder(ItemReviewCardBinding.inflate(LayoutInflater.from(parent.context), parent, false))

        override fun onBindViewHolder(holder: Holder, position: Int) = with(holder.binding) {
            val request = getItem(position)
            val context = root.context
            reviewCardEvent.text = request.event.title
            reviewCardName.text = RequestText.name(request)
            reviewCardLine.text = reviewLine(request) { type, event, date -> context.getString(R.string.reviews_line, type, event, date) }
            reviewCardRate.setOnClickListener { onRate(request) }
            reviewCardRate.contentDescription = "${context.getString(R.string.reviews_rate_now)} ${reviewCardName.text}"
            reviewCardPhoto.setImageResource(R.drawable.img_setup_photo_placeholder)
            holder.photoJob?.cancel()
            val path = request.entertainer.photoUrl ?: return@with
            val size = context.resources.getDimensionPixelSize(R.dimen.reviews_card_photo)
            holder.photoJob = viewLifecycleOwner.lifecycleScope.launch {
                EntertainerPhotos.load(viewModel.hire, path, size)?.let(reviewCardPhoto::setImageBitmap)
            }
        }
    }

    private object Diff : DiffUtil.ItemCallback<HireRequestDto>() {
        override fun areItemsTheSame(a: HireRequestDto, b: HireRequestDto) = a.id == b.id
        override fun areContentsTheSame(a: HireRequestDto, b: HireRequestDto) = a == b
    }
}
