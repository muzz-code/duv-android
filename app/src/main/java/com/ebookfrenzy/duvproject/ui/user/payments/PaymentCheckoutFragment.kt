package com.ebookfrenzy.duvproject.ui.user.payments

import android.annotation.SuppressLint
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.core.os.bundleOf
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.NavOptions
import androidx.navigation.fragment.findNavController
import com.ebookfrenzy.duvproject.R
import com.ebookfrenzy.duvproject.databinding.FragmentPaymentCheckoutBinding
import com.ebookfrenzy.duvproject.ui.common.collectWhenStarted
import com.ebookfrenzy.duvproject.ui.common.loadingOverlay
import com.ebookfrenzy.duvproject.ui.entertainer.setup.showSnackbar
import com.ebookfrenzy.duvproject.ui.user.myevents.EventMessage
import dagger.hilt.android.AndroidEntryPoint

/**
 * Pay Now: Paystack's checkout page in a WebView. When Paystack sends the user to the callback URL, the backend
 * confirms the payment and the receipt opens. Card details are typed into Paystack's page, never into the app.
 */
@AndroidEntryPoint
class PaymentCheckoutFragment : Fragment() {

    private var _binding: FragmentPaymentCheckoutBinding? = null
    private val binding get() = _binding!!
    private val viewModel: CheckoutViewModel by viewModels()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentPaymentCheckoutBinding.inflate(inflater, container, false)
        return binding.root
    }

    @SuppressLint("SetJavaScriptEnabled") // Paystack's checkout needs JavaScript.
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val loader = loadingOverlay()
        binding.setupHeader.setupHeaderTitle.setText(R.string.payments_checkout_title)
        binding.setupHeader.setupBack.setOnClickListener {
            // Leaving early: check anyway, in case the payment went through before the page redirected.
            if (viewModel.checkout.value != null) viewModel.verify() else findNavController().navigateUp()
        }
        with(binding.checkoutWeb) {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                    val callback = viewModel.checkout.value?.callbackUrl ?: return false
                    if (!request.url.toString().startsWith(callback)) return false
                    viewModel.verify()
                    return true
                }

                override fun onPageFinished(view: WebView, url: String) {
                    _binding?.checkoutProgress?.isVisible = false
                }
            }
        }
        collectWhenStarted(viewModel.checkout) { checkout ->
            if (checkout != null && binding.checkoutWeb.url == null) binding.checkoutWeb.loadUrl(checkout.authorizationUrl)
        }
        collectWhenStarted(viewModel.verifying, loader::setLoading)
        collectWhenStarted(viewModel.paid) { payment ->
            requireActivity().showSnackbar(R.string.payments_paid)
            findNavController().navigate(
                R.id.paymentReceiptFragment,
                bundleOf(PaymentReceiptFragment.ARG_PAYMENT_ID to payment.id),
                NavOptions.Builder().setPopUpTo(R.id.paymentCheckoutFragment, true).build(),
            )
        }
        collectWhenStarted(viewModel.failed) { message ->
            when (message) {
                is EventMessage.Res -> requireActivity().showSnackbar(message.text)
                is EventMessage.Text -> requireActivity().showSnackbar(message.text)
            }
            findNavController().navigateUp()
        }
        viewModel.start(requireArguments().getLong(ARG_REQUEST_ID))
    }

    override fun onDestroyView() {
        binding.checkoutWeb.destroy()
        super.onDestroyView()
        _binding = null
    }

    companion object {
        const val ARG_REQUEST_ID = "requestId"
    }
}
