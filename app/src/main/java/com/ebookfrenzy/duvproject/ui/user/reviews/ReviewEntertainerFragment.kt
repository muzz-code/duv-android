package com.ebookfrenzy.duvproject.ui.user.reviews

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import com.ebookfrenzy.duvproject.R
import com.ebookfrenzy.duvproject.databinding.FragmentReviewEntertainerBinding
import com.ebookfrenzy.duvproject.ui.common.collectWhenStarted
import com.ebookfrenzy.duvproject.ui.common.loadingOverlay
import com.ebookfrenzy.duvproject.ui.entertainer.setup.showSnackbar
import com.ebookfrenzy.duvproject.ui.user.myevents.EventMessage
import com.ebookfrenzy.duvproject.ui.user.requests.RequestText
import dagger.hilt.android.AndroidEntryPoint

/** Figma "User > Review Entertainer": rate Professionalism, Accommodating, Overall Talent and Recommend. */
@AndroidEntryPoint
class ReviewEntertainerFragment : Fragment() {

    private var _binding: FragmentReviewEntertainerBinding? = null
    private val binding get() = _binding!!
    private val viewModel: ReviewEntertainerViewModel by viewModels()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentReviewEntertainerBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val loader = loadingOverlay()
        with(binding) {
            setupHeader.setupHeaderTitle.setText(R.string.review_title)
            setupHeader.setupBack.setOnClickListener { findNavController().navigateUp() }
            reviewProfessionalism.label = getString(R.string.review_professionalism)
            reviewAccommodating.label = getString(R.string.review_accommodating)
            reviewOverall.label = getString(R.string.review_overall_talent)
            reviewRecommend.label = getString(R.string.review_recommend)
            reviewSubmit.setOnClickListener {
                viewModel.submit(
                    reviewProfessionalism.rating, reviewAccommodating.rating, reviewOverall.rating, reviewRecommend.rating,
                    reviewComment.text.toString(),
                )
            }
        }
        collectWhenStarted(viewModel.state) { state ->
            loader.setLoading(state.loading)
            state.photo?.let(binding.reviewPhoto::setImageBitmap)
            val request = state.request ?: return@collectWhenStarted
            binding.reviewContent.visibility = View.VISIBLE
            binding.reviewName.text = RequestText.name(request)
            binding.reviewLine.text = reviewLine(request) { type, event, date -> getString(R.string.reviews_line, type, event, date) }
        }
        collectWhenStarted(viewModel.messages) { message ->
            when (message) {
                is EventMessage.Res -> requireActivity().showSnackbar(message.text)
                is EventMessage.Text -> requireActivity().showSnackbar(message.text)
            }
        }
        collectWhenStarted(viewModel.done) { name ->
            requireActivity().showSnackbar(getString(R.string.review_thanks, name))
            findNavController().navigateUp()
        }
        viewModel.load(requireArguments().getLong(ARG_REQUEST_ID), resources.getDimensionPixelSize(R.dimen.review_photo))
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        const val ARG_REQUEST_ID = "requestId"
    }
}
