package com.lcmm.sysbar.android.fragments

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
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

    private var _binding: FragmentOrderBinding? = null
    private val binding get() = checkNotNull(_binding) {
        "FragmentOrderBinding accessed before onCreateView or after onDestroyView"
    }

    private val orderViewModel: OrderViewModel by viewModels()
    private val tableViewModel: TableViewModel by viewModels()
    private lateinit var productViewModel: ProductViewModel

    private lateinit var localStorageService: LocalStorageService
    private lateinit var navController: NavController

    private var allTables: List<Table> = emptyList()
    private var table: Table? = null
    private var order: Order? = null
    private var initialTableLoaded = false

    private val args: OrderFragmentArgs by navArgs()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentOrderBinding.inflate(inflater, container, false)
        (activity as? AppCompatActivity)?.supportActionBar?.show()
        initView()
        initListeners()
        initObservers()
        return binding.root
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private fun initView() {
        navController = findNavController()
        localStorageService = LocalStorageService(requireContext().applicationContext)
        productViewModel = ViewModelProvider(requireActivity())[ProductViewModel::class.java]
        updateOrderActionButtons()
    }

    private fun bindOrder(order: Order) {
        if (_binding == null) return
        this.order = order
        binding.orderSummaryView.setOrder(order)
        updateOrderActionButtons()
    }

    private fun initListeners() {
        val orderSummaryViewListener = object : OrderSummaryActionsListener {
            override fun onConfirmButtonClick() {
                if (_binding == null) return
                val orderItemsFiltered = binding.orderSummaryView.getNewItems().filter { it.quantity > 0 }
                if (orderItemsFiltered.isEmpty()) return

                val currentOrderId = order?.id
                if (currentOrderId == null) {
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
                    orderViewModel.addItemsToOrder(currentOrderId, orderItemsFiltered)
                }

                updateOrderActionButtons()
                MessageUtils.show(binding.root, requireContext(), "Se confirmó la orden")
            }

            override fun onCancelButtonClick() {
                if (_binding == null) return
                binding.orderSummaryView.removeNewItems()
                updateOrderActionButtons()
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

    private fun initObservers() {
        orderViewModel.orderLiveData.observe(viewLifecycleOwner) { loadedOrder ->
            bindOrder(loadedOrder)
        }

        orderViewModel.errorLiveData.observe(viewLifecycleOwner) { error ->
            if (_binding == null) return@observe
            val errorCodes = error.errorCodes.orEmpty()
            if ("table.without.active.order" in errorCodes) {
                val user = localStorageService.getActiveUser()
                val selectedTable = table

                if (user != null && selectedTable != null) {
                    val emptyOrder = createEmptyOrder(user, selectedTable)
                    binding.printTicketButton.isEnabled = false
                    binding.moveTableButton.isEnabled = false
                    bindOrder(emptyOrder)
                }
            }
        }

        tableViewModel.tableLiveData.observe(viewLifecycleOwner) { selectedTable ->
            if (_binding == null) return@observe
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
                        bindOrder(updatedOrder)
                    }?.onFailure { exception ->
                        if (isAdded) {
                            Toast.makeText(
                                requireContext(),
                                "Error creando/actualizando la orden: ${exception.message}",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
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
                    if (_binding == null) return@collect
                    if (success) {
                        MessageUtils.show(binding.root, requireContext(), "Se cambió de mesa correctamente")
                    } else {
                        MessageUtils.show(binding.root, requireContext(), "Error al intentar cambiar de mesa", true)
                    }
                }
            }
        }

        productViewModel.productLiveData.observe(viewLifecycleOwner) { product ->
            if (_binding == null) return@observe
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
                        if (_binding != null) {
                            MessageUtils.show(binding.root, requireContext(), "Print Failed: ${error.message}", true)
                        }
                    }
                }
            }
        }

        tableViewModel.tablesLiveData.observe(viewLifecycleOwner) { tables ->
            allTables = tables
            showTableSelectionDialog()
        }

        if (!initialTableLoaded) {
            initialTableLoaded = true
            tableViewModel.getTable(args.tableId)
        }
    }

    private fun showTableSelectionDialog() {
        if (allTables.isEmpty() || !isAdded) return

        val dialog = TableSelectionDialog(
            tables = allTables,
            onTableSelected = { selectedTable ->
                handleSelectedChangeTable(selectedTable)
            },
            onDismissRequest = {}
        )
        dialog.show(childFragmentManager, "TableSelectionDialog")
    }

    private fun handleSelectedChangeTable(targetTable: Table) {
        if (_binding == null) return
        val currentOrder = order
        if (currentOrder?.id == null) {
            MessageUtils.show(binding.root, requireContext(), "No hay orden activa para cambiar de mesa", true)
            return
        }

        if (targetTable.id == null) {
            MessageUtils.show(binding.root, requireContext(), "La mesa seleccionada no es válida", true)
            return
        }

        orderViewModel.changeTable(currentOrder, targetTable)
    }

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

    private fun updateOrderActionButtons() {
        if (_binding == null) return
        val hasActiveOrder = order?.id != null
        binding.printTicketButton.isEnabled = hasActiveOrder
        binding.moveTableButton.isEnabled = hasActiveOrder
    }

    private fun showPrintMessage() {
        if (_binding == null) return
        MessageUtils.show(binding.root, requireContext(), "El ticket se ha impreso")
        orderViewModel.resetPrintStatus()
    }
}