package com.ebookfrenzy.duvproject.ui.user

import android.os.Bundle
import android.view.View
import android.view.WindowManager
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.GravityCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.drawerlayout.widget.DrawerLayout
import androidx.navigation.NavController
import androidx.navigation.findNavController
import androidx.navigation.ui.AppBarConfiguration
import androidx.navigation.ui.navigateUp
import androidx.navigation.ui.setupActionBarWithNavController
import androidx.navigation.ui.setupWithNavController
import com.ebookfrenzy.duvproject.R
import com.ebookfrenzy.duvproject.databinding.ActivityUserAccountBinding
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.ebookfrenzy.duvproject.ui.common.LoadingOverlay
import com.ebookfrenzy.duvproject.ui.common.LogoutViewModel
import com.ebookfrenzy.duvproject.ui.common.collectWhenStarted
import com.ebookfrenzy.duvproject.ui.common.openLogin
import com.ebookfrenzy.duvproject.data.local.TokenStore
import com.ebookfrenzy.duvproject.ui.user.notifications.UnreadCountViewModel
import androidx.appcompat.app.AlertDialog
import com.ebookfrenzy.duvproject.ui.common.SwitchAccountViewModel
import com.ebookfrenzy.duvproject.ui.common.openHome
import com.ebookfrenzy.duvproject.ui.entertainer.setup.showSnackbar
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class UserAccountActivity : AppCompatActivity() {

    private lateinit var binding: ActivityUserAccountBinding
    private lateinit var appBarConfiguration: AppBarConfiguration
    private lateinit var listener: NavController.OnDestinationChangedListener
    private val logoutViewModel: LogoutViewModel by viewModels()
    private val switchViewModel: SwitchAccountViewModel by viewModels()
    private val unreadCount: UnreadCountViewModel by viewModels()
    private val loader by lazy { LoadingOverlay(this) }

    @Inject lateinit var tokenStore: TokenStore


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // set status bar color
        window?.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
        window?.clearFlags(WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS)
        window?.statusBarColor = resources?.getColor(com.ebookfrenzy.duvproject.R.color.white)!!
        window?.decorView?.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR


        binding = ActivityUserAccountBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.userAccountToolbar)
        showGreeting()


        val drawerLayout: DrawerLayout = binding.drawerLayout
        val bottomNavView: BottomNavigationView = binding.navigationView
        val navController: NavController =
            findNavController(R.id.nav_host_fragment_activity_user_account)
        // Home and the Settings tab are top level: the app bar shows the menu button there, not a back arrow.
        appBarConfiguration = AppBarConfiguration(setOf(R.id.navigation_home, R.id.nav_settings), drawerLayout)
        supportActionBar?.setHomeAsUpIndicator(R.drawable.hamburger_menu)

        setupActionBarWithNavController(navController, appBarConfiguration)
        bottomNavView.setupWithNavController(navController)
        // My Events screens draw their own Figma header (back arrow + title), so the app bar and tabs step aside.
        val ownHeader = setOf(
            R.id.myEventsFragment, R.id.eventDetailFragment, R.id.addEventFragment,
            R.id.hireEntertainersFragment, R.id.hireResultsFragment, R.id.hireProfileFragment,
            R.id.requestsFragment, R.id.requestDetailFragment,
            R.id.paymentCheckoutFragment, R.id.paymentHistoryFragment, R.id.paymentReceiptFragment,
            R.id.leaveReviewFragment, R.id.reviewEntertainerFragment,
            R.id.navigation_notifications,
            R.id.editProfileFragment, R.id.inviteFriendsFragment,
            R.id.publicEventsFragment, R.id.addPublicEventFragment, R.id.publicEventDetailFragment,
            R.id.auctionsFragment2, R.id.auctionDetailFragment,
        )
        val barPadding = binding.container.paddingTop
        // Bell: opens Notifications; the red dot shows only when something is unread.
        binding.notificationBell.setOnClickListener { navController.navigate(R.id.navigation_notifications) }
        collectWhenStarted(unreadCount.unread) { unread ->
            binding.notificationBell.setImageResource(
                if (unread > 0) R.drawable.notification_bell_icon else R.drawable.notification_bell_plain,
            )
            binding.notificationBell.contentDescription = if (unread > 0) {
                getString(R.string.notifications_bell_unread, unread.toInt())
            } else {
                getString(R.string.notifications_bell)
            }
        }
        navController.addOnDestinationChangedListener { _, destination, _ ->
            val showBars = destination.id !in ownHeader
            if (showBars) {
                unreadCount.refresh()
                showGreeting() // the name may have changed in Edit Profile
            }
            binding.appBarUser.isVisible = showBars
            bottomNavView.isVisible = showBars
            binding.container.updatePadding(top = if (showBars) barPadding else 0)
        }
        setUpDrawer(drawerLayout, navController)
        showDrawerName(drawerLayout)

        collectWhenStarted(logoutViewModel.isLoading) { loader.setLoading(it) }
        collectWhenStarted(logoutViewModel.loggedOut) { openLogin() }
        collectWhenStarted(switchViewModel.switching) { loader.setLoading(it) }
        collectWhenStarted(switchViewModel.switched) { entertainer -> openHome(entertainer) }
        collectWhenStarted(switchViewModel.errors) { showSnackbar(it) }
    }

    /**
     * "Switch to Entertainer Account". Someone who signed up to hire gets the entertainer side added after saying
     * yes; their user side stays, and the entertainer drawer switches back.
     */
    private fun switchToEntertainer() {
        if (!switchViewModel.needsEntertainerRole) return switchViewModel.switchToEntertainer()
        AlertDialog.Builder(this)
            .setTitle(R.string.switch_become_title)
            .setMessage(R.string.switch_become_message)
            .setPositiveButton(R.string.switch_become_yes) { _, _ -> switchViewModel.switchToEntertainer() }
            .setNegativeButton(R.string.switch_become_no, null)
            .show()
    }

    /** Drawer built from the Figma "User > Menu" frame (layout/drawer_user.xml). */
    private fun showGreeting() {
        binding.userGreeting.text = tokenStore.firstName?.takeIf { it.isNotBlank() }
            ?.let { getString(R.string.home_hello, it) } ?: getString(R.string.home_hello_plain)
    }

    /** The drawer header shows the signed-in name; refreshed as the drawer opens, so Edit Profile changes show. */
    private fun showDrawerName(drawerLayout: DrawerLayout) {
        fun show() { binding.drawer.drawerName.text = tokenStore.fullName.orEmpty() }
        show()
        drawerLayout.addDrawerListener(object : DrawerLayout.SimpleDrawerListener() {
            override fun onDrawerStateChanged(newState: Int) {
                if (newState != DrawerLayout.STATE_IDLE && !drawerLayout.isDrawerOpen(GravityCompat.START)) show()
            }
        })
    }

    private fun setUpDrawer(drawerLayout: DrawerLayout, navController: NavController) = with(binding.drawer) {
        fun closeAnd(action: () -> Unit) = View.OnClickListener {
            drawerLayout.closeDrawer(GravityCompat.START)
            action()
        }
        drawerClose.setOnClickListener { drawerLayout.closeDrawer(GravityCompat.START) }
        drawerDashboard.setOnClickListener(closeAnd { navController.navigate(R.id.navigation_home) })
        drawerAuctions.setOnClickListener(closeAnd { navController.navigate(R.id.auctionsFragment2) })
        drawerRequests.setOnClickListener(closeAnd { navController.navigate(R.id.requestsFragment) })
        drawerMyEvents.setOnClickListener(closeAnd { navController.navigate(R.id.myEventsFragment) })
        drawerHire.setOnClickListener(closeAnd { navController.navigate(R.id.hireEntertainersFragment) })
        drawerPayments.setOnClickListener(closeAnd { navController.navigate(R.id.paymentHistoryFragment) })
        drawerReview.setOnClickListener(closeAnd { navController.navigate(R.id.leaveReviewFragment) })
        drawerNotifications.setOnClickListener(closeAnd { navController.navigate(R.id.navigation_notifications) })
        drawerLogout.setOnClickListener(closeAnd { logoutViewModel.onLogoutClicked() })
        drawerEditProfile.setOnClickListener(closeAnd { navController.navigate(R.id.editProfileFragment) })
        drawerInvite.setOnClickListener(closeAnd { navController.navigate(R.id.inviteFriendsFragment) })
        drawerPublicEvents.setOnClickListener(closeAnd { navController.navigate(R.id.publicEventsFragment) })
        drawerSwitch.setOnClickListener(closeAnd(::switchToEntertainer))
    }

    /** Back in the app: something may have happened since. */
    override fun onResume() {
        super.onResume()
        unreadCount.refresh()
    }

    override fun onDestroy() {
        loader.hide()
        super.onDestroy()
    }

    override fun onSupportNavigateUp(): Boolean {
        val navController = findNavController(R.id.nav_host_fragment_activity_user_account)
        return navController.navigateUp(appBarConfiguration) || super.onSupportNavigateUp()
    }

//    fun onDestinationChangedListener(){
//        listener = NavController.OnDestinationChangedListener{controller, destination, arguments -> {
//            when(destination.id) {
//                R.id.dashboardFragment -> {
//
//                }
//            }
//
//            }
//        })
//    }

}