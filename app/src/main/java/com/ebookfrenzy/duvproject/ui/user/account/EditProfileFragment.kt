package com.ebookfrenzy.duvproject.ui.user.account

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.ebookfrenzy.duvproject.R
import com.ebookfrenzy.duvproject.databinding.FragmentEditProfileBinding
import com.ebookfrenzy.duvproject.ui.common.collectWhenStarted
import com.ebookfrenzy.duvproject.ui.common.loadingOverlay
import com.ebookfrenzy.duvproject.ui.entertainer.setup.compressForUpload
import com.ebookfrenzy.duvproject.ui.entertainer.setup.showSnackbar
import com.ebookfrenzy.duvproject.ui.user.myevents.EventMessage
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Figma "User > Edit Profile": photo, name and phones, and an optional password change. */
@AndroidEntryPoint
class EditProfileFragment : Fragment() {

    private var _binding: FragmentEditProfileBinding? = null
    private val binding get() = _binding!!
    private val viewModel: EditProfileViewModel by viewModels()
    private val photoSize get() = resources.getDimensionPixelSize(R.dimen.setup_photo_size)

    /** System photo picker: no storage permission needed. */
    private val pickPhoto = registerForActivityResult(PickVisualMedia()) { uri ->
        if (uri == null) return@registerForActivityResult
        val context = requireContext().applicationContext
        viewLifecycleOwner.lifecycleScope.launch {
            val jpeg = withContext(Dispatchers.IO) { compressForUpload(context, uri) }
            if (jpeg == null) requireActivity().showSnackbar(R.string.setup_photo_failed)
            else viewModel.uploadPhoto(jpeg, photoSize)
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentEditProfileBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val loader = loadingOverlay()
        with(binding) {
            setupHeader.setupHeaderTitle.setText(R.string.profile_title)
            setupHeader.setupBack.setOnClickListener { findNavController().navigateUp() }
            profilePhotoFrame.setOnClickListener { pickPhoto.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) }
            profileUpdate.setOnClickListener {
                viewModel.save(
                    ProfileForm(
                        firstName = profileFirstName.text.toString(),
                        lastName = profileLastName.text.toString(),
                        phone = profilePhone.text.toString(),
                        alternatePhone = profileAltPhone.text.toString(),
                        oldPassword = profileOldPassword.text.toString(),
                        newPassword = profileNewPassword.text.toString(),
                        confirmPassword = profileConfirmPassword.text.toString(),
                    ),
                )
            }
        }
        collectWhenStarted(viewModel.state) { state ->
            loader.setLoading(state.loading)
            state.photo?.let(binding.profilePhoto::setImageBitmap)
            val user = state.user ?: return@collectWhenStarted
            if (!viewModel.prefilled) {
                with(binding) {
                    profileFirstName.setText(user.firstName)
                    profileLastName.setText(user.lastName)
                    profilePhone.setText(user.phone)
                    profileAltPhone.setText(user.alternatePhone)
                }
                viewModel.prefilled = true
            }
        }
        collectWhenStarted(viewModel.saved) {
            with(binding) {
                profileOldPassword.text = null
                profileNewPassword.text = null
                profileConfirmPassword.text = null
            }
        }
        collectWhenStarted(viewModel.messages) { message ->
            when (message) {
                is EventMessage.Res -> requireActivity().showSnackbar(message.text)
                is EventMessage.Text -> requireActivity().showSnackbar(message.text)
            }
        }
        viewModel.load(photoSize)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
