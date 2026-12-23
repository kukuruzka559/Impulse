
package com.example.impulse

import android.os.Bundle
import android.util.Log
import android.view.View
import android.view.inputmethod.InputMethodManager
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.viewModels
import androidx.constraintlayout.widget.ConstraintSet
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.core.widget.doAfterTextChanged
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import android.os.Build
import android.graphics.Color
import com.example.impulse.ui.news.NewsFragment
import com.example.impulse.ui.home.HomeFragment
import androidx.navigation.NavController
import com.example.impulse.ui.chat.ChatFragment
import com.example.impulse.ui.chat.ConversationFragment
import com.example.impulse.ui.map.MapFragment
import com.example.impulse.ui.calendar.CalendarFragment
import androidx.navigation.NavOptions
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.setupWithNavController
import com.example.impulse.databinding.ActivityMainBinding
import com.yandex.mapkit.MapKitFactory
import com.example.impulse.ui.auth.AuthViewModel
import com.example.impulse.ui.ScreenState
import com.example.impulse.ui.images.loadImpulseImage
import kotlinx.coroutines.launch



class MainActivity : AppCompatActivity() {

    private val authViewModel: AuthViewModel by viewModels()

    private lateinit var binding: ActivityMainBinding
    private lateinit var navController: NavController
    private var conversationSearchActive = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        Log.d("NAV_DEBUG", "Клик по avatar1 (ImageView) сработал!")



        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        window.statusBarColor = getColor(com.example.impulse.R.color.status_bar_background)
        WindowInsetsControllerCompat(window, binding.root).isAppearanceLightStatusBars = false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            window.statusBarColor = Color.TRANSPARENT
            ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, insets ->
                binding.statusBarScrim.layoutParams = binding.statusBarScrim.layoutParams.apply {
                    height = insets.getInsets(WindowInsetsCompat.Type.statusBars()).top
                }
                insets
            }
            ViewCompat.requestApplyInsets(binding.root)
        }

        val navHost = supportFragmentManager
            .findFragmentById(R.id.nav_host_fragment) as NavHostFragment

        navController = navHost.navController

        binding.bottomNavigation.setupWithNavController(navController)

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                var hadSession = authViewModel.session.value != null
                launch {
                    authViewModel.state.collect { state ->
                        if (state is ScreenState.Success && navController.currentDestination?.id == R.id.loginFragment) {
                            navController.navigate(
                                R.id.homeFragment,
                                null,
                                NavOptions.Builder().setPopUpTo(R.id.loginFragment, true).build()
                            )
                        }
                    }
                }
                launch {
                    authViewModel.session.collect { user ->
                        if (user != null) {
                            hadSession = true
                            binding.avatar.loadImpulseImage(user.avatarUrl, R.drawable.ic_avatar_placeholder, circleCrop = true)
                        } else {
                            binding.avatar.setImageResource(R.drawable.ic_avatar_placeholder)
                            if (hadSession && navController.currentDestination?.id != R.id.loginFragment) {
                                navController.navigate(
                                    R.id.loginFragment,
                                    null,
                                    NavOptions.Builder().setPopUpTo(R.id.nav_graph, true).build()
                                )
                                hadSession = false
                            }
                        }
                    }
                }
                if (savedInstanceState == null) authViewModel.restoreSession()
            }
        }

        binding.newsSearchInput.doAfterTextChanged { text ->
            val query = text?.toString().orEmpty()
            when (navController.currentDestination?.id) {
                R.id.newsFragment -> (navHost.childFragmentManager.primaryNavigationFragment as? NewsFragment)?.onSearchQueryChanged(query)
                R.id.homeFragment -> (navHost.childFragmentManager.primaryNavigationFragment as? HomeFragment)?.onSearchQueryChanged(query)
                R.id.mapFragment -> (navHost.childFragmentManager.primaryNavigationFragment as? MapFragment)?.onSearchQueryChanged(query)
                R.id.calendarFragment -> (navHost.childFragmentManager.primaryNavigationFragment as? CalendarFragment)?.onSearchQueryChanged(query)
                R.id.chatFragment -> (navHost.childFragmentManager.primaryNavigationFragment as? ChatFragment)?.onSearchQueryChanged(query)
                R.id.conversationFragment -> (navHost.childFragmentManager.primaryNavigationFragment as? ConversationFragment)?.onSearchQueryChanged(query)
            }
        }

        binding.searchButton.setOnClickListener {
            if (navController.currentDestination?.id == R.id.conversationFragment) {
                if (conversationSearchActive) {
                    binding.newsSearchInput.setText("")
                    binding.newsSearchInput.clearFocus()
                    (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager)
                        .hideSoftInputFromWindow(binding.newsSearchInput.windowToken, 0)
                    conversationSearchActive = false
                } else {
                    conversationSearchActive = true
                }
                updateToolbar(R.id.conversationFragment, navHost)
                if (!conversationSearchActive) return@setOnClickListener
            }
            if (navController.currentDestination?.id in setOf(R.id.newsFragment, R.id.homeFragment, R.id.mapFragment, R.id.calendarFragment, R.id.chatFragment, R.id.conversationFragment)) {
                binding.newsSearchInput.requestFocus()
                binding.newsSearchInput.setSelection(binding.newsSearchInput.text?.length ?: 0)
                val inputMethod = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
                inputMethod.showSoftInput(binding.newsSearchInput, 0)
            }
        }
        binding.conversationToolbarHeader.setOnClickListener {
            (navHost.childFragmentManager.primaryNavigationFragment as? ConversationFragment)?.onConversationTitleClicked()
        }
        binding.mapFilterButton.setOnClickListener {
            if (navController.currentDestination?.id == R.id.mapFragment) {
                (navHost.childFragmentManager.primaryNavigationFragment as? MapFragment)?.showFilters()
            }
        }

        // Логи для avatar
        binding.avatar.setOnClickListener { Log.d("NAV_DEBUG", "Клик по avatar (ImageButton) сработал!")
            val viewingOtherProfile = navController.currentDestination?.id == R.id.profileFragment &&
                (navController.currentBackStackEntry?.arguments?.getLong(com.example.impulse.ui.profile.ProfileFragment.ARG_PROFILE_USER_ID, -1L) ?: -1L) > 0L
            if (navController.currentDestination?.id != R.id.profileFragment || viewingOtherProfile)
            { try
            { navController.navigate(R.id.profileFragment, Bundle())
                Log.d("NAV_DEBUG", "Успешный переход на profileFragment")
            } catch (e: Exception) {
                Log.e("NAV_DEBUG", "ОШИБКА перехода: ${e.message}") } } else { Log.d("NAV_DEBUG", "Мы уже на profileFragment, переход не нужен") } }

        binding.settingsButton.setOnClickListener {
            navController.navigate(R.id.settingsFragment)
        }
        binding.profileBackButton.setOnClickListener {
            if (!navController.navigateUp()) finish()
        }
        binding.profileEditButton.setOnClickListener {
            if (navController.currentDestination?.id != R.id.settingsFragment) {
                navController.navigate(R.id.settingsFragment)
            }
        }

        navController.addOnDestinationChangedListener { _, destination, _ ->
            if (destination.id != R.id.conversationFragment) conversationSearchActive = false
            updateToolbar(destination.id, navHost)
        }
    }

    private fun updateToolbar(destinationId: Int, navHost: NavHostFragment) {
        val isProfileScreen = destinationId in setOf(
            R.id.profileFragment,
            R.id.settingsFragment,
            R.id.profileUserListFragment
        )
        val isAuthScreen = destinationId in setOf(
            R.id.loginFragment,
            R.id.registerFragment,
            R.id.profileSetupFragment
        )
        val isNewsDetail = destinationId == R.id.newsDetailFragment
        val isConversation = destinationId == R.id.conversationFragment
        val isGroupCreationFlow = destinationId in setOf(
            R.id.newMessageFragment,
            R.id.createGroupFragment,
            R.id.createGroupDetailsFragment
        )
        val isMap = destinationId == R.id.mapFragment
        val showSearch = destinationId == R.id.newsFragment || destinationId == R.id.homeFragment || destinationId == R.id.mapFragment || destinationId == R.id.calendarFragment || destinationId == R.id.chatFragment

        binding.profileBackButton.visibility = if (isProfileScreen) View.VISIBLE else View.GONE
        binding.profileEditButton.visibility = if (isProfileScreen && destinationId != R.id.profileFragment) View.VISIBLE else View.GONE
        binding.avatar.visibility = if (isProfileScreen) View.GONE else View.VISIBLE
        binding.profileBackButton.visibility = if (isProfileScreen || isConversation) View.VISIBLE else View.GONE
        binding.profileEditButton.visibility = if (isProfileScreen) View.VISIBLE else View.GONE
        binding.avatar.visibility = if (isProfileScreen || isConversation) View.GONE else View.VISIBLE
        binding.settingsButton.visibility = View.GONE
        binding.searchButton.visibility = if (isProfileScreen) View.GONE else View.VISIBLE
        binding.mapFilterButton.visibility = if (isMap) View.VISIBLE else View.GONE
        binding.mapFilterButton.imageTintList = android.content.res.ColorStateList.valueOf(
            if ((navHost.childFragmentManager.primaryNavigationFragment as? MapFragment)?.isFilterActive == true) {
                android.graphics.Color.parseColor("#4792FF")
            } else {
                android.graphics.Color.parseColor("#C0C5CC")
            }
        )
        if (isConversation && conversationSearchActive) {
            binding.searchButton.setImageResource(R.drawable.ic_close)
            binding.searchButton.contentDescription = getString(R.string.chat_search_close)
        } else {
            binding.searchButton.setImageResource(R.drawable.ic_search)
            binding.searchButton.contentDescription = getString(R.string.search)
        }
        binding.toolbar.visibility = if (isAuthScreen || isNewsDetail || isGroupCreationFlow) View.GONE else View.VISIBLE
        binding.conversationToolbarHeader.visibility = if (isConversation && !conversationSearchActive) View.VISIBLE else View.GONE
        binding.newsSearchInput.visibility = if (showSearch || (isConversation && conversationSearchActive)) View.VISIBLE else View.GONE
        binding.toolbarSpacer.visibility = if (showSearch || isConversation) View.GONE else View.VISIBLE
        binding.bottomNavigation.visibility = if (isAuthScreen) View.GONE else View.VISIBLE

        if (isConversation) {
            val fragment = navHost.childFragmentManager.primaryNavigationFragment as? ConversationFragment
            val chat = fragment?.currentChat
            updateConversationToolbar(
                title = chat?.title ?: fragment?.currentConversationTitle.orEmpty(),
                subtitle = if (chat?.type == "GROUP") resources.getQuantityString(
                    R.plurals.chat_group_member_count,
                    chat.memberIds.size,
                    chat.memberIds.size
                ) else null,
                avatarUrl = chat?.avatarUrl,
                isGroup = chat?.type == "GROUP"
            )
            binding.newsSearchInput.hint = getString(R.string.chat_search_hint)
            val query = fragment?.currentSearchQuery.orEmpty()
            if (binding.newsSearchInput.text.toString() != query) binding.newsSearchInput.setText(query)
        }

        ConstraintSet().apply {
            clone(binding.root)
            clear(R.id.nav_host_fragment, ConstraintSet.TOP)
            if (isNewsDetail || isGroupCreationFlow) {
                connect(R.id.nav_host_fragment, ConstraintSet.TOP, ConstraintSet.PARENT_ID, ConstraintSet.TOP)
            } else {
                connect(R.id.nav_host_fragment, ConstraintSet.TOP, R.id.toolbar, ConstraintSet.BOTTOM)
            }
            applyTo(binding.root)
        }

        if (showSearch) {
            val fragment = navHost.childFragmentManager.primaryNavigationFragment
            val query = when (destinationId) {
                R.id.newsFragment -> (fragment as? NewsFragment)?.currentSearchQuery.orEmpty()
                R.id.homeFragment -> (fragment as? HomeFragment)?.currentSearchQuery.orEmpty()
                R.id.mapFragment -> (fragment as? MapFragment)?.currentSearchQuery.orEmpty()
                R.id.calendarFragment -> (fragment as? CalendarFragment)?.currentSearchQuery.orEmpty()
                else -> (fragment as? ChatFragment)?.currentSearchQuery.orEmpty()
            }
            binding.newsSearchInput.hint = when (destinationId) {
                R.id.homeFragment -> "Поиск по мероприятиям"
                R.id.mapFragment -> "Поиск по мероприятиям"
                R.id.calendarFragment -> "Поиск по мероприятиям"
                R.id.chatFragment -> getString(R.string.chat_search_hint)
                else -> "Поиск по новостям"
            }
            if (binding.newsSearchInput.text.toString() != query) binding.newsSearchInput.setText(query)
        }
    }

    fun updateConversationToolbar(title: String, subtitle: String?, avatarUrl: String?, isGroup: Boolean) {
        binding.conversationToolbarTitle.text = title
        binding.conversationToolbarSubtitle.text = subtitle.orEmpty()
        binding.conversationToolbarSubtitle.visibility = if (subtitle.isNullOrBlank()) View.GONE else View.VISIBLE
        binding.conversationToolbarAvatar.loadImpulseImage(
            avatarUrl,
            if (isGroup) R.drawable.ic_users else R.drawable.ic_avatar_placeholder,
            circleCrop = true
        )
    }

    fun setProfileEditButtonVisible(visible: Boolean) {
        if (navController.currentDestination?.id == R.id.profileFragment) {
            binding.profileEditButton.visibility = if (visible) View.VISIBLE else View.GONE
        }
    }
    override fun onStart() {
        super.onStart()
        MapKitFactory.getInstance().onStart()
    }

    override fun onStop() {
        MapKitFactory.getInstance().onStop()
        super.onStop()
    }
}



