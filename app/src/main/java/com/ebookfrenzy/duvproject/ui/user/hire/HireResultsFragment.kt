package com.ebookfrenzy.duvproject.ui.user.hire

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
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.ebookfrenzy.duvproject.R
import com.ebookfrenzy.duvproject.data.remote.dto.EntertainerDto
import com.ebookfrenzy.duvproject.data.repository.EntertainerFilters
import com.ebookfrenzy.duvproject.databinding.FragmentHireResultsBinding
import com.ebookfrenzy.duvproject.databinding.ItemHireEntertainerBinding
import com.ebookfrenzy.duvproject.ui.common.collectWhenStarted
import com.ebookfrenzy.duvproject.ui.common.loadingOverlay
import com.ebookfrenzy.duvproject.ui.entertainer.setup.showSnackbar
import com.ebookfrenzy.duvproject.ui.user.myevents.EventMessage
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Entertainers matching the Recommended choices; tap one to see their profile and hire them. */
@AndroidEntryPoint
class HireResultsFragment : Fragment() {

    private var _binding: FragmentHireResultsBinding? = null
    private val binding get() = _binding!!
    private val viewModel: HireResultsViewModel by viewModels()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentHireResultsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val args = requireArguments()
        val eventId = args.getLong(ARG_EVENT_ID)
        val loader = loadingOverlay()
        val adapter = Adapter { entertainer ->
            findNavController().navigate(
                R.id.hireProfileFragment,
                bundleOf(HireProfileFragment.ARG_ENTERTAINER_ID to entertainer.id, HireProfileFragment.ARG_EVENT_ID to eventId),
            )
        }
        with(binding) {
            setupHeader.setupHeaderTitle.setText(R.string.hire_results_title)
            setupHeader.setupBack.setOnClickListener { findNavController().navigateUp() }
            hireResults.layoutManager = LinearLayoutManager(requireContext())
            hireResults.adapter = adapter
        }
        collectWhenStarted(viewModel.state) { state ->
            loader.setLoading(state.loading)
            val results = state.results ?: return@collectWhenStarted
            adapter.submitList(results)
            binding.hireResultsEmpty.isVisible = results.isEmpty()
        }
        collectWhenStarted(viewModel.messages) { message ->
            when (message) {
                is EventMessage.Res -> requireActivity().showSnackbar(message.text)
                is EventMessage.Text -> requireActivity().showSnackbar(message.text)
            }
        }
        viewModel.search(
            EntertainerFilters(
                type = args.getString(ARG_TYPE),
                state = args.getString(ARG_STATE),
                minPrice = args.getLong(ARG_MIN, -1L).takeIf { it > 0 },
                maxPrice = args.getLong(ARG_MAX, -1L).takeIf { it > 0 },
            ),
        )
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private inner class Adapter(private val onOpen: (EntertainerDto) -> Unit) :
        ListAdapter<EntertainerDto, Adapter.Holder>(Diff) {

        inner class Holder(val binding: ItemHireEntertainerBinding) : RecyclerView.ViewHolder(binding.root) {
            var photoJob: Job? = null
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            Holder(ItemHireEntertainerBinding.inflate(LayoutInflater.from(parent.context), parent, false))

        override fun onBindViewHolder(holder: Holder, position: Int) = with(holder.binding) {
            val entertainer = getItem(position)
            val context = root.context
            hireRowName.text = entertainer.stageName
            hireRowMeta.text = EntertainerText.typeAndPlace(context, entertainer)
            hireRowCharges.text = EntertainerText.charges(context, entertainer)
            hireRowRating.text = EntertainerText.rating(context, entertainer)
            root.setOnClickListener { onOpen(entertainer) }
            root.contentDescription = listOf(hireRowName.text, hireRowMeta.text, hireRowCharges.text, hireRowRating.text)
                .joinToString(", ")
            hireRowPhoto.setImageResource(R.drawable.img_setup_photo_placeholder)
            holder.photoJob?.cancel()
            val path = entertainer.photoUrl ?: return@with
            val size = context.resources.getDimensionPixelSize(R.dimen.hire_row_photo)
            holder.photoJob = viewLifecycleOwner.lifecycleScope.launch {
                EntertainerPhotos.load(viewModel.repository, path, size)?.let(hireRowPhoto::setImageBitmap)
            }
        }
    }

    private object Diff : DiffUtil.ItemCallback<EntertainerDto>() {
        override fun areItemsTheSame(a: EntertainerDto, b: EntertainerDto) = a.id == b.id
        override fun areContentsTheSame(a: EntertainerDto, b: EntertainerDto) = a == b
    }

    companion object {
        const val ARG_EVENT_ID = "eventId"
        const val ARG_TYPE = "type"
        const val ARG_STATE = "state"
        const val ARG_MIN = "minPrice"
        const val ARG_MAX = "maxPrice"
    }
}
