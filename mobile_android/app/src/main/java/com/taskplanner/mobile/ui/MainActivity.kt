package com.taskplanner.mobile.ui

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.NavHostFragment
import com.taskplanner.mobile.R
import com.taskplanner.mobile.databinding.ActivityMainBinding
import com.taskplanner.mobile.ui.auth.LoginActivity
import kotlinx.coroutines.launch
import org.koin.androidx.viewmodel.ext.android.viewModel

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private val viewModel: MainViewModel by viewModel()
    private var navController: androidx.navigation.NavController? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupNavigation()
        setupBottomNavigation()
        observeAuthState()
    }

    private fun setupNavigation() {
        val navHostFragment = supportFragmentManager.findFragmentById(R.id.navHostFragment) as NavHostFragment
        navController = navHostFragment.navController
        
        // Настройка ActionBar с навигацией
        // NavigationUI.setupActionBarWithNavController(this, navController!!)
    }

    private fun setupBottomNavigation() {
        binding.bottomNavigationView.setOnItemSelectedListener { item ->
            val destinationId = when (item.itemId) {
                R.id.nav_tasks -> R.id.feedFragment
                R.id.nav_search -> R.id.searchFragment
                R.id.nav_summary -> R.id.summaryFragment
                R.id.nav_profile -> R.id.profileFragment
                else -> return@setOnItemSelectedListener false
            }

            viewModel.setBottomNavSelection(item.itemId)
            val nav = navController
            if (nav != null && nav.currentDestination?.id != destinationId) {
                nav.navigate(destinationId)
            }
            true
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.bottomNavSelection.collect { itemId ->
                    binding.bottomNavigationView.selectedItemId = itemId
                }
            }
        }
    }

    private fun observeAuthState() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.isAuthenticated.collect { isAuthenticated ->
                    if (isAuthenticated == false) {
                        startActivity(Intent(this@MainActivity, LoginActivity::class.java))
                        finish()
                    }
                }
            }
        }
    }

    override fun onSupportNavigateUp(): Boolean {
        return navController?.navigateUp() ?: super.onSupportNavigateUp()
    }

    override fun onBackPressed() {
        // Обработка кнопки "Назад" для BottomNavigationView
        // Если не на главном фрагменте - навигируем назад, иначе - сворачиваем приложение
        if (navController?.currentDestination?.id == R.id.feedFragment) {
            moveTaskToBack(true)
        } else {
            super.onBackPressed()
        }
    }
}