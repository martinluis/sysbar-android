package com.lcmm.sysbar.android.viewModel

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lcmm.sysbar.android.models.ErrorResponse
import com.lcmm.sysbar.android.models.PreparationQueue
import com.lcmm.sysbar.android.services.RetrofitClient
import com.lcmm.sysbar.android.utils.ErrorHandler
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

class PreparationQueueViewModel : ViewModel() {


     private val preparationQueueService = RetrofitClient.preparationQueueService

     // LiveData to hold the list of tables
     val preparationQueueListLiveData = MutableLiveData<MutableList<PreparationQueue>>()

     // LiveData to hold errors or loading state
     val errorLiveData = MutableLiveData<ErrorResponse>()

     private val _preparationQueueFinishStatus = MutableLiveData(false)
     val preparationQueueFinishStatus: LiveData<Boolean> get() = _preparationQueueFinishStatus

     // Job to manage auto-refresh coroutine
     private var autoRefreshJob: Job? = null

     /**
      *  Fetch users from the API
      */
     fun fetchActives() {
         viewModelScope.launch {
             try {
                 val preparationQueueList = preparationQueueService.getActives()
                 preparationQueueListLiveData.postValue(preparationQueueList.toMutableList())
             }
             catch (e: Exception) {
                 ErrorHandler.handleError(errorLiveData, e)
             }
         }
     }


     /**
      * Start auto-refresh of preparation queue at specified interval.
      * Replaces any existing auto-refresh job.
      */
     fun startAutoRefresh(intervalMillis: Long = 5000L) {
         // Cancel any existing auto-refresh job
         stopAutoRefresh()

         autoRefreshJob = viewModelScope.launch {
             while (isActive) {
                 fetchActives()
                 delay(intervalMillis.milliseconds)
             }
         }
     }

     /**
      * Stop the auto-refresh job to prevent memory leaks.
      */
     fun stopAutoRefresh() {
         autoRefreshJob?.cancel()
         autoRefreshJob = null
     }

     /**
      *
      */
     fun finishPreparationQueue(preparationQueue: PreparationQueue) {
         viewModelScope.launch {
             try {
                 preparationQueueService.finish(preparationQueue.id!!)

                 // Emit the success result
                 _preparationQueueFinishStatus.postValue(true)
             } catch (e: Exception) {
                 // Emit the failure result
                 ErrorHandler.handleError(errorLiveData, e)
             }
         }
     }

     /**
      * Override onCleared to ensure auto-refresh is stopped when ViewModel is destroyed.
      */
     override fun onCleared() {
         super.onCleared()
         stopAutoRefresh()
     }

 }
