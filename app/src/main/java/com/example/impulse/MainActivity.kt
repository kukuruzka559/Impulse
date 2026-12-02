
package com.example.impulse

import android.os.Bundle
import android.util.Log
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.setupWithNavController
import com.example.impulse.databinding.ActivityMainBinding
import com.yandex.mapkit.MapKitFactory



class MainActivity : AppCompatActivity() {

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

        binding.searchButton.setOnClickListener{
            Log.d("NAV_DEBUG", "Клик по avatar1 (ImageView) сработал!")
        }

        // Логи для avatar
        binding.avatar.setOnClickListener { Log.d("NAV_DEBUG", "Клик по avatar (ImageButton) сработал!")
            if (navController.currentDestination?.id != R.id.profileFragment)
            { try
            { navController.navigate(R.id.profileFragment)
                Log.d("NAV_DEBUG", "Успешный переход на profileFragment")
            } catch (e: Exception) {
                Log.e("NAV_DEBUG", "ОШИБКА перехода: ${e.message}") } } else { Log.d("NAV_DEBUG", "Мы уже на profileFragment, переход не нужен") } }

        navController.addOnDestinationChangedListener {
                _, destination, _ ->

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
