package com.ebookfrenzy.duvproject.ui.user.account

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import com.ebookfrenzy.duvproject.R
import com.ebookfrenzy.duvproject.databinding.FragmentInviteFriendsBinding
import com.ebookfrenzy.duvproject.ui.common.collectWhenStarted
import com.ebookfrenzy.duvproject.ui.entertainer.setup.pickOneOf
import com.ebookfrenzy.duvproject.ui.entertainer.setup.showSnackbar
import com.ebookfrenzy.duvproject.ui.user.myevents.EventMessage
import dagger.hilt.android.AndroidEntryPoint

/**
 * Figma "User > Invite Friends": share the user's referral code through an app (or its web share page when the app
 * isn't installed), or invite a friend by email as an event organiser or an entertainer.
 */
@AndroidEntryPoint
class InviteFriendsFragment : Fragment() {

    private var _binding: FragmentInviteFriendsBinding? = null
    private val binding get() = _binding!!
    private val viewModel: InviteViewModel by viewModels()

    /** Share target: app package, and a web share URL (with %s for the message) when the app isn't installed. */
    private data class Target(val name: String, val pkg: String, val web: String)

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentInviteFriendsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val asLabels = listOf(getString(R.string.invite_as_user), getString(R.string.invite_as_entertainer))
        with(binding) {
            setupHeader.setupHeaderTitle.setText(R.string.invite_title)
            setupHeader.setupBack.setOnClickListener { findNavController().navigateUp() }
            mapOf(
                inviteFacebook to Target("Facebook", "com.facebook.katana", "https://www.facebook.com/sharer/sharer.php?quote=%s"),
                inviteLinkedin to Target("LinkedIn", "com.linkedin.android", "https://www.linkedin.com/feed/?shareActive=true&text=%s"),
                inviteX to Target("X", "com.twitter.android", "https://twitter.com/intent/tweet?text=%s"),
                inviteTelegram to Target("Telegram", "org.telegram.messenger", "https://t.me/share/url?url=%s"),
                inviteWhatsapp to Target("WhatsApp", "com.whatsapp", "https://wa.me/?text=%s"),
            ).forEach { (tile, target) ->
                tile.contentDescription = getString(R.string.invite_share_on, target.name)
                tile.setOnClickListener { share(target) }
            }
            inviteMail.contentDescription = getString(R.string.invite_share_on, "Email")
            inviteMail.setOnClickListener { shareByEmail() }
            inviteAs.pickOneOf(asLabels)
            inviteSend.setOnClickListener {
                val choice = when (inviteAs.text.toString()) {
                    asLabels[0] -> "USER"
                    asLabels[1] -> "ENTERTAINER"
                    else -> null
                }
                viewModel.invite(inviteEmail.text.toString(), choice)
            }
        }
        collectWhenStarted(viewModel.summary) { summary ->
            binding.inviteCode.isVisible = summary != null
            summary?.let {
                binding.inviteCode.text = getString(R.string.invite_code, it.referralCode, it.invitesSent, it.friendsJoined)
            }
        }
        collectWhenStarted(viewModel.sending) { binding.inviteSend.isEnabled = !it }
        collectWhenStarted(viewModel.sent) { email ->
            requireActivity().showSnackbar(getString(R.string.invite_sent, email))
            binding.inviteEmail.text = null
            binding.inviteAs.text = null
        }
        collectWhenStarted(viewModel.messages) { message ->
            when (message) {
                is EventMessage.Res -> requireActivity().showSnackbar(message.text)
                is EventMessage.Text -> requireActivity().showSnackbar(message.text)
            }
        }
        viewModel.load()
    }

    private fun message(): String = getString(R.string.invite_message, viewModel.summary.value?.referralCode.orEmpty())

    private fun share(target: Target) {
        val text = message()
        val app = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text).setPackage(target.pkg)
        try {
            startActivity(app)
        } catch (e: ActivityNotFoundException) {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(target.web.format(Uri.encode(text)))))
        }
    }

    private fun shareByEmail() {
        val email = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:"))
            .putExtra(Intent.EXTRA_SUBJECT, getString(R.string.invite_subject))
            .putExtra(Intent.EXTRA_TEXT, message())
        try {
            startActivity(email)
        } catch (e: ActivityNotFoundException) {
            startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, message()), null))
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
