package com.lcmm.sysbar.android.viewModel

import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lcmm.sysbar.android.models.ErrorResponse
import com.lcmm.sysbar.android.models.Order
import com.lcmm.sysbar.android.models.OrderItem
import com.lcmm.sysbar.android.models.Table
import com.lcmm.sysbar.android.services.RetrofitClient
import com.lcmm.sysbar.android.utils.ErrorHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class OrderViewModel : ViewModel() {

    // Servicios de Retrofit inyectados por una instancia singleton del cliente.
    private val orderService = RetrofitClient.orderService
    private val printService = RetrofitClient.printService

    // Estado público inmutable para que la UI observe el resultado de las operaciones del pedido.
    private val _orderState = MutableStateFlow<Result<Order>?>(null)
    val orderState: StateFlow<Result<Order>?> = _orderState.asStateFlow()

    // Estado público inmutable para el resultado de la impresión.
    private val _printStatus = MutableStateFlow<Result<Unit>?>(null)
    val printStatus: StateFlow<Result<Unit>?> = _printStatus.asStateFlow()

    // Evento de una sola vez para notificar cambio de mesa.
    private val _changeTableSuccess = MutableSharedFlow<Boolean>(extraBufferCapacity = 1)
    val changeTableSuccess = _changeTableSuccess.asSharedFlow()

    // LiveData para mantener el pedido actual y los errores de la consulta.
    val orderLiveData = MutableLiveData<Order>()
    val errorLiveData = MutableLiveData<ErrorResponse>()

    /**
     *  Fetch order by table ID
     */
    fun getByTable(tableId: Long) {
        viewModelScope.launch {
            try {
                val order = withContext(Dispatchers.IO) {
                    orderService.findByTable(tableId)
                }
                orderLiveData.value = order
            } catch (e: Exception) {
                ErrorHandler.handleError(errorLiveData, e)
            }
        }
    }

    /**
     *  Add items to an existing order
     */
    fun addItemsToOrder(orderId: Long, orderItems: List<OrderItem>) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val response = orderService.addItems(orderId, orderItems)
                _orderState.value = Result.success(response)
            } catch (e: Exception) {
                _orderState.value = Result.failure(e)
            }
        }
    }

    /**
     * Create a new order
     */
    fun createOrder(order: Order) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val response = orderService.create(order)
                _orderState.value = Result.success(response)
            } catch (e: Exception) {
                _orderState.value = Result.failure(e)
            }
        }
    }

    /**
     * Change the table for an existing order
     */
    fun changeTable(order: Order, table: Table) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val response = orderService.changeTable(order.id ?: return@launch, table.id ?: return@launch)
                _changeTableSuccess.tryEmit(true)
                _orderState.value = Result.success(response)
            } catch (e: Exception) {
                _changeTableSuccess.tryEmit(false)
                _orderState.value = Result.failure(e)
            }
        }
    }

    /**
     * Print the ticket for an order
     */
    fun printTicket(orderId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val response = printService.printTicket(orderId)
                if (response.isSuccessful) {
                    _printStatus.value = Result.success(Unit)
                } else {
                    _printStatus.value = Result.failure(Exception("Server error: ${response.code()}"))
                }
            } catch (e: Exception) {
                _printStatus.value = Result.failure(e)
            }
        }
    }

    /**
     * Reset the print status to null after handling it in the UI
     */
    fun resetPrintStatus() {
        _printStatus.value = null
    }

    /**
     * Reset the order operation status after handling it in the UI
     */
    fun resetOrderState() {
        _orderState.value = null
    }
}