
package com.example.impulse

import android.os.Bundle
import android.util.Log
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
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

        binding.searchButton.setOnClickListener{
            Log.d("NAV_DEBUG", "Клик по avatar1 (ImageView) сработал!")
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
            navController.navigate(R.id.settingsFragment)
        }

        navController.addOnDestinationChangedListener {
                _, destination, _ ->

            val profileUserId = navController.currentBackStackEntry?.arguments
                ?.getLong(com.example.impulse.ui.profile.ProfileFragment.ARG_PROFILE_USER_ID, -1L) ?: -1L
            val isOwnProfile = destination.id == R.id.profileFragment && profileUserId <= 0L
            val isProfile = destination.id == R.id.profileFragment
            binding.profileBackButton.visibility = if (isProfile) View.VISIBLE else View.GONE
            binding.profileEditButton.visibility = if (isOwnProfile) View.VISIBLE else View.GONE
            binding.avatar.visibility = if (isProfile) View.GONE else View.VISIBLE
            binding.settingsButton.visibility = View.GONE
            binding.searchButton.visibility = if (isProfile) View.GONE else View.VISIBLE

            val isAuthScreen = destination.id in setOf(
                R.id.loginFragment,
                R.id.registerFragment,
                R.id.profileSetupFragment
            )

            binding.toolbar.visibility =
                if (isAuthScreen) View.GONE else View.VISIBLE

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
