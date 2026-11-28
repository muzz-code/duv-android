package com.ebookfrenzy.duvproject.ui.user.settings

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import com.ebookfrenzy.duvproject.BuildConfig
import com.ebookfrenzy.duvproject.R
import com.ebookfrenzy.duvproject.databinding.DialogDeleteAccountBinding
import com.ebookfrenzy.duvproject.databinding.FragmentSettingsBinding
import com.ebookfrenzy.duvproject.ui.common.collectWhenStarted
import com.ebookfrenzy.duvproject.ui.common.loadingOverlay
import com.ebookfrenzy.duvproject.ui.common.openLogin
import com.ebookfrenzy.duvproject.ui.entertainer.setup.showSnackbar
import com.ebookfrenzy.duvproject.ui.user.myevents.EventMessage
import dagger.hilt.android.AndroidEntryPoint

/** The Settings tab: Help (support email, terms, privacy), the app version, and "Delete my account". */
@AndroidEntryPoint
class SettingsFragment : Fragment() {

    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!
    private val viewModel: SettingsViewModel by viewModels()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val loader = loadingOverlay()
        val terms = getString(R.string.settings_terms_url)
        val privacy = getString(R.string.settings_privacy_url)
        with(binding) {
            settingsContact.setOnClickListener { emailSupport() }
            // Links without an address yet are hidden rather than broken.
            settingsContactDivider.root.isVisible = terms.isNotBlank() || privacy.isNotBlank()
            settingsTerms.isVisible = terms.isNotBlank()
            settingsTermsDivider.isVisible = terms.isNotBlank() && privacy.isNotBlank()
            settingsPrivacy.isVisible = privacy.isNotBlank()
            settingsTerms.setOnClickListener { open(Intent(Intent.ACTION_VIEW, Uri.parse(terms))) }
            settingsPrivacy.setOnClickListener { open(Intent(Intent.ACTION_VIEW, Uri.parse(privacy))) }
            settingsVersion.text = BuildConfig.VERSION_NAME
            settingsDelete.setOnClickListener { confirmDelete() }
        }
        collectWhenStarted(viewModel.deleting, loader::setLoading)
        collectWhenStarted(viewModel.deleted) {
            Toast.makeText(requireContext(), R.string.settings_deleted, Toast.LENGTH_LONG).show()
            requireActivity().openLogin()
        }
        collectWhenStarted(viewModel.messages) { message ->
            when (message) {
                is EventMessage.Res -> requireActivity().showSnackbar(message.text)
                is EventMessage.Text -> requireActivity().showSnackbar(message.text)
            }
        }
    }

    private fun emailSupport() = open(
        Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:" + getString(R.string.settings_support_email)))
            .putExtra(Intent.EXTRA_SUBJECT, getString(R.string.settings_contact_subject)),
    )

    private fun open(intent: Intent) {
        try {
            startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            requireActivity().showSnackbar(R.string.settings_no_app)
        }
    }

    /** Asks for the password, which the backend checks before deleting anything. */
    private fun confirmDelete() {
        val box = DialogDeleteAccountBinding.inflate(layoutInflater)
        AlertDialog.Builder(requireContext())
            .setTitle(R.string.settings_delete_title)
            .setMessage(R.string.settings_delete_message)
            .setView(box.root)
            .setPositiveButton(R.string.settings_delete_yes) { _, _ ->
                viewModel.deleteAccount(box.deletePassword.text?.toString().orEmpty())
            }
            .setNegativeButton(R.string.settings_delete_no, null)
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
