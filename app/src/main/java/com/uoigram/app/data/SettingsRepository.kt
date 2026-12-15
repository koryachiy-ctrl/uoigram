package com.uoigram.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

data class AccountMeta(
    val accountId: String,
    val displayName: String,
    val phone: String = "",
    val avatarPath: String? = null
)

data class BotBinding(
    val id: String,
    val chatId: Long,
    val username: String,
    val botTitle: String,
    val accountId: String,
    val botAvatarPath: String? = null,
    val enabled: Boolean = true
)

data class SpecialChatConfig(
    val chatId: Long,
    val title: String,
    val accountId: String
)

class SettingsRepository(context: Context) {
    private val prefs = context.getSharedPreferences("uoigram_prefs", Context.MODE_PRIVATE)

    private val _apiId = MutableStateFlow(prefs.getInt(KEY_API_ID, 0))
    val apiId: StateFlow<Int> = _apiId.asStateFlow()

    private val _apiHash = MutableStateFlow(prefs.getString(KEY_API_HASH, "") ?: "")
    val apiHash: StateFlow<String> = _apiHash.asStateFlow()

    private val _accountIds = MutableStateFlow(loadAccountIds())
    val accountIds: StateFlow<List<String>> = _accountIds.asStateFlow()

    private val _activeAccountId = MutableStateFlow(
        prefs.getString(KEY_ACTIVE_ACCOUNT, "acc_1") ?: "acc_1"
    )
    val activeAccountId: StateFlow<String> = _activeAccountId.asStateFlow()

    private val _accountMetas = MutableStateFlow(loadAccountMetas())
    val accountMetas: StateFlow<Map<String, AccountMeta>> = _accountMetas.asStateFlow()

    private val _botBindings = MutableStateFlow(loadBotBindings())
    val botBindings: StateFlow<List<BotBinding>> = _botBindings.asStateFlow()

    private val _specialChat = MutableStateFlow(loadSpecialChat())
    val specialChat: StateFlow<SpecialChatConfig?> = _specialChat.asStateFlow()

    fun hasValidApiCredentials(): Boolean =
        _apiId.value > 0 && _apiHash.value.isNotBlank()

    fun saveApiCredentials(id: Int, hash: String) {
        prefs.edit()
            .putInt(KEY_API_ID, id)
            .putString(KEY_API_HASH, hash.trim())
            .apply()
        _apiId.value = id
        _apiHash.value = hash.trim()
    }

    fun setActiveAccount(accountId: String) {
        if (!_accountIds.value.contains(accountId)) {
            val updated = _accountIds.value + accountId
            saveAccountIds(updated)
        }
        prefs.edit().putString(KEY_ACTIVE_ACCOUNT, accountId).apply()
        _activeAccountId.value = accountId
    }

    fun createNextAccountId(): String {
        val existing = _accountIds.value
        var index = existing.size + 1
        while (existing.contains("acc_$index")) {
            index++
        }
        val newId = "acc_$index"
        saveAccountIds(existing + newId)
        return newId
    }

    fun removeAccount(accountId: String) {
        val updated = _accountIds.value.filterNot { it == accountId }.ifEmpty { listOf("acc_1") }
        saveAccountIds(updated)
        val metas = _accountMetas.value.toMutableMap().apply { remove(accountId) }
        saveAccountMetas(metas)
        if (_activeAccountId.value == accountId) {
            setActiveAccount(updated.first())
        }
    }

    fun updateAccountMeta(meta: AccountMeta) {
        val updated = _accountMetas.value.toMutableMap()
        updated[meta.accountId] = meta
        saveAccountMetas(updated)
    }

    fun addOrUpdateBotBinding(binding: BotBinding) {
        val current = _botBindings.value.toMutableList()
        val idx = current.indexOfFirst { it.id == binding.id || (it.chatId == binding.chatId && it.accountId == binding.accountId) }
        if (idx >= 0) {
            current[idx] = binding
        } else {
            current.add(binding)
        }
        saveBotBindings(current)
    }

    fun toggleBotBinding(botId: String, enabled: Boolean) {
        val updated = _botBindings.value.map {
            if (it.id == botId) it.copy(enabled = enabled) else it
        }
        saveBotBindings(updated)
    }

    fun removeBotBinding(botId: String) {
        saveBotBindings(_botBindings.value.filterNot { it.id == botId })
    }

    fun setSpecialChat(config: SpecialChatConfig?) {
        if (config == null) {
            prefs.edit().remove(KEY_SPECIAL_CHAT).apply()
        } else {
            val obj = JSONObject().apply {
                put("chatId", config.chatId)
                put("title", config.title)
                put("accountId", config.accountId)
            }
            prefs.edit().putString(KEY_SPECIAL_CHAT, obj.toString()).apply()
        }
        _specialChat.value = config
    }

    private fun loadAccountIds(): List<String> {
        val raw = prefs.getString(KEY_ACCOUNT_IDS, null) ?: return listOf("acc_1")
        return try {
            val arr = JSONArray(raw)
            val list = (0 until arr.length()).map { arr.getString(it) }
            list.ifEmpty { listOf("acc_1") }
        } catch (_: Exception) {
            listOf("acc_1")
        }
    }

    private fun saveAccountIds(ids: List<String>) {
        val arr = JSONArray(ids)
        prefs.edit().putString(KEY_ACCOUNT_IDS, arr.toString()).apply()
        _accountIds.value = ids
    }

    private fun loadAccountMetas(): Map<String, AccountMeta> {
        val raw = prefs.getString(KEY_ACCOUNT_METAS, null) ?: return emptyMap()
        return try {
            val arr = JSONArray(raw)
            val map = mutableMapOf<String, AccountMeta>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val id = obj.getString("accountId")
                map[id] = AccountMeta(
                    accountId = id,
                    displayName = obj.optString("displayName", id),
                    phone = obj.optString("phone", ""),
                    avatarPath = obj.optString("avatarPath", "").ifBlank { null }
                )
            }
            map
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun saveAccountMetas(metas: Map<String, AccountMeta>) {
        val arr = JSONArray()
        metas.values.forEach { meta ->
            arr.put(JSONObject().apply {
                put("accountId", meta.accountId)
                put("displayName", meta.displayName)
                put("phone", meta.phone)
                put("avatarPath", meta.avatarPath ?: "")
            })
        }
        prefs.edit().putString(KEY_ACCOUNT_METAS, arr.toString()).apply()
        _accountMetas.value = metas
    }

    private fun loadBotBindings(): List<BotBinding> {
        val raw = prefs.getString(KEY_BOT_BINDINGS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                BotBinding(
                    id = o.getString("id"),
                    chatId = o.getLong("chatId"),
                    username = o.optString("username", ""),
                    botTitle = o.getString("botTitle"),
                    accountId = o.getString("accountId"),
                    botAvatarPath = o.optString("botAvatarPath", "").ifBlank { null },
                    enabled = o.optBoolean("enabled", true)
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveBotBindings(list: List<BotBinding>) {
        val arr = JSONArray()
        list.forEach { b ->
            arr.put(JSONObject().apply {
                put("id", b.id)
                put("chatId", b.chatId)
                put("username", b.username)
                put("botTitle", b.botTitle)
                put("accountId", b.accountId)
                put("botAvatarPath", b.botAvatarPath ?: "")
                put("enabled", b.enabled)
            })
        }
        prefs.edit().putString(KEY_BOT_BINDINGS, arr.toString()).apply()
        _botBindings.value = list
    }

    private fun loadSpecialChat(): SpecialChatConfig? {
        val raw = prefs.getString(KEY_SPECIAL_CHAT, null) ?: return null
        return try {
            val o = JSONObject(raw)
            SpecialChatConfig(
                chatId = o.getLong("chatId"),
                title = o.getString("title"),
                accountId = o.getString("accountId")
            )
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        private const val KEY_API_ID = "api_id"
        private const val KEY_API_HASH = "api_hash"
        private const val KEY_ACCOUNT_IDS = "account_ids"
        private const val KEY_ACTIVE_ACCOUNT = "active_account_id"
        private const val KEY_ACCOUNT_METAS = "account_metas"
        private const val KEY_BOT_BINDINGS = "bot_bindings"
        private const val KEY_SPECIAL_CHAT = "special_chat"
    }
}
