package com.aayush.simpleai.di

import android.content.Context
import com.aayush.simpleai.util.AndroidDownloadProvider
import com.aayush.simpleai.util.BackgroundDownloadService
import com.aayush.simpleai.util.DownloadProvider
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.Module
import org.koin.dsl.module

actual val platformModule: Module = module {
    single<DownloadProvider> { AndroidDownloadProvider(get()) }
    single { BackgroundDownloadService(get()) }
}

/**
 * Android entry point for Koin. Registers the application context so that
 * [AndroidDownloadProvider] and [BackgroundDownloadService] can resolve a [Context]
 * via [androidContext]. Call this once from the Application's onCreate.
 */
fun initKoinAndroid(context: Context) {
    initKoin {
        androidContext(context)
    }
}
