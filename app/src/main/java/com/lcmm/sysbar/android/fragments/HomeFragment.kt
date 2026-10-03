package com.lcmm.sysbar.android.fragments

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import androidx.navigation.NavController
import androidx.navigation.fragment.findNavController
import com.lcmm.sysbar.android.MainActivity
import com.lcmm.sysbar.android.R
import com.lcmm.sysbar.android.databinding.FragmentHomeBinding
import com.lcmm.sysbar.android.enums.Role
import com.lcmm.sysbar.android.models.User
import com.lcmm.sysbar.android.navigateForward
import com.lcmm.sysbar.android.services.LocalStorageService
import com.lcmm.sysbar.android.utils.SecurityUtils

class HomeFragment : Fragment() {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!

    private lateinit var localStorageService: LocalStorageService
    private lateinit var navController: NavController

    object MenuPermissions {
        val TABLES = setOf(
            Role.WAITER,
            Role.ADMIN,
            Role.MANAGER
        )

        val KITCHEN = setOf(
            Role.KITCHENER,
            Role.ADMIN,
            Role.MANAGER
        )

        val BAR = setOf(
            Role.BARTENDER,
            Role.ADMIN,
            Role.MANAGER
        )
    }

    /**
     *
     */
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        (activity as AppCompatActivity?)!!.supportActionBar!!.show()
        initView()
        initListeners()
        return this.binding.root
    }

    /**
     *
     */
    private fun initView() {
        navController = findNavController()
        localStorageService = LocalStorageService(requireContext())
        val user = localStorageService.getActiveUser()
        (activity as MainActivity).updateUserInfo(user!!)
        configureMenuPermissions(user.roles)
    }


    private fun configureMenuPermissions(roles: Set<Role>) {
        binding.tablesItem.visibility = if (SecurityUtils.hasPermissions(roles, MenuPermissions.TABLES)) View.VISIBLE else View.GONE
        binding.kitchenItem.visibility = if (SecurityUtils.hasPermissions(roles, MenuPermissions.KITCHEN)) View.VISIBLE else View.GONE
        binding.barItem.visibility = if (SecurityUtils.hasPermissions(roles, MenuPermissions.BAR)) View.VISIBLE else View.GONE
    }

    /**
     * Initializes the listeners for the UI elements.
     */
    private fun initListeners() {
        binding.tablesItem.setOnClickListener {
            navController.navigateForward(R.id.action_homeFragment_to_tablesFragment, null)
        }
        binding.kitchenItem.setOnClickListener {
            val bundle = Bundle().apply {
                putString("type", "FOOD")
            }
            navController.navigateForward(R.id.action_homeFragment_to_orderProcessFragment, bundle)
        }
        binding.barItem.setOnClickListener {
            val bundle = Bundle().apply {
                putString("type", "DRINK")
            }
            navController.navigateForward(R.id.action_homeFragment_to_orderProcessFragment, bundle)
        }
    }

}