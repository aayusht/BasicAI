package com.aayush.simpleai

import android.app.Application
import com.aayush.simpleai.db.initAppDatabase
import com.aayush.simpleai.di.initKoinAndroid

class MainApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        initAppDatabase(this)
        initKoinAndroid(this)
    }
}
