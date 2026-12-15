package com.uoigram.app

import android.app.Application
import com.uoigram.app.data.SettingsRepository
import com.uoigram.app.tdlib.TelegramManager

class UoigramApp : Application() {
    lateinit var settingsRepository: SettingsRepository
        private set

    lateinit var telegramManager: TelegramManager
        private set

    override fun onCreate() {
        super.onCreate()
        settingsRepository = SettingsRepository(this)
        telegramManager = TelegramManager(this, settingsRepository)
        telegramManager.initializeSavedAccountsIfReady()
    }
}
