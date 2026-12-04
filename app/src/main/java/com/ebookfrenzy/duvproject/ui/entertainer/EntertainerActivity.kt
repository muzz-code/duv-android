package com.ebookfrenzy.duvproject.ui.entertainer

import com.ebookfrenzy.duvproject.ui.common.LoadingOverlay
import com.ebookfrenzy.duvproject.ui.common.LogoutViewModel
import com.ebookfrenzy.duvproject.ui.common.collectWhenStarted
import com.ebookfrenzy.duvproject.ui.common.openLogin
import com.ebookfrenzy.duvproject.ui.common.setStatusBar
import com.ebookfrenzy.duvproject.data.remote.dto.EntertainerSetupDto
import com.ebookfrenzy.duvproject.ui.entertainer.setup.SetupDashboardViewModel
import com.ebookfrenzy.duvproject.ui.entertainer.setup.SetupOptions
import com.ebookfrenzy.duvproject.ui.entertainer.setup.SetupProgress
import com.ebookfrenzy.duvproject.ui.entertainer.setup.labelFor
import com.ebookfrenzy.duvproject.ui.entertainer.setup.showSnackbar

import android.os.Bundle
import android.view.View
import android.view.WindowManager
import androidx.activity.viewModels
import androidx.appcompat.app.ActionBarDrawerToggle
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.GravityCompat
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import androidx.coordinatorlayout.widget.CoordinatorLayout
import com.google.android.material.appbar.AppBarLayout
import androidx.drawerlayout.widget.DrawerLayout
import androidx.navigation.findNavController
import androidx.navigation.ui.AppBarConfiguration
import androidx.navigation.ui.navigateUp
import androidx.navigation.ui.setupActionBarWithNavController
import androidx.navigation.ui.setupWithNavController
import com.ebookfrenzy.duvproject.R
import com.ebookfrenzy.duvproject.databinding.ActivityUserBinding
import com.ebookfrenzy.duvproject.ui.common.SwitchAccountViewModel
import com.ebookfrenzy.duvproject.ui.common.openHome
import com.ebookfrenzy.duvproject.data.local.TokenStore
import androidx.core.os.bundleOf
import com.ebookfrenzy.duvproject.ui.user.notifications.UnreadCountViewModel
import com.ebookfrenzy.duvproject.ui.user.payments.PaymentHistoryFragment
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class EntertainerActivity : AppCompatActivity() {

    private lateinit var appBarConfiguration: AppBarConfiguration
    private lateinit var binding: ActivityUserBinding
    private val logoutViewModel: LogoutViewModel by viewModels()
    private val switchViewModel: SwitchAccountViewModel by viewModels()
    private val unreadCount: UnreadCountViewModel by viewModels()
    /** The entertainer profile, only to choose the drawer version (set-up or approved) and the type in its header. */
    private val drawerSetup: SetupDashboardViewModel by viewModels()
    private val loader by lazy { LoadingOverlay(this) }
    @Inject lateinit var tokenStore: TokenStore

    /** DUV has approved the account: approved-only parts (full drawer, bottom bar) show. */
    private var approved = false

    /** The current screen when it is one that has the bottom bar, else null. */
    private var bottomNavFor: Int? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // set status bar color
        window?.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
        window?.clearFlags(WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS)
        window?.statusBarColor = resources?.getColor(R.color.white)!!
        window?.decorView?.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR

        binding = ActivityUserBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setSupportActionBar(binding.appBarUser.toolbar)
        // "Hello, Ada" with the signed-in name (it used to say a fixed "Hello, John").
        showGreeting()

        val drawerLayout: DrawerLayout = binding.drawerLayout
        val navController = findNavController(R.id.nav_host_fragment_content_user)
        setUpDrawer(drawerLayout)
        showDrawerName(drawerLayout)

        val actionBarDrawerToggle = ActionBarDrawerToggle(
            this, drawerLayout,
            R.string.navigation_drawer_open, R.string.navigation_drawer_close
        )

        actionBarDrawerToggle.drawerArrowDrawable.color = resources?.getColor(R.color.black)!!

        // Home and Settings are top-level (menu button, no back arrow), like the user side.
        appBarConfiguration = AppBarConfiguration(setOf(R.id.dashboardFragment, R.id.nav_settings), drawerLayout)
        setupActionBarWithNavController(navController, appBarConfiguration)
        // The set-up forms draw their own Figma header (back arrow + title), so the app bar steps aside there.
        val ownHeader = setOf(
            R.id.entertainerProfileFragment, R.id.emergencyContactFragment,
            R.id.gigRequestsFragment, R.id.gigDetailFragment,
            R.id.biddingFragment, R.id.bidFragment,
            R.id.bookingsFragment, R.id.paymentHistoryFragment, R.id.paymentReceiptFragment, R.id.myReviewsFragment,
            R.id.navigation_notifications, R.id.editProfileFragment, R.id.inviteFriendsFragment,
        )
        // Bell: opens Notifications; the red dot shows only when something is unread.
        binding.appBarUser.entertainerProfileAppBarNotificationBellImage.setOnClickListener { navController.navigate(R.id.navigation_notifications) }
        collectWhenStarted(unreadCount.unread) { unread ->
            binding.appBarUser.entertainerProfileAppBarNotificationBellImage.setImageResource(
                if (unread > 0) R.drawable.notification_bell_icon else R.drawable.notification_bell_plain,
            )
            binding.appBarUser.entertainerProfileAppBarNotificationBellImage.contentDescription = if (unread > 0) {
                getString(R.string.notifications_bell_unread, unread.toInt())
            } else {
                getString(R.string.notifications_bell)
            }
        }
        val bottomNav = binding.appBarUser.contentUser.entertainerBottomNav
        bottomNav.setupWithNavController(navController)
        navController.addOnDestinationChangedListener { _, destination, _ ->
            val showAppBar = destination.id !in ownHeader
            // The bottom bar belongs to the approved home and Settings.
            bottomNavFor = destination.id.takeIf { it in BOTTOM_NAV_SCREENS }
            bottomNav.isVisible = approved && bottomNavFor != null
            if (showAppBar) {
                unreadCount.refresh()
                showGreeting() // the name may have changed in Edit Profile
            }
            binding.appBarUser.appBarLayout.isVisible = showAppBar
            // The scrolling-view behaviour keeps the old app-bar offset unless the content is reset too.
            binding.appBarUser.contentUser.root.translationY = 0f
            binding.appBarUser.contentUser.root.updateLayoutParams<CoordinatorLayout.LayoutParams> {
                behavior = if (showAppBar) AppBarLayout.ScrollingViewBehavior() else null
            }
        }
//        navView.setupWithNavController(navController)

        collectWhenStarted(logoutViewModel.isLoading) { loader.setLoading(it) }
        collectWhenStarted(logoutViewModel.loggedOut) { openLogin() }
        collectWhenStarted(switchViewModel.switched) { entertainer -> openHome(entertainer) }
        collectWhenStarted(drawerSetup.setup) { showDrawerVersion(it) }
        drawerSetup.load()
    }

    private fun showGreeting() {
        binding.appBarUser.entertainerProfileAppBarTextView.text = tokenStore.firstName?.takeIf { it.isNotBlank() }
            ?.let { getString(R.string.home_hello, it) } ?: getString(R.string.home_hello_plain)
    }

    /**
     * The drawer header shows the signed-in name; refreshed as the drawer opens, so Edit Profile changes show.
     * The profile is reloaded then too, so the drawer switches to the approved version once DUV approves the account.
     */
    private fun showDrawerName(drawerLayout: DrawerLayout) {
        fun show() { binding.drawer.drawerName.text = tokenStore.fullName.orEmpty() }
        show()
        drawerLayout.addDrawerListener(object : DrawerLayout.SimpleDrawerListener() {
            override fun onDrawerStateChanged(newState: Int) {
                if (newState != DrawerLayout.STATE_IDLE && !drawerLayout.isDrawerOpen(GravityCompat.START)) {
                    show()
                    drawerSetup.load(force = true)
                }
            }
        })
    }

    /**
     * Figma "Drawer – proposed": until DUV approves the account the drawer has only Dashboard (which lists the set-up
     * steps); once approved it adds Requests, Bookings, Auctions, Earnings, Reviews and GEMS, and the header becomes
     * "Ada Obi | DJ". Shows the set-up version until the profile has loaded.
     */
    private fun showDrawerVersion(setup: EntertainerSetupDto?) = with(binding.drawer) {
        approved = setup != null && SetupProgress.from(setup).stage == SetupProgress.Stage.APPROVED
        binding.appBarUser.contentUser.entertainerBottomNav.isVisible = approved && bottomNavFor != null
        val type = setup?.entertainerType?.let { SetupOptions.entertainmentTypes.labelFor(it) ?: it }
        drawerActiveItems.isVisible = approved
        drawerGemsSection.isVisible = approved
        drawerRole.isVisible = !approved
        drawerType.text = type
        drawerType.isVisible = approved && type != null
        drawerTypeDivider.isVisible = drawerType.isVisible
    }

    private fun setUpDrawer(drawerLayout: DrawerLayout) = with(binding.drawer) {
        val navController = findNavController(R.id.nav_host_fragment_content_user)
        fun closeAnd(action: () -> Unit) = View.OnClickListener {
            drawerLayout.closeDrawer(GravityCompat.START)
            action()
        }
        drawerClose.setOnClickListener { drawerLayout.closeDrawer(GravityCompat.START) }
        drawerDashboard.setOnClickListener(closeAnd { navController.navigate(R.id.dashboardFragment) })
        drawerRequests.setOnClickListener(closeAnd { navController.navigate(R.id.gigRequestsFragment) })
        drawerAuctions.setOnClickListener(closeAnd { navController.navigate(R.id.biddingFragment) })
        drawerBookings.setOnClickListener(closeAnd { navController.navigate(R.id.bookingsFragment) })
        drawerEarnings.setOnClickListener(closeAnd {
            navController.navigate(R.id.paymentHistoryFragment, bundleOf(PaymentHistoryFragment.ARG_EARNINGS to true))
        })
        drawerReviews.setOnClickListener(closeAnd { navController.navigate(R.id.myReviewsFragment) })
        // GEMS (Figma): no screens designed yet, so the items say so instead of doing nothing.
        for ((item, label) in listOf(
            drawerBadges to R.string.drawer_badges,
            drawerGallery to R.string.drawer_gallery,
            drawerVideos to R.string.drawer_videos,
        )) {
            // Closes the drawer first: a snackbar on the screen behind it would be hidden.
            item.setOnClickListener(closeAnd { showSnackbar(getString(R.string.drawer_coming_soon, getString(label))) })
        }
        // "Switch to User Account": every account can hire, so this needs no server call. The app remembers it.
        drawerSwitch.setOnClickListener(closeAnd { switchViewModel.switchToUser() })
        drawerLogout.setOnClickListener(closeAnd { logoutViewModel.onLogoutClicked() })
        // The same screens as the user side: the account's name, phones, photo and password, and invites.
        drawerEditProfile.setOnClickListener(closeAnd { navController.navigate(R.id.editProfileFragment) })
        drawerInvite.setOnClickListener(closeAnd { navController.navigate(R.id.inviteFriendsFragment) })
    }

    private companion object {
        val BOTTOM_NAV_SCREENS = setOf(R.id.dashboardFragment, R.id.nav_settings)
    }

    override fun onDestroy() {
        loader.hide()
        super.onDestroy()
    }

    override fun onSupportNavigateUp(): Boolean {
        val navController = findNavController(R.id.nav_host_fragment_content_user)
        return navController.navigateUp(appBarConfiguration) || super.onSupportNavigateUp()
    }

    override fun onResume() {
        super.onResume()
        setStatusBar(R.color.white, darkIcons = true)
    }

}
