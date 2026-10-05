package com.lcmm.sysbar.android.fragments

import android.os.Bundle
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavController
import androidx.navigation.fragment.findNavController
import androidx.navigation.fragment.navArgs
import com.lcmm.sysbar.android.components.OrderSummaryActionsListener
import com.lcmm.sysbar.android.components.TableSelectionDialog
import com.lcmm.sysbar.android.databinding.FragmentOrderBinding
import com.lcmm.sysbar.android.enums.OrderStatus
import com.lcmm.sysbar.android.enums.OrderType
import com.lcmm.sysbar.android.models.Order
import com.lcmm.sysbar.android.models.OrderItem
import com.lcmm.sysbar.android.models.Table
import com.lcmm.sysbar.android.services.LocalStorageService
import com.lcmm.sysbar.android.utils.MessageUtils
import com.lcmm.sysbar.android.viewModel.OrderViewModel
import com.lcmm.sysbar.android.viewModel.ProductViewModel
import com.lcmm.sysbar.android.viewModel.TableViewModel
import kotlinx.coroutines.launch
import java.math.BigDecimal

class OrderFragment : Fragment() {

    // Binding del layout de la pantalla de orden.
    private var _binding: FragmentOrderBinding? = null
    private val binding get() = _binding!!

    // ViewModels compartidos por la pantalla.
    private val orderViewModel: OrderViewModel by viewModels()
    private val tableViewModel: TableViewModel by viewModels()
    private lateinit var productViewModel: ProductViewModel

    // Servicios y navegación.
    private lateinit var localStorageService: LocalStorageService
    private lateinit var navController: NavController

    // Estado de la pantalla.
    private var allTables: List<Table> = emptyList()
    private var table: Table? = null
    private var order: Order? = null

    // Parámetros de navegación.
    private val args: OrderFragmentArgs by navArgs()

    /**
     * Inflates the layout for the fragment
     */
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentOrderBinding.inflate(inflater, container, false)
        (activity as AppCompatActivity?)?.supportActionBar?.show()
        initView()
        initListeners()
        initObservers()
        return binding.root
    }

    /**
     * Initializes the view
     */
    private fun initView() {
        navController = findNavController()
        localStorageService = LocalStorageService(requireContext())
        productViewModel = ViewModelProvider(requireActivity())[ProductViewModel::class.java]
    }

    /**
     * Initializes the listeners for the view
     */
    private fun initView(order: Order) {
        this.order = order
        binding.orderSummaryView.setOrder(order)
        updateOrderActionButtons()
    }

    /**
     * Initializes the listeners for the view
     */
    private fun initListeners() {
        val orderSummaryViewListener = object : OrderSummaryActionsListener {
            override fun onConfirmButtonClick() {
                val orderItems = binding.orderSummaryView.getNewItems()
                val orderItemsFiltered = orderItems.filter { it.quantity > 0 }

                if (orderItemsFiltered.isEmpty()) {
                    return
                }

                if (order?.id == null) {
                    order = order ?: createEmptyOrder()
                    order?.items = orderItemsFiltered.toMutableList()
                    orderViewModel.createOrder(order!!)
                } else {
                    orderViewModel.addItemsToOrder(order?.id!!, orderItemsFiltered)
                }

                updateOrderActionButtons()
            }

            override fun onCancelButtonClick() {
                binding.orderSummaryView.removeNewItems()
            }
        }

        binding.orderSummaryView.setOrderSummaryActionsListener(orderSummaryViewListener)

        binding.printTicketButton.setOnClickListener {
            order?.id?.let { orderId ->
                orderViewModel.printTicket(orderId)
            }
        }

        binding.moveTableButton.setOnClickListener {
            tableViewModel.fetchTables()
        }
    }

    /**
     * Initializes the observers for the view model
     */
    private fun initObservers() {
        orderViewModel.orderLiveData.observe(viewLifecycleOwner) { order ->
            initView(order)
        }

        orderViewModel.errorLiveData.observe(viewLifecycleOwner) { error ->
            if (error.errorCodes != null && error.errorCodes!!.isNotEmpty()) {
                if (error.errorCodes!!.contains("table.without.active.order")) {
                    val emptyOrder = createEmptyOrder()
                    binding.printTicketButton.isEnabled = false
                    binding.moveTableButton.isEnabled = false
                    initView(emptyOrder)
                }
            }
        }

        tableViewModel.tableLiveData.observe(viewLifecycleOwner) { selectedTable ->
            this.table = selectedTable
            orderViewModel.getByTable(selectedTable.id ?: return@observe)
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                orderViewModel.orderState.collect { result ->
                    result?.onSuccess { updatedOrder ->
                        initView(updatedOrder)
                    }?.onFailure { exception ->
                        Toast.makeText(context, "Error creando/actualizando la orden: ${exception.message}", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                orderViewModel.changeTableSuccess.collect { success ->
                    if (success) {
                        MessageUtils.show(binding.root, requireContext(), "Se cambió de mesa correctamente")
                    } else {
                        MessageUtils.show(binding.root, requireContext(), "Error al intentar cambiar de mesa", true)
                    }
                }
            }
        }

        productViewModel.productLiveData.observe(requireActivity()) { product ->
            val orderItem = OrderItem(
                null,
                product.id,
                product.name,
                product.price,
                1
            )
            binding.orderSummaryView.addItem(orderItem)
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                orderViewModel.printStatus.collect { result ->
                    result?.onSuccess {
                        showPrintMessage()
                    }?.onFailure { error ->
                        MessageUtils.show(binding.root, requireContext(), "Print Failed: ${error.message}", true)
                    }
                }
            }
        }

        tableViewModel.tablesLiveData.observe(requireActivity()) { tables ->
            allTables = tables
            showTableSelectionDialog()
        }

        // Se dispara la carga inicial de la mesa recibida por argumentos.
        tableViewModel.getTable(args.tableId)
    }

    /**
     * Shows the table selection dialog
     */
    private fun showTableSelectionDialog() {
        if (allTables.isEmpty()) return

        val dialog = TableSelectionDialog(
            tables = allTables,
            onTableSelected = { selectedTable ->
                handleSelectedChangeTable(selectedTable)
            },
            onDismissRequest = {}
        )
        dialog.show(childFragmentManager, "TableSelectionDialog")
    }

    /**
     * Handles the selection of a new table for the order
     */
    private fun handleSelectedChangeTable(table: Table) {
        val currentOrder = order ?: run {
            MessageUtils.show(binding.root, requireContext(), "No hay orden activa para cambiar de mesa", true)
            return
        }

        if (currentOrder.id != null) {
            orderViewModel.changeTable(currentOrder, table)
        } else {
            MessageUtils.show(binding.root, requireContext(), "No hay orden activa para cambiar de mesa", true)
        }
    }

    /**
     * Creates an empty order
     */
    private fun createEmptyOrder(): Order {
        val user = localStorageService.getActiveUser()
        return Order(
            null,
            user!!,
            table!!,
            mutableListOf(),
            OrderType.LOCAL,
            OrderStatus.ACTIVE,
            BigDecimal.ZERO,
            BigDecimal.ZERO,
            BigDecimal.ZERO
        )
    }

    /**
     * Shows a message indicating the ticket has been printed
     */
    private fun updateOrderActionButtons() {
        val hasActiveOrder = order?.id != null
        binding.printTicketButton.isEnabled = hasActiveOrder
        binding.moveTableButton.isEnabled = hasActiveOrder
    }

    /**
     * Muestra el mensaje de ticket impreso y limpia el estado.
     */
    private fun showPrintMessage() {
        MessageUtils.show(binding.root, requireContext(), "El ticket se ha impreso")
        orderViewModel.resetPrintStatus()
    }


}