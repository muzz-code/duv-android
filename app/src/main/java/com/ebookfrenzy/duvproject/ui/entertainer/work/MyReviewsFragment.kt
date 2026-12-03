package com.ebookfrenzy.duvproject.ui.entertainer.work

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.ebookfrenzy.duvproject.R
import com.ebookfrenzy.duvproject.data.remote.dto.ReviewDto
import com.ebookfrenzy.duvproject.databinding.FragmentMyReviewsBinding
import com.ebookfrenzy.duvproject.databinding.ItemReviewReceivedBinding
import com.ebookfrenzy.duvproject.ui.common.collectWhenStarted
import com.ebookfrenzy.duvproject.ui.entertainer.setup.showSnackbar
import com.ebookfrenzy.duvproject.ui.user.myevents.EventFormat
import com.ebookfrenzy.duvproject.ui.user.myevents.EventMessage
import dagger.hilt.android.AndroidEntryPoint
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/** Entertainer "Reviews": the average and each review organisers left. */
@AndroidEntryPoint
class MyReviewsFragment : Fragment() {

    private var _binding: FragmentMyReviewsBinding? = null
    private val binding get() = _binding!!
    private val viewModel: MyReviewsViewModel by viewModels()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentMyReviewsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val adapter = Adapter()
        with(binding) {
            setupHeader.setupHeaderTitle.setText(R.string.my_reviews_title)
            setupHeader.setupBack.setOnClickListener { findNavController().navigateUp() }
            reviewsList.layoutManager = LinearLayoutManager(requireContext())
            reviewsList.adapter = adapter
            reviewsRefresh.setColorSchemeResources(R.color.setup_button)
            reviewsRefresh.setOnRefreshListener { viewModel.load() }
        }
        collectWhenStarted(viewModel.state) { state ->
            binding.reviewsRefresh.isRefreshing = state.loading && state.reviews != null
            val reviews = state.reviews ?: return@collectWhenStarted
            adapter.submitList(reviews)
            binding.reviewsContent.isVisible = reviews.isNotEmpty()
            binding.reviewsEmpty.isVisible = reviews.isEmpty()
            state.average?.let { average ->
                binding.reviewsAverage.text = getString(R.string.my_reviews_average, average)
                binding.reviewsAverageStars.text = stars(average.roundToInt())
                binding.reviewsAverageStars.contentDescription =
                    getString(R.string.my_reviews_stars_description, average.roundToInt())
                binding.reviewsCount.text = resources.getQuantityString(R.plurals.my_reviews_count, reviews.size, reviews.size)
            }
        }
        collectWhenStarted(viewModel.messages) { message ->
            when (message) {
                is EventMessage.Res -> requireActivity().showSnackbar(message.text)
                is EventMessage.Text -> requireActivity().showSnackbar(message.text)
            }
        }
        viewModel.load()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private class Adapter : ListAdapter<ReviewDto, Adapter.Holder>(Diff) {
        class Holder(val binding: ItemReviewReceivedBinding) : RecyclerView.ViewHolder(binding.root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            Holder(ItemReviewReceivedBinding.inflate(LayoutInflater.from(parent.context), parent, false))

        override fun onBindViewHolder(holder: Holder, position: Int) = with(holder.binding) {
            val review = getItem(position)
            val context = root.context
            reviewStars.text = stars(review.rating)
            reviewStars.contentDescription = context.getString(R.string.my_reviews_stars_description, review.rating)
            reviewDate.text = review.createdAt?.let { Instant.parse(it).atZone(EventFormat.zone()).format(DATE) }
            reviewName.text = review.reviewerName ?: context.getString(R.string.my_reviews_anonymous)
            val p = review.professionalism
            val a = review.accommodating
            val t = review.overallTalent
            val r = review.recommend
            reviewCategories.isVisible = p != null && a != null && t != null && r != null
            if (p != null && a != null && t != null && r != null) {
                reviewCategories.text = context.getString(R.string.my_reviews_categories, p, a, t, r)
            }
            reviewComment.text = review.comment
            reviewComment.isVisible = !review.comment.isNullOrBlank()
        }

        private object Diff : DiffUtil.ItemCallback<ReviewDto>() {
            override fun areItemsTheSame(a: ReviewDto, b: ReviewDto) = a.id == b.id
            override fun areContentsTheSame(a: ReviewDto, b: ReviewDto) = a == b
        }
    }

    companion object {
        private val DATE = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.ENGLISH)

        /** "★★★★☆" for 4. */
        fun stars(rating: Int): String = "★".repeat(rating.coerceIn(0, 5)) + "☆".repeat(5 - rating.coerceIn(0, 5))
    }
}
