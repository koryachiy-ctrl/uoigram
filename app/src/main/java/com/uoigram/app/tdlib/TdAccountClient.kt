package com.uoigram.app.tdlib

import android.content.Context
import android.os.Build
import com.uoigram.app.data.AccountMeta
import com.uoigram.app.data.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import org.drinkless.tdlib.Client
import org.drinkless.tdlib.TdApi
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume

sealed class TdAuthState {
    data object Initializing : TdAuthState()
    data object WaitTdlibParameters : TdAuthState()
    data object WaitPhoneNumber : TdAuthState()
    data class WaitCode(val phoneHint: String = "") : TdAuthState()
    data class WaitPassword(val hint: String = "") : TdAuthState()
    data object Ready : TdAuthState()
    data object LoggedOut : TdAuthState()
    data class Error(val message: String) : TdAuthState()
}

data class TdChatSummary(
    val id: Long,
    val title: String,
    val lastMessageText: String,
    val lastMessageTimestamp: Int,
    val unreadCount: Int,
    val avatarPath: String?,
    val isBot: Boolean,
    val isPrivate: Boolean,
    val userId: Long?,
    val username: String?
)

data class TdMessageItem(
    val id: Long,
    val chatId: Long,
    val isOutgoing: Boolean,
    val senderName: String,
    val text: String,
    val timestamp: Int,
    val replyToMessageId: Long? = null
)

class TdAccountClient(
    private val context: Context,
    val accountId: String,
    private val settings: SettingsRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var client: Client? = null

    private val _authState = MutableStateFlow<TdAuthState>(TdAuthState.Initializing)
    val authState: StateFlow<TdAuthState> = _authState.asStateFlow()

    private val _me = MutableStateFlow<TdApi.User?>(null)
    val me: StateFlow<TdApi.User?> = _me.asStateFlow()

    private val _chats = MutableStateFlow<List<TdChatSummary>>(emptyList())
    val chats: StateFlow<List<TdChatSummary>> = _chats.asStateFlow()

    private val _authError = MutableStateFlow<String?>(null)
    val authError: StateFlow<String?> = _authError.asStateFlow()

    private val _updates = MutableSharedFlow<TdApi.Object>(extraBufferCapacity = 128)
    val updates: SharedFlow<TdApi.Object> = _updates.asSharedFlow()

    private val usersMap = ConcurrentHashMap<Long, TdApi.User>()
    private val chatsMap = ConcurrentHashMap<Long, TdApi.Chat>()
    private val filePaths = ConcurrentHashMap<Int, String>()

    @Synchronized
    fun start(apiId: Int, apiHash: String) {
        if (client != null) return
        ensureNativeLoaded()

        client = Client.create(
            { obj ->
                if (obj != null) {
                    handleUpdate(obj, apiId, apiHash)
                    _updates.tryEmit(obj)
                }
            },
            { e -> e?.printStackTrace() },
            { e -> e?.printStackTrace() }
        )

        scope.launch {
            sendSuspend(TdApi.SetLogVerbosityLevel(1))
        }
    }

    private fun handleUpdate(obj: TdApi.Object, apiId: Int, apiHash: String) {
        when (obj) {
            is TdApi.UpdateAuthorizationState -> {
                handleAuthState(obj.authorizationState, apiId, apiHash)
            }
            is TdApi.UpdateUser -> {
                usersMap[obj.user.id] = obj.user
                obj.user.profilePhoto?.small?.let { file ->
                    if (file.local?.isDownloadingCompleted == true && file.local.path.isNotBlank()) {
                        filePaths[file.id] = file.local.path
                    } else if (file.id != 0) {
                        requestFileDownload(file.id)
                    }
                }
                if (_me.value?.id == obj.user.id) {
                    _me.value = obj.user
                    syncAccountMeta(obj.user)
                }
                refreshChatListSnapshot()
            }
            is TdApi.UpdateNewChat -> {
                chatsMap[obj.chat.id] = obj.chat
                obj.chat.photo?.small?.let { file ->
                    if (file.local?.isDownloadingCompleted == true && file.local.path.isNotBlank()) {
                        filePaths[file.id] = file.local.path
                    } else if (file.id != 0) {
                        requestFileDownload(file.id)
                    }
                }
                refreshChatListSnapshot()
            }
            is TdApi.UpdateChatTitle -> {
                chatsMap[obj.chatId]?.let {
                    it.title = obj.title
                    refreshChatListSnapshot()
                }
            }
            is TdApi.UpdateChatLastMessage -> {
                chatsMap[obj.chatId]?.let {
                    it.lastMessage = obj.lastMessage
                    refreshChatListSnapshot()
                }
            }
            is TdApi.UpdateChatReadInbox -> {
                chatsMap[obj.chatId]?.let {
                    it.unreadCount = obj.unreadCount
                    refreshChatListSnapshot()
                }
            }
            is TdApi.UpdateFile -> {
                val file = obj.file
                if (file.local?.isDownloadingCompleted == true && file.local.path.isNotBlank()) {
                    filePaths[file.id] = file.local.path
                    _me.value?.let { meUser ->
                        if (meUser.profilePhoto?.small?.id == file.id) {
                            syncAccountMeta(meUser)
                        }
                    }
                    refreshChatListSnapshot()
                }
            }
        }
    }

    private fun handleAuthState(state: TdApi.AuthorizationState, apiId: Int, apiHash: String) {
        when (state) {
            is TdApi.AuthorizationStateWaitTdlibParameters -> {
                _authState.value = TdAuthState.WaitTdlibParameters
                val baseDir = File(context.filesDir, "tdlib/$accountId")
                baseDir.mkdirs()
                val params = TdApi.SetTdlibParameters().apply {
                    useTestDc = false
                    databaseDirectory = File(baseDir, "db").absolutePath
                    filesDirectory = File(baseDir, "files").absolutePath
                    databaseEncryptionKey = ByteArray(0)
                    useFileDatabase = true
                    useChatInfoDatabase = true
                    useMessageDatabase = true
                    useSecretChats = false
                    this.apiId = apiId
                    this.apiHash = apiHash
                    systemLanguageCode = "ru"
                    deviceModel = Build.MODEL ?: "Android"
                    systemVersion = Build.VERSION.RELEASE ?: "14"
                    applicationVersion = "1.0.0 beta"
                }
                scope.launch {
                    val res = sendSuspend(params)
                    if (res is TdApi.Error) {
                        _authError.value = res.message
                    }
                }
            }
            is TdApi.AuthorizationStateWaitPhoneNumber -> {
                _authError.value = null
                _authState.value = TdAuthState.WaitPhoneNumber
            }
            is TdApi.AuthorizationStateWaitCode -> {
                _authError.value = null
                _authState.value = TdAuthState.WaitCode(
                    phoneHint = state.codeInfo?.phoneNumber ?: ""
                )
            }
            is TdApi.AuthorizationStateWaitPassword -> {
                _authError.value = null
                _authState.value = TdAuthState.WaitPassword(
                    hint = state.passwordHint ?: ""
                )
            }
            is TdApi.AuthorizationStateReady -> {
                _authError.value = null
                _authState.value = TdAuthState.Ready
                scope.launch {
                    fetchMe()
                    loadChats()
                }
            }
            is TdApi.AuthorizationStateLoggingOut,
            is TdApi.AuthorizationStateClosing,
            is TdApi.AuthorizationStateClosed -> {
                _authState.value = TdAuthState.LoggedOut
                client = null
            }
        }
    }

    private fun syncAccountMeta(user: TdApi.User) {
        val fullName = listOf(user.firstName, user.lastName)
            .filter { it.isNotBlank() }
            .joinToString(" ")
            .ifBlank { user.usernames?.activeUsernames?.firstOrNull() ?: accountId }
        val avatarId = user.profilePhoto?.small?.id ?: 0
        val avatarPath = filePaths[avatarId] ?: user.profilePhoto?.small?.local?.path?.ifBlank { null }
        settings.updateAccountMeta(
            AccountMeta(
                accountId = accountId,
                displayName = fullName,
                phone = user.phoneNumber ?: "",
                avatarPath = avatarPath
            )
        )
    }

    private suspend fun fetchMe() {
        val res = sendSuspend(TdApi.GetMe())
        if (res is TdApi.User) {
            usersMap[res.id] = res
            _me.value = res
            res.profilePhoto?.small?.let { file ->
                if (file.local?.isDownloadingCompleted == true && file.local.path.isNotBlank()) {
                    filePaths[file.id] = file.local.path
                } else if (file.id != 0) {
                    requestFileDownload(file.id)
                }
            }
            syncAccountMeta(res)
        }
    }

    suspend fun sendPhoneNumber(phone: String) {
        _authError.value = null
        val fn = TdApi.SetAuthenticationPhoneNumber().apply {
            phoneNumber = phone.trim()
            settings = TdApi.PhoneNumberAuthenticationSettings()
        }
        val res = sendSuspend(fn)
        if (res is TdApi.Error) {
            _authError.value = res.message
        }
    }

    suspend fun sendCode(code: String) {
        _authError.value = null
        val res = sendSuspend(TdApi.CheckAuthenticationCode(code.trim()))
        if (res is TdApi.Error) {
            _authError.value = res.message
        }
    }

    suspend fun sendPassword(password: String) {
        _authError.value = null
        val res = sendSuspend(TdApi.CheckAuthenticationPassword(password))
        if (res is TdApi.Error) {
            _authError.value = res.message
        }
    }

    suspend fun loadChats(limit: Int = 60) {
        sendSuspend(TdApi.LoadChats(TdApi.ChatListMain(), limit))
        val chatsRes = sendSuspend(TdApi.GetChats(TdApi.ChatListMain(), limit))
        if (chatsRes is TdApi.Chats) {
            chatsRes.chatIds.forEach { chatId ->
                if (!chatsMap.containsKey(chatId)) {
                    val chatObj = sendSuspend(TdApi.GetChat(chatId))
                    if (chatObj is TdApi.Chat) {
                        chatsMap[chatObj.id] = chatObj
                    }
                }
            }
            refreshChatListSnapshot()
        }
    }

    suspend fun searchPublicChat(username: String): TdChatSummary? {
        val clean = username.trim().removePrefix("@")
        if (clean.isBlank()) return null
        val res = sendSuspend(TdApi.SearchPublicChat(clean))
        if (res is TdApi.Chat) {
            chatsMap[res.id] = res
            val type = res.type
            if (type is TdApi.ChatTypePrivate) {
                val u = sendSuspend(TdApi.GetUser(type.userId))
                if (u is TdApi.User) usersMap[u.id] = u
            }
            refreshChatListSnapshot()
            return toChatSummary(res)
        }
        return null
    }

    suspend fun getChatHistory(chatId: Long, fromMessageId: Long = 0L, limit: Int = 50): List<TdMessageItem> {
        val fn = TdApi.GetChatHistory().apply {
            this.chatId = chatId
            this.fromMessageId = fromMessageId
            this.offset = 0
            this.limit = limit
            this.onlyLocal = false
        }
        val res = sendSuspend(fn)
        if (res is TdApi.Messages) {
            return res.messages.map { toMessageItem(it) }.reversed()
        }
        return emptyList()
    }

    suspend fun sendTextMessage(chatId: Long, text: String, replyToMessageId: Long? = null): Boolean {
        if (text.isBlank()) return false
        val content = TdApi.InputMessageText().apply {
            this.text = TdApi.FormattedText(text.trim(), null)
        }
        val fn = TdApi.SendMessage().apply {
            this.chatId = chatId
            if (replyToMessageId != null && replyToMessageId != 0L) {
                this.replyTo = TdApi.InputMessageReplyToMessage().apply {
                    this.messageId = replyToMessageId
                }
            }
            this.inputMessageContent = content
        }
        val res = sendSuspend(fn)
        return res is TdApi.Message
    }

    suspend fun logOut() {
        sendSuspend(TdApi.LogOut())
    }

    fun getChatTitle(chatId: Long): String {
        return chatsMap[chatId]?.title ?: "Чат"
    }

    fun getChatSummary(chatId: Long): TdChatSummary? {
        return chatsMap[chatId]?.let { toChatSummary(it) }
    }

    fun toMessageItem(msg: TdApi.Message): TdMessageItem {
        val sender = when (val s = msg.senderId) {
            is TdApi.MessageSenderUser -> {
                val u = usersMap[s.userId]
                if (u != null) listOf(u.firstName, u.lastName).filter { it.isNotBlank() }.joinToString(" ")
                else "Пользователь"
            }
            is TdApi.MessageSenderChat -> chatsMap[s.chatId]?.title ?: "Чат"
            else -> ""
        }
        val replyId = (msg.replyTo as? TdApi.MessageReplyToMessage)?.messageId
        return TdMessageItem(
            id = msg.id,
            chatId = msg.chatId,
            isOutgoing = msg.isOutgoing,
            senderName = sender,
            text = extractMessageText(msg.content),
            timestamp = msg.date,
            replyToMessageId = replyId
        )
    }

    private fun extractMessageText(content: TdApi.MessageContent?): String {
        return when (content) {
            is TdApi.MessageText -> content.text?.text ?: ""
            is TdApi.MessagePhoto -> {
                val cap = content.caption?.text.orEmpty()
                if (cap.isNotBlank()) "📷 $cap" else "📷 Фотография"
            }
            is TdApi.MessageVideo -> {
                val cap = content.caption?.text.orEmpty()
                if (cap.isNotBlank()) "🎬 $cap" else "🎬 Видео"
            }
            is TdApi.MessageVoiceNote -> "🎤 Голосовое сообщение"
            is TdApi.MessageVideoNote -> "⭕ Видеосообщение"
            is TdApi.MessageAudio -> "🎵 Аудио"
            is TdApi.MessageDocument -> {
                val name = content.document?.fileName ?: "Файл"
                val cap = content.caption?.text.orEmpty()
                if (cap.isNotBlank()) "📎 $name: $cap" else "📎 $name"
            }
            is TdApi.MessageSticker -> "${content.sticker?.emoji ?: "✨"} Стикер"
            is TdApi.MessageAnimation -> "🎞 GIF"
            is TdApi.MessageLocation -> "📍 Геопозиция"
            is TdApi.MessageContact -> "👤 Контакт"
            is TdApi.MessageCall -> "📞 Звонок"
            else -> "Сообщение"
        }
    }

    private fun requestFileDownload(fileId: Int) {
        scope.launch {
            sendSuspend(TdApi.DownloadFile(fileId, 1, 0, 0, false))
        }
    }

    private fun refreshChatListSnapshot() {
        val sorted = chatsMap.values
            .map { toChatSummary(it) }
            .sortedByDescending { it.lastMessageTimestamp }
        _chats.value = sorted
    }

    private fun toChatSummary(chat: TdApi.Chat): TdChatSummary {
        val type = chat.type
        val userId = (type as? TdApi.ChatTypePrivate)?.userId
        val user = userId?.let { usersMap[it] }
        val isBot = user?.type is TdApi.UserTypeBot
        val username = user?.usernames?.activeUsernames?.firstOrNull()
        val avatarId = chat.photo?.small?.id ?: 0
        val avatarPath = filePaths[avatarId] ?: chat.photo?.small?.local?.path?.ifBlank { null }
        return TdChatSummary(
            id = chat.id,
            title = chat.title.ifBlank { "Без названия" },
            lastMessageText = extractMessageText(chat.lastMessage?.content),
            lastMessageTimestamp = chat.lastMessage?.date ?: 0,
            unreadCount = chat.unreadCount,
            avatarPath = avatarPath,
            isBot = isBot,
            isPrivate = type is TdApi.ChatTypePrivate,
            userId = userId,
            username = username
        )
    }

    suspend fun sendSuspend(function: TdApi.Function<*>): TdApi.Object? {
        val activeClient = client ?: return null
        return suspendCancellableCoroutine { cont ->
            activeClient.send(function) { result ->
                if (cont.isActive) {
                    cont.resume(result)
                }
            }
        }
    }

    companion object {
        @Volatile
        private var nativeLoaded = false

        @Synchronized
        fun ensureNativeLoaded() {
            if (!nativeLoaded) {
                try {
                    System.loadLibrary("tdjni")
                } catch (_: UnsatisfiedLinkError) {
                    try {
                        System.loadLibrary("tdjson")
                    } catch (_: UnsatisfiedLinkError) {}
                }
                nativeLoaded = true
            }
        }
    }
}
