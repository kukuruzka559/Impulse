
package com.example.impulse

import android.content.res.ColorStateList
import android.graphics.Color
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
import com.example.impulse.ui.news.NewsFragment
import com.example.impulse.ui.home.HomeFragment
import com.example.impulse.ui.map.MapFragment
import androidx.navigation.NavController
import com.example.impulse.ui.chat.ChatFragment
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        Log.d("NAV_DEBUG", "Клик по avatar1 (ImageView) сработал!")



        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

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
            }
        }

        binding.searchButton.setOnClickListener {
            if (navController.currentDestination?.id in setOf(R.id.newsFragment, R.id.homeFragment, R.id.mapFragment, R.id.chatFragment)) {
                binding.newsSearchInput.requestFocus()
                binding.newsSearchInput.setSelection(binding.newsSearchInput.text?.length ?: 0)
                val inputMethod = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
                inputMethod.showSoftInput(binding.newsSearchInput, 0)
            }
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
        val isMapScreen = destinationId == R.id.mapFragment
        val showSearch = destinationId == R.id.newsFragment || destinationId == R.id.homeFragment ||
            destinationId == R.id.mapFragment || destinationId == R.id.chatFragment

        binding.profileBackButton.visibility = if (isProfileScreen) View.VISIBLE else View.GONE
        binding.profileEditButton.visibility = if (isProfileScreen && destinationId != R.id.profileFragment) View.VISIBLE else View.GONE
        binding.avatar.visibility = if (isProfileScreen) View.GONE else View.VISIBLE
        binding.settingsButton.visibility = View.GONE
        binding.searchButton.visibility = if (isProfileScreen) View.GONE else View.VISIBLE
        binding.mapFilterButton.visibility = if (isMapScreen) View.VISIBLE else View.GONE
        binding.toolbar.visibility = if (isAuthScreen || isNewsDetail) View.GONE else View.VISIBLE
        binding.newsSearchInput.visibility = if (showSearch) View.VISIBLE else View.GONE
        binding.toolbarSpacer.visibility = if (showSearch) View.GONE else View.VISIBLE
        binding.bottomNavigation.visibility = if (isAuthScreen) View.GONE else View.VISIBLE

        ConstraintSet().apply {
            clone(binding.root)
            clear(R.id.nav_host_fragment, ConstraintSet.TOP)
            if (isNewsDetail) {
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
                else -> (fragment as? ChatFragment)?.currentSearchQuery.orEmpty()
            }
            binding.newsSearchInput.hint = when (destinationId) {
                R.id.homeFragment -> "Поиск по мероприятиям"
                R.id.mapFragment -> "Поиск мероприятий"
                R.id.chatFragment -> getString(R.string.chat_search_hint)
                else -> "Поиск по новостям"
            }
            if (binding.newsSearchInput.text.toString() != query) binding.newsSearchInput.setText(query)
            if (isMapScreen) setMapFilterActive((fragment as? MapFragment)?.hasActiveFilter == true)
        }
    }

    fun setMapFilterActive(active: Boolean) {
        binding.mapFilterButton.imageTintList = ColorStateList.valueOf(
            Color.parseColor(if (active) "#4792FF" else "#C0C5CC")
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



