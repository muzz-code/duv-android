package com.ebookfrenzy.duvproject.ui.entertainer.gigs

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.os.bundleOf
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.ebookfrenzy.duvproject.R
import com.ebookfrenzy.duvproject.databinding.FragmentGigRequestsBinding
import com.ebookfrenzy.duvproject.ui.common.collectWhenStarted
import com.ebookfrenzy.duvproject.ui.entertainer.setup.showSnackbar
import com.ebookfrenzy.duvproject.ui.user.myevents.EventMessage
import dagger.hilt.android.AndroidEntryPoint

/** Entertainer "Requests": what organisers asked them to do, new ones to answer first. */
@AndroidEntryPoint
class GigRequestsFragment : Fragment() {

    private var _binding: FragmentGigRequestsBinding? = null
    private val binding get() = _binding!!
    private val viewModel: GigRequestsViewModel by viewModels()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentGigRequestsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val adapter = GigCardAdapter { request ->
            findNavController().navigate(R.id.gigDetailFragment, bundleOf(GigDetailFragment.ARG_REQUEST_ID to request.id))
        }
        with(binding) {
            setupHeader.setupHeaderTitle.setText(R.string.gigs_title)
            setupHeader.setupBack.setOnClickListener { findNavController().navigateUp() }
            gigsList.layoutManager = LinearLayoutManager(requireContext())
            gigsList.adapter = adapter
            gigsRefresh.setColorSchemeResources(R.color.setup_button)
            gigsRefresh.setOnRefreshListener { viewModel.load() }
        }
        collectWhenStarted(viewModel.state) { state ->
            binding.gigsRefresh.isRefreshing = state.loading && state.requests != null
            val requests = state.requests ?: return@collectWhenStarted
            adapter.submitList(requests)
            binding.gigsEmpty.isVisible = requests.isEmpty()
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
}
