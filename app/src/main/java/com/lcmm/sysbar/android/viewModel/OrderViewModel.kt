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

class OrderViewModel : ViewModel() {


    private val orderService = RetrofitClient.orderService
    private val printService = RetrofitClient.printService

    val orderState: StateFlow<Result<Order>?>
        field = MutableStateFlow<Result<Order>?>(null)

    val printStatus: StateFlow<Result<Unit>?>
        field = MutableStateFlow<Result<Unit>?>(null)

    private val _changeTableSuccess = MutableSharedFlow<Boolean>()
    val changeTableSuccess = _changeTableSuccess.asSharedFlow()

    // LiveData to hold the list of tables
    val orderLiveData = MutableLiveData<Order>()

    // LiveData to hold errors or loading state
    val errorLiveData = MutableLiveData<ErrorResponse>()

    /**
     *  Fetch users from the API
     */
    fun getByTable(tableId: Long) {
        viewModelScope.launch {
            try {
                val order = orderService.findByTable(tableId)
                orderLiveData.postValue(order)
            }
            catch (e: Exception) {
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
                // Make the POST request
                val response = orderService.addItems(orderId, orderItems)
                // Emit the success result
                orderState.value = Result.success(response)
            } catch (e: Exception) {
                // Emit the failure result
                orderState.value = Result.failure(e)
            }
        }
    }

    /**
     * Create a new order
     */
    fun createOrder(order: Order) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                // Make the POST request
                val response = orderService.create(order)
                // Emit the success result
                orderState.value = Result.success(response)
            } catch (e: Exception) {
                // Emit the failure result
                orderState.value = Result.failure(e)
            }
        }
    }

    /**
     * Change the table for an existing order
     */
    fun changeTable(order: Order, table: Table) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val response = orderService.changeTable(order.id!!, table.id!!)
                _changeTableSuccess.emit(true)
                orderState.value = Result.success(response)
            } catch (e: Exception) {
                _changeTableSuccess.emit(false)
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
                    printStatus.value = Result.success(Unit)
                } else {
                    // You can use your ErrorHandler or create a custom exception
                    printStatus.value = Result.failure(Exception("Server error: ${response.code()}"))
                }
            } catch (e: Exception) {
                printStatus.value = Result.failure(e)
            }
        }
    }

    /**
     * Reset the print status to null after handling it in the UI
     */
    fun resetPrintStatus() {
        printStatus.value = null
    }
}