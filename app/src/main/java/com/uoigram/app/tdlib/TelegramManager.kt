package com.uoigram.app.tdlib

import android.content.Context
import com.uoigram.app.data.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.concurrent.ConcurrentHashMap

class TelegramManager(
    private val context: Context,
    val settings: SettingsRepository
) {
    private val clients = ConcurrentHashMap<String, TdAccountClient>()

    private val _activeClient = MutableStateFlow(getOrCreateClient(settings.activeAccountId.value))
    val activeClient: StateFlow<TdAccountClient> = _activeClient.asStateFlow()

    fun getOrCreateClient(accountId: String): TdAccountClient {
        return clients.getOrPut(accountId) {
            TdAccountClient(context, accountId, settings)
        }
    }

    fun initializeSavedAccountsIfReady() {
        val apiId = settings.apiId.value
        val apiHash = settings.apiHash.value
        if (apiId > 0 && apiHash.isNotBlank()) {
            settings.accountIds.value.forEach { accId ->
                getOrCreateClient(accId).start(apiId, apiHash)
            }
            _activeClient.value = getOrCreateClient(settings.activeAccountId.value)
        }
    }

    fun startAccount(accountId: String) {
        val apiId = settings.apiId.value
        val apiHash = settings.apiHash.value
        if (apiId > 0 && apiHash.isNotBlank()) {
            val client = getOrCreateClient(accountId)
            client.start(apiId, apiHash)
            settings.setActiveAccount(accountId)
            _activeClient.value = client
        }
    }

    fun switchAccount(accountId: String) {
        settings.setActiveAccount(accountId)
        val client = getOrCreateClient(accountId)
        val apiId = settings.apiId.value
        val apiHash = settings.apiHash.value
        if (apiId > 0 && apiHash.isNotBlank()) {
            client.start(apiId, apiHash)
        }
        _activeClient.value = client
    }

    fun addNewAccount(): String {
        val newId = settings.createNextAccountId()
        startAccount(newId)
        return newId
    }

    companion object {
        fun getMoscowGreeting(): String {
            val mskTime = ZonedDateTime.now(ZoneId.of("Europe/Moscow"))
            val hour = mskTime.hour
            return when (hour) {
                in 5..11 -> "Доброе утро"
                in 12..16 -> "Добрый день"
                in 17..22 -> "Добрый вечер"
                else -> "Доброй ночи"
            }
        }
    }
}
