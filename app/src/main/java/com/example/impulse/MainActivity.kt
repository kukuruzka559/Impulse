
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
import com.example.impulse.ui.news.NewsFragment
import com.example.impulse.ui.home.HomeFragment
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        Log.d("NAV_DEBUG", "Клик по avatar1 (ImageView) сработал!")



        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val navHost = supportFragmentManager
            .findFragmentById(R.id.nav_host_fragment) as NavHostFragment

        val navController = navHost.navController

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

        binding.newsSearchInput.doAfterTextChanged { text ->`r`n            val query = text?.toString().orEmpty()`r`n            when (navController.currentDestination?.id) {`r`n                R.id.newsFragment -> (navHost.childFragmentManager.primaryNavigationFragment as? NewsFragment)?.onSearchQueryChanged(query)`r`n                R.id.homeFragment -> (navHost.childFragmentManager.primaryNavigationFragment as? HomeFragment)?.onSearchQueryChanged(query)`r`n            }`r`n        }

        binding.searchButton.setOnClickListener {
            if (navController.currentDestination?.id in setOf(R.id.newsFragment, R.id.homeFragment)) {
                binding.newsSearchInput.requestFocus()
                binding.newsSearchInput.setSelection(binding.newsSearchInput.text?.length ?: 0)
                val inputMethod = getSystemService(android.content.Context.INPUT_METHOD_SERVICE)
                    as android.view.inputmethod.InputMethodManager
                inputMethod.showSoftInput(binding.newsSearchInput, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT)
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

        navController.addOnDestinationChangedListener {
                _, destination, _ ->

            val isProfileToolbar = destination.id in setOf(
                R.id.profileFragment,
                R.id.settingsFragment,
                R.id.profileUserListFragment
            )
            binding.profileBackButton.visibility = if (isProfileToolbar) View.VISIBLE else View.GONE
            binding.profileEditButton.visibility = if (isProfileToolbar) View.VISIBLE else View.GONE
            binding.avatar.visibility = if (isProfileToolbar) View.GONE else View.VISIBLE
            binding.settingsButton.visibility = View.GONE
            binding.searchButton.visibility = if (isProfileToolbar) View.GONE else View.VISIBLE

            val isAuthScreen = destination.id in setOf(
                R.id.loginFragment,
                R.id.registerFragment,
                R.id.profileSetupFragment
            )
            val isNewsDetail = destination.id == R.id.newsDetailFragment

            binding.toolbar.visibility =
                if (isAuthScreen || isNewsDetail) View.GONE else View.VISIBLE
            ConstraintSet().apply {
                clone(binding.root)
                clear(R.id.nav_host_fragment, ConstraintSet.TOP)
                if (isNewsDetail) {
                    connect(
                        R.id.nav_host_fragment,
                        ConstraintSet.TOP,
                        ConstraintSet.PARENT_ID,
                        ConstraintSet.TOP
                    )
                } else {
                    connect(
                        R.id.nav_host_fragment,
                        ConstraintSet.TOP,
                        R.id.toolbar,
                        ConstraintSet.BOTTOM
                    )
                }
                applyTo(binding.root)
            }
            val showNewsSearch = destination.id == R.id.newsFragment
            binding.newsSearchInput.visibility = if (showNewsSearch) View.VISIBLE else View.GONE
            binding.toolbarSpacer.visibility = if (showNewsSearch) View.GONE else View.VISIBLE
            if (showNewsSearch) {
                val query = (navHost.childFragmentManager.primaryNavigationFragment as? NewsFragment)
                    ?.currentSearchQuery.orEmpty()
                if (binding.newsSearchInput.text.toString() != query) binding.newsSearchInput.setText(query)
            }

            binding.toolbar.visibility =
                if (isAuthScreen) View.GONE else View.VISIBLE
            val showSearch = destination.id == R.id.newsFragment || destination.id == R.id.homeFragment
            binding.newsSearchInput.visibility = if (showSearch) View.VISIBLE else View.GONE
            binding.toolbarSpacer.visibility = if (showSearch) View.GONE else View.VISIBLE
            if (showSearch) {
                val query = when (destination.id) {
                    R.id.newsFragment -> (navHost.childFragmentManager.primaryNavigationFragment as? NewsFragment)?.currentSearchQuery.orEmpty()
                    else -> (navHost.childFragmentManager.primaryNavigationFragment as? HomeFragment)?.currentSearchQuery.orEmpty()
                }
                binding.newsSearchInput.hint = if (destination.id == R.id.homeFragment) "Поиск по мероприятиям" else "Поиск по новостям"
                if (binding.newsSearchInput.text.toString() != query) binding.newsSearchInput.setText(query)
            }



            binding.bottomNavigation.visibility =
                if (isAuthScreen) {
                    View.GONE
                } else {
                    View.VISIBLE
                }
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

