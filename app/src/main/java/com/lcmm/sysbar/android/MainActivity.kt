package com.lcmm.sysbar.android

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.navigation.NavController
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.AppBarConfiguration
import androidx.navigation.ui.NavigationUI
import androidx.navigation.ui.setupActionBarWithNavController
import com.lcmm.sysbar.android.databinding.ActivityMainBinding
import com.lcmm.sysbar.android.models.User
import com.lcmm.sysbar.android.services.RetrofitClient

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    private val navController: NavController by lazy {
        val navHostFragment = supportFragmentManager
            .findFragmentById(R.id.nav_host_fragment_container) as NavHostFragment
        navHostFragment.navController
    }

    private val appBarConfiguration: AppBarConfiguration by lazy {
        AppBarConfiguration(setOf(R.id.homeFragment, R.id.accessFragment))
    }

    /**
     * Called when the activity is first created.
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
        RetrofitClient.init(this)

        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayShowTitleEnabled(false)

        setupActionBarWithNavController(navController, appBarConfiguration)

        binding.userText.setOnClickListener { navigateToAccess() }
        binding.headerTitleText.setOnClickListener { navigateToHome() }
    }


    /**
     * Show a dialog with the given message.
     */
    fun showDialog(message: String) {
       binding.appMsgText.text = message
       binding.appMsgText.visibility = android.view.View.VISIBLE
    }

    /**
     * Handle the Up button in the action bar.
     */
    override fun onSupportNavigateUp(): Boolean {
        return NavigationUI.navigateUp(navController, appBarConfiguration) || super.onSupportNavigateUp()
    }

    /**
     * Update the user information displayed in the UI.
     */
    fun updateUserInfo(user: User) {
        binding.userText.text = getString(R.string.home_active_user, user.name)
    }

    /**
     * Navigate to the Access fragment.
     */
    private fun navigateToAccess() {
        navController.navigateWithAnimation(R.id.action_global_accessFragment)
    }

    /**
     * Navigate to the Home fragment.
     */
    private fun navigateToHome() {
        navController.navigateWithAnimation(R.id.action_global_homeFragment)
    }
}