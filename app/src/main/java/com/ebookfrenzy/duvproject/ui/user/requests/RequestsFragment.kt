package com.ebookfrenzy.duvproject.ui.user.requests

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
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.ebookfrenzy.duvproject.R
import com.ebookfrenzy.duvproject.databinding.FragmentRequestsBinding
import com.ebookfrenzy.duvproject.ui.common.collectWhenStarted
import com.ebookfrenzy.duvproject.ui.entertainer.setup.showSnackbar
import com.ebookfrenzy.duvproject.ui.user.hire.EntertainerPhotos
import com.ebookfrenzy.duvproject.ui.user.myevents.EventMessage
import dagger.hilt.android.AndroidEntryPoint

/** Figma "User > Request": the user's hire requests as two-column cards, or the empty state with + to hire. */
@AndroidEntryPoint
class RequestsFragment : Fragment() {

    private var _binding: FragmentRequestsBinding? = null
    private val binding get() = _binding!!
    private val viewModel: RequestsViewModel by viewModels()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentRequestsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val adapter = RequestCardAdapter(
            scope = viewLifecycleOwner.lifecycleScope,
            loadPhoto = { path, size -> EntertainerPhotos.load(viewModel.repository, path, size) },
            onOpen = { request ->
                findNavController().navigate(R.id.requestDetailFragment, bundleOf(RequestDetailFragment.ARG_REQUEST_ID to request.id))
            },
        )
        with(binding) {
            setupHeader.setupHeaderTitle.setText(R.string.requests_title)
            setupHeader.setupBack.setOnClickListener { findNavController().navigateUp() }
            requestsList.layoutManager = GridLayoutManager(requireContext(), COLUMNS)
            requestsList.addItemDecoration(Gap(resources.getDimensionPixelSize(R.dimen.events_card_gap)))
            requestsList.adapter = adapter
            requestsRefresh.setColorSchemeResources(R.color.setup_button)
            requestsRefresh.setOnRefreshListener { viewModel.load() }
            requestsAdd.setOnClickListener { findNavController().navigate(R.id.hireEntertainersFragment) }
        }
        collectWhenStarted(viewModel.state) { state ->
            binding.requestsRefresh.isRefreshing = state.loading && state.requests != null
            val requests = state.requests ?: return@collectWhenStarted
            adapter.submitList(requests)
            binding.requestsEmpty.isVisible = requests.isEmpty()
        }
        collectWhenStarted(viewModel.messages) { message ->
            when (message) {
                is EventMessage.Res -> requireActivity().showSnackbar(message.text)
                is EventMessage.Text -> requireActivity().showSnackbar(message.text)
            }
        }
    }

    /** Back from a request: its status may have changed. */
    override fun onResume() {
        super.onResume()
        viewModel.load()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private class Gap(private val gap: Int) : RecyclerView.ItemDecoration() {
        override fun getItemOffsets(out: Rect, view: View, parent: RecyclerView, state: RecyclerView.State) {
            val position = parent.getChildAdapterPosition(view)
            if (position == RecyclerView.NO_POSITION) return
            val col = position % COLUMNS
            out.left = gap * col / COLUMNS
            out.right = gap - gap * (col + 1) / COLUMNS
            if (position >= COLUMNS) out.top = gap
        }
    }

    private companion object {
        const val COLUMNS = 2
    }
}
