package com.example

import android.app.Application
import android.content.Context
import com.example.data.local.ReminderPreferences
import com.example.data.local.VadePlanDatabase
import com.example.data.network.ExchangeRateService
import com.example.data.network.GeminiFinancialService
import com.example.data.network.HostAllowlistInterceptor
import com.example.data.network.ResponseSizeLimitInterceptor
import com.example.data.network.StockMarketService
import com.example.data.repository.DebtRepository
import okhttp3.ConnectionSpec
import okhttp3.OkHttpClient

class VadePlanAppContainer(appContext: Context) {
    private val context: Context = appContext.applicationContext

    val sharedOkHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectionSpecs(listOf(ConnectionSpec.MODERN_TLS))
            .followSslRedirects(false)
            .addInterceptor(HostAllowlistInterceptor())
            .addNetworkInterceptor(HostAllowlistInterceptor())
            .addInterceptor(ResponseSizeLimitInterceptor())
            .build()
    }

    val database: VadePlanDatabase by lazy {
        VadePlanDatabase.getInstance(context)
    }

    val reminderPreferences: ReminderPreferences by lazy {
        ReminderPreferences(context)
    }

    val exchangeRateService: ExchangeRateService by lazy {
        ExchangeRateService(sharedOkHttpClient)
    }

    val stockMarketService: StockMarketService by lazy {
        StockMarketService(sharedOkHttpClient)
    }

    val geminiFinancialService: GeminiFinancialService by lazy {
        GeminiFinancialService(sharedOkHttpClient)
    }

    val debtRepository: DebtRepository by lazy {
        DebtRepository(
            dao = database.vadePlanDao(),
            reminderPreferences = reminderPreferences,
            exchangeRateService = exchangeRateService,
            stockMarketService = stockMarketService,
        )
    }
}

class VadePlanApplication : Application() {
    val container: VadePlanAppContainer by lazy {
        VadePlanAppContainer(this)
    }

    companion object {
        @Volatile
        private var fallbackContainer: VadePlanAppContainer? = null

        fun container(context: Context): VadePlanAppContainer {
            val app = context.applicationContext as? VadePlanApplication
            if (app != null) return app.container
            return fallbackContainer ?: synchronized(this) {
                fallbackContainer ?: VadePlanAppContainer(context.applicationContext).also {
                    fallbackContainer = it
                }
            }
        }
    }
}
