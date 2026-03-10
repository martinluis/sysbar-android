package com.lcmm.sysbar.android.fragments

import android.os.Bundle
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.fragment.app.viewModels
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavController
import androidx.navigation.fragment.findNavController
import androidx.navigation.fragment.navArgs
import com.lcmm.sysbar.android.R
import com.lcmm.sysbar.android.components.OrderSummaryActionsListener
import com.lcmm.sysbar.android.databinding.FragmentOrderBinding
import com.lcmm.sysbar.android.enums.OrderStatus
import com.lcmm.sysbar.android.enums.OrderType
import com.lcmm.sysbar.android.models.Order
import com.lcmm.sysbar.android.models.OrderItem
import com.lcmm.sysbar.android.models.Table
import com.lcmm.sysbar.android.services.LocalStorageService
import com.lcmm.sysbar.android.viewModel.OrderViewModel
import com.lcmm.sysbar.android.viewModel.ProductViewModel
import com.lcmm.sysbar.android.viewModel.TableViewModel
import kotlinx.coroutines.launch
import java.math.BigDecimal

class OrderFragment : Fragment() {

    private var _binding: FragmentOrderBinding? = null
    private val binding get() = _binding!!

    private val orderViewModel: OrderViewModel by viewModels()
    private val tableViewModel: TableViewModel by viewModels()
    private lateinit var productViewModel: ProductViewModel

    private lateinit var localStorageService: LocalStorageService
    private lateinit var navController: NavController

    private var table: Table? = null
    private var order: Order? = null

    // This will retrieve the userId passed via Safe Args
    private val args: OrderFragmentArgs by navArgs()


    /**
     *
     */
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentOrderBinding.inflate(inflater, container, false)
        (activity as AppCompatActivity?)!!.supportActionBar!!.show()
        initView()
        initListeners()
        initObservers()
        return binding.root
    }

    /**
     *
     */
    private fun initView() {
        navController = findNavController()
        localStorageService = LocalStorageService(requireContext())
        productViewModel = ViewModelProvider(requireActivity())[ProductViewModel::class.java]
    }

    /**
     *
     */
    private fun initView(order: Order) {
        this.order = order
        binding.orderSummaryView.setOrder(order)
    }

    /**
     *
     */
    private fun initListeners() {
        val orderSummaryViewListener = object: OrderSummaryActionsListener {
            override fun onConfirmButtonClick() {
                val orderItems = binding.orderSummaryView.getNewItems()
                val orderItemsFiltered = orderItems.filter { it.quantity > 0 }
                if (orderItemsFiltered.isNotEmpty()) {
                    if (order?.id == null) {
                        order?.items = orderItemsFiltered.toMutableList()
                        orderViewModel.createOrder(order!!)
                    }
                    else {
                        orderViewModel.addItemsToOrder(order?.id!!, orderItemsFiltered)
                    }
                }
            }

            override fun onCancelButtonClick() {
               binding.orderSummaryView.removeNewItems()
            }
        }
        binding.orderSummaryView.setOrderSummaryActionsListener(orderSummaryViewListener)
        binding.printTicketButton.setOnClickListener {
            order?.id?.let { orderId -> orderViewModel.printTicket(orderId) }
        }
    }

    /**
     *
     */
    private fun initObservers() {
        orderViewModel.orderLiveData.observe(viewLifecycleOwner) { order ->
            initView(order)
        }

        orderViewModel.errorLiveData.observe(viewLifecycleOwner) { error ->
            if (error.errorCodes != null && error.errorCodes!!.isNotEmpty()) {
                if (error.errorCodes!!.contains("table.without.active.order")){
                    val order = createEmptyOrder()
                    initView(order)
                }
            }
        }

        tableViewModel.tableLiveData.observe(viewLifecycleOwner) { table ->
            this.table = table
            orderViewModel.getByTable( table.id!! )
        }

        viewLifecycleOwner.lifecycleScope.launch {
            orderViewModel.orderState.collect { result ->
                result?.onSuccess { order ->
                    initView(order)
                }
                result?.onFailure { exception ->
                    // Handle failure (e.g., show an error message)
                    Toast.makeText(context, "Error creating order: ${exception.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }

        productViewModel.productLiveData.observe(requireActivity()) { product ->
            val orderItem = OrderItem(
                null, product.id, product.name, product.price, 1
            )
            binding.orderSummaryView.addItem(orderItem)
        }


        viewLifecycleOwner.lifecycleScope.launch {
            orderViewModel.printStatus.collect { result ->
                result?.onSuccess {
                    showPrintMessage()
                }?.onFailure { error ->
                    Toast.makeText(context, "Print Failed: ${error.message}", Toast.LENGTH_LONG).show()
                }
            }
        }

        // Call to services after init the observers
        tableViewModel.getTable(args.tableId)
    }

    /**
     *
     */
    private fun createEmptyOrder(): Order{
        val user = localStorageService.getActiveUser()
        return Order(null, user!!,this.table!!, mutableListOf() ,OrderType.LOCAL, OrderStatus.ACTIVE, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO)
    }


    private fun showPrintMessage() {
        val snackbar = com.google.android.material.snackbar.Snackbar.make(
            binding.root,
            "El ticket se ha impreso",
            com.google.android.material.snackbar.Snackbar.LENGTH_SHORT
        )

        snackbar.setBackgroundTint(ContextCompat.getColor(requireContext(), R.color.success))
        snackbar.setTextColor(android.graphics.Color.WHITE)

        val view = snackbar.view
        // SAFE CAST to avoid the LinearLayout crash
        val params = view.layoutParams as? ViewGroup.MarginLayoutParams

        params?.let {
            // If the root is LinearLayout, gravity is handled differently,
            // but we can at least try to set margins or center it if possible.
            // For true Top/Center, consider wrapping your fragment_order.xml in a FrameLayout.
            if (it is android.widget.FrameLayout.LayoutParams) {
                it.gravity = android.view.Gravity.TOP or android.view.Gravity.CENTER_HORIZONTAL
                it.width = ViewGroup.LayoutParams.WRAP_CONTENT
                it.topMargin = 0
            }
            view.layoutParams = it
        }

        snackbar.show()
        orderViewModel.resetPrintStatus()
    }


}