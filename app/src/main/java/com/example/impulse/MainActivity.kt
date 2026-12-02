
package com.example.impulse

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.setupWithNavController
import com.example.impulse.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val navHost = supportFragmentManager
            .findFragmentById(R.id.nav_host_fragment) as NavHostFragment

        val navController = navHost.navController

        binding.bottomNavigation.setupWithNavController(navController)

        binding.avatar.setOnClickListener {
            navController.navigate(R.id.profileFragment)
        }

        navController.addOnDestinationChangedListener { _, destination, _ ->

            val showBottomNav = destination.id != R.id.profileFragment

            binding.bottomNavigation.visibility =
                if (showBottomNav) android.view.View.VISIBLE
                else android.view.View.GONE

            binding.toolbar.visibility =
                android.view.View.VISIBLE
        }
    }
}
