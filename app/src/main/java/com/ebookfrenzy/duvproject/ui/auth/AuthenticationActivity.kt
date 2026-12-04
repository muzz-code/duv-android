package com.ebookfrenzy.duvproject.ui.auth

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.ebookfrenzy.duvproject.R
import com.ebookfrenzy.duvproject.ui.entertainer.setup.showSnackbar
import dagger.hilt.android.AndroidEntryPoint

/** Hosts the auth navigation graph (options → login / sign up → forgot password). */
@AndroidEntryPoint
class AuthenticationActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.authentication_activity)
        supportActionBar?.hide()
        if (savedInstanceState == null) {
            intent.getIntExtra(EXTRA_MESSAGE, 0).takeIf { it != 0 }?.let(::showSnackbar)
        }
    }

    companion object {
        /** A string resource to show as a snackbar on arrival, e.g. "Your account has been deleted". */
        const val EXTRA_MESSAGE = "message"
    }
}
