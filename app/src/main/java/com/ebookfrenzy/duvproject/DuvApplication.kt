package com.ebookfrenzy.duvproject

import android.app.Application
import com.ebookfrenzy.duvproject.data.remote.ServerAddress
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import kotlin.concurrent.thread

/** Entry point for Hilt dependency injection. */
@HiltAndroidApp
class DuvApplication : Application() {

    @Inject lateinit var serverAddress: ServerAddress

    override fun onCreate() {
        super.onCreate()
        // Test builds: pick up the test server's latest address early, before the first screen calls the API.
        if (serverAddress.enabled) thread(name = "server-address") { serverAddress.refresh() }
    }
}
