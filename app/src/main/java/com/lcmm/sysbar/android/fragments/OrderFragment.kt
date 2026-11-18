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
import com.lcmm.sysbar.android.models.User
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
    private val binding get() = checkNotNull(_binding) {
        "FragmentOrderBinding accessed before onCreateView or after onDestroyView"
    }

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
    private var initialTableLoaded = false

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

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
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
                    val user = localStorageService.getActiveUser()
                    val selectedTable = table

                    if (user == null) {
                        MessageUtils.show(binding.root, requireContext(), "No hay un usuario activo", true)
                        return
                    }

                    if (selectedTable == null) {
                        MessageUtils.show(binding.root, requireContext(), "La mesa todavía no está disponible", true)
                        return
                    }

                    val newOrder = createEmptyOrder(user, selectedTable).copy(
                        items = orderItemsFiltered.toMutableList()
                    )
                    order = newOrder
                    orderViewModel.createOrder(newOrder)
                } else {
                    val orderId = order?.id
                    if (orderId == null) {
                        MessageUtils.show(binding.root, requireContext(), "La orden no tiene un identificador válido", true)
                        return
                    }
                    orderViewModel.addItemsToOrder(orderId, orderItemsFiltered)
                }

                updateOrderActionButtons()
                MessageUtils.show(binding.root, requireContext(), "Se confirmó la orden")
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
            val errorCodes = error.errorCodes.orEmpty()
            if ("table.without.active.order" in errorCodes) {
                val user = localStorageService.getActiveUser()
                val selectedTable = table

                if (user != null && selectedTable != null) {
                    val emptyOrder = createEmptyOrder(user, selectedTable)
                    binding.printTicketButton.isEnabled = false
                    binding.moveTableButton.isEnabled = false
                    initView(emptyOrder)
                }
            }
        }

        tableViewModel.tableLiveData.observe(viewLifecycleOwner) { selectedTable ->
            this.table = selectedTable
            val tableId = selectedTable.id
            if (tableId == null) {
                MessageUtils.show(binding.root, requireContext(), "La mesa no tiene un identificador válido", true)
                return@observe
            }
            orderViewModel.getByTable(tableId)
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                orderViewModel.orderState.collect { result ->
                    result?.onSuccess { updatedOrder ->
                        initView(updatedOrder)
                    }?.onFailure { exception ->
                        Toast.makeText(context, "Error creando/actualizando la orden: ${exception.message}", Toast.LENGTH_SHORT).show()
                    }
                    if (result != null) {
                        orderViewModel.resetOrderState()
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

        productViewModel.productLiveData.observe(viewLifecycleOwner) { product ->
            val orderItem = OrderItem(
                itemId = null,
                productId = product.id,
                productName = product.name,
                productPrice = product.price,
                quantity = 1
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

        tableViewModel.tablesLiveData.observe(viewLifecycleOwner) { tables ->
            allTables = tables
            showTableSelectionDialog()
        }

        // Se dispara la carga inicial de la mesa recibida por argumentos.
        if (!initialTableLoaded) {
            initialTableLoaded = true
            tableViewModel.getTable(args.tableId)
        }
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

        val orderId = currentOrder.id
        if (orderId == null) {
            MessageUtils.show(binding.root, requireContext(), "No hay orden activa para cambiar de mesa", true)
            return
        }

        val tableId = table.id
        if (tableId == null) {
            MessageUtils.show(binding.root, requireContext(), "La mesa seleccionada no es válida", true)
            return
        }

        orderViewModel.changeTable(currentOrder, table)
    }

    /**
     * Creates an empty order
     */
    private fun createEmptyOrder(user: User, selectedTable: Table): Order {
        return Order(
            id = null,
            user = user,
            table = selectedTable,
            items = mutableListOf(),
            orderType = OrderType.LOCAL,
            status = OrderStatus.ACTIVE,
            subtotal = BigDecimal.ZERO,
            total = BigDecimal.ZERO,
            discount = BigDecimal.ZERO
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