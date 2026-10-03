package com.lcmm.sysbar.android.services

import android.content.Context
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.JsonDeserializationContext
import com.google.gson.JsonDeserializer
import com.google.gson.JsonElement
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.lang.reflect.Type
import java.time.LocalDateTime

class RetrofitClient(context: Context) {

    //private const val BASE_URL = "http://192.168.1.68:8080/sysbar/api/"
    private val localStorage = LocalStorageService(context.applicationContext)

    companion object {
        private const val BASE_URL = "http://10.0.2.2:8080/sysbar/api/"
        private const val API_KEY = "Us73mPtWRFhtcqm57Jf7VI5pmsT7KzN5kM5mYJDZn2sdp0zerPy3Zu06z36KelX1"
        private var instance: RetrofitClient? = null

        /**
         * Initializes the Retrofit client singleton with the given context.
         */
        fun init(context: Context) {
            if (instance == null) {
                instance = RetrofitClient(context)
            }
        }

        /**
         * Returns the initialized RetrofitClient singleton instance.
         */
        fun getInstance(): RetrofitClient {
            return instance ?: throw IllegalStateException("RetrofitClient not initialized. Call init(context) first.")
        }

        // --- Convenience properties to maintain backward compatibility ---
        val userService: UserService
            get() = getInstance().userService

        val tableService: TableService
            get() = getInstance().tableService

        val orderService: OrderService
            get() = getInstance().orderService

        val productService: ProductService
            get() = getInstance().productService

        val preparationQueueService: PreparationQueueService
            get() = getInstance().preparationQueueService

        val printService: PrintService
            get() = getInstance().printService
    }

    /**
     * Interceptor to add the API key to every request's header.
     */
    private val apiKeyInterceptor = Interceptor { chain ->
        val newRequest = chain.request().newBuilder()
            .addHeader("API-Key", API_KEY) // Add API key in Authorization header
            .build()
        chain.proceed(newRequest)
    }

    /**
     * Builds the OkHttpClient with the API key interceptor and authentication interceptor.
     */
    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .addInterceptor(apiKeyInterceptor)
            .addInterceptor(AuthInterceptor(localStorage))
            .build()
    }

    /**
     * Creates a Gson instance with a custom deserializer for LocalDateTime.
     */
    private val gson: Gson by lazy {
        GsonBuilder()
            .registerTypeAdapter(LocalDateTime::class.java, object : JsonDeserializer<LocalDateTime> {
                override fun deserialize(
                    json: JsonElement?,
                    typeOfT: Type?,
                    context: JsonDeserializationContext?
                ): LocalDateTime {
                    return LocalDateTime.parse(json?.asString) // Parse the string to LocalDateTime
                }
            })
            .create()
    }

    /**
     * Builds the Retrofit instance with the base URL, client, and Gson converter.
     */
    private val retrofit: Retrofit by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(client)  // Attach the client with interceptor and ApiKey
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
    }

    // --- List of Services --
    val userService: UserService by lazy {
        retrofit.create(UserService::class.java)
    }

    val tableService: TableService by lazy {
        retrofit.create(TableService::class.java)
    }

    val orderService: OrderService by lazy {
        retrofit.create(OrderService::class.java)
    }

    val productService: ProductService by lazy {
        retrofit.create(ProductService::class.java)
    }

    val preparationQueueService: PreparationQueueService by lazy {
        retrofit.create(PreparationQueueService::class.java)
    }

    val printService: PrintService by lazy {
        retrofit.create(PrintService::class.java)
    }
}