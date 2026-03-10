package com.lcmm.sysbar.android.services

import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Path

interface PrintService {

    @GET("printer/ticket/{orderId}")
    suspend fun printTicket(@Path("orderId") orderId: Long): Response<Unit>
}