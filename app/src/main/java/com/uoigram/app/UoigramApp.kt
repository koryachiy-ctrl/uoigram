package com.uoigram.app

import android.app.Application
import com.uoigram.app.data.SettingsRepository
import com.uoigram.app.tdlib.TelegramManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class UoigramApp : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var settingsRepository: SettingsRepository
        private set

    lateinit var telegramManager: TelegramManager
        private set

    override fun onCreate() {
        super.onCreate()
        settingsRepository = SettingsRepository(this)
        telegramManager = TelegramManager(this, settingsRepository)
        // Инициализация TDLib в фоне для мгновенного запуска приложения
        appScope.launch {
            telegramManager.initializeSavedAccountsIfReady()
        }
    }
}
