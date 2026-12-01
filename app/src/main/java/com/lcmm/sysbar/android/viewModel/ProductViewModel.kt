package com.lcmm.sysbar.android.viewModel

import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lcmm.sysbar.android.models.ErrorResponse
import com.lcmm.sysbar.android.models.Product
import com.lcmm.sysbar.android.services.RetrofitClient
import com.lcmm.sysbar.android.utils.ErrorHandler
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

class ProductViewModel : ViewModel() {

    private val productService = RetrofitClient.productService

    val productLiveData = MutableLiveData<Product>()

    val productsLiveData = MutableLiveData<List<Product>>()

    val errorLiveData = MutableLiveData<ErrorResponse>()

    fun fetchProducts(initialBatchSize: Int = 20) {
        viewModelScope.launch {
            try {
                val products = productService.getAll()
                if (products.size > initialBatchSize) {
                    productsLiveData.postValue(products.take(initialBatchSize))
                    delay(1000L.milliseconds) // To wait for 2 seconds before posting the rest of the products
                    productsLiveData.postValue(products)
                } else {
                    productsLiveData.postValue(products)
                }
            } catch (e: Exception) {
                ErrorHandler.handleError(errorLiveData, e)
            }
        }
    }

    fun addProductToOrder(product: Product) {
        productLiveData.postValue(product)
    }
}