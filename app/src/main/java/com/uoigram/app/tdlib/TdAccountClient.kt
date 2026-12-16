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
    val isChannel: Boolean,
    val isGroup: Boolean,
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
    val replyToMessageId: Long? = null,
    val photoFileId: Int? = null,
    val stickerFileId: Int? = null,
    val stickerEmoji: String? = null
)

data class TdStickerItem(
    val fileId: Int,
    val thumbnailFileId: Int?,
    val emoji: String,
    val format: TdApi.StickerFormat
)

data class TdStickerSetSummary(
    val id: Long,
    val title: String,
    val stickers: List<TdStickerItem>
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

    private val _myBio = MutableStateFlow("")
    val myBio: StateFlow<String> = _myBio.asStateFlow()

    private val _chats = MutableStateFlow<List<TdChatSummary>>(emptyList())
    val chats: StateFlow<List<TdChatSummary>> = _chats.asStateFlow()

    private val _authError = MutableStateFlow<String?>(null)
    val authError: StateFlow<String?> = _authError.asStateFlow()

    private val _filePaths = MutableStateFlow<Map<Int, String>>(emptyMap())
    val filePaths: StateFlow<Map<Int, String>> = _filePaths.asStateFlow()

    private val _readOutboxMap = MutableStateFlow<Map<Long, Long>>(emptyMap())
    val readOutboxMap: StateFlow<Map<Long, Long>> = _readOutboxMap.asStateFlow()

    private val _tdlibVersion = MutableStateFlow("1.8")
    val tdlibVersion: StateFlow<String> = _tdlibVersion.asStateFlow()

    private val _isOnline = MutableStateFlow(false)
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    private val _updates = MutableSharedFlow<TdApi.Object>(extraBufferCapacity = 128)
    val updates: SharedFlow<TdApi.Object> = _updates.asSharedFlow()

    private val usersMap = ConcurrentHashMap<Long, TdApi.User>()
    private val chatsMap = ConcurrentHashMap<Long, TdApi.Chat>()
    private val filePathsMap = ConcurrentHashMap<Int, String>()
    private val outboxReadIds = ConcurrentHashMap<Long, Long>()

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
                trackAndDownloadFile(obj.user.profilePhoto?.small)
                if (_me.value?.id == obj.user.id) {
                    _me.value = obj.user
                    syncAccountMeta(obj.user)
                }
                refreshChatListSnapshot()
            }
            is TdApi.UpdateUserFullInfo -> {
                if (_me.value?.id == obj.userId) {
                    _myBio.value = obj.userFullInfo.bio?.text ?: ""
                }
            }
            is TdApi.UpdateNewChat -> {
                chatsMap[obj.chat.id] = obj.chat
                outboxReadIds[obj.chat.id] = obj.chat.lastReadOutboxMessageId
                _readOutboxMap.value = outboxReadIds.toMap()
                trackAndDownloadFile(obj.chat.photo?.small)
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
            is TdApi.UpdateChatReadOutbox -> {
                outboxReadIds[obj.chatId] = obj.lastReadOutboxMessageId
                _readOutboxMap.value = outboxReadIds.toMap()
            }
            is TdApi.UpdateFile -> {
                val file = obj.file
                if (file.local?.isDownloadingCompleted == true && file.local.path.isNotBlank()) {
                    filePathsMap[file.id] = file.local.path
                    _filePaths.value = filePathsMap.toMap()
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
                    setOnline(false)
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
        val avatarPath = filePathsMap[avatarId] ?: user.profilePhoto?.small?.local?.path?.ifBlank { null }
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
        val ver = sendSuspend(TdApi.GetOption("version"))
        if (ver is TdApi.OptionValueString && ver.value.isNotBlank()) {
            _tdlibVersion.value = ver.value
        }
        val res = sendSuspend(TdApi.GetMe())
        if (res is TdApi.User) {
            usersMap[res.id] = res
            _me.value = res
            trackAndDownloadFile(res.profilePhoto?.small)
            syncAccountMeta(res)
            val full = sendSuspend(TdApi.GetUserFullInfo(res.id))
            if (full is TdApi.UserFullInfo) {
                _myBio.value = full.bio?.text ?: ""
            }
        }
    }

    suspend fun updateMyBio(bio: String): Boolean {
        val clean = bio.trim()
        val res = sendSuspend(TdApi.SetBio(clean))
        if (res is TdApi.Ok) {
            _myBio.value = clean
            return true
        }
        return false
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
                        outboxReadIds[chatObj.id] = chatObj.lastReadOutboxMessageId
                        trackAndDownloadFile(chatObj.photo?.small)
                    }
                }
            }
            _readOutboxMap.value = outboxReadIds.toMap()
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

    suspend fun setOnline(online: Boolean) {
        _isOnline.value = online
        sendSuspend(TdApi.SetOption("online", TdApi.OptionValueBoolean(online)))
    }

    suspend fun getChatHistory(
        chatId: Long,
        fromMessageId: Long = 0L,
        offset: Int = 0,
        limit: Int = 50,
        onlyLocal: Boolean = false
    ): List<TdMessageItem> {
        val fn = TdApi.GetChatHistory().apply {
            this.chatId = chatId
            this.fromMessageId = fromMessageId
            this.offset = offset
            this.limit = limit
            this.onlyLocal = onlyLocal
        }
        val res = sendSuspend(fn)
        if (res is TdApi.Messages) {
            return res.messages.map { toMessageItem(it) }.reversed()
        }
        return emptyList()
    }

    suspend fun getPinnedMessage(chatId: Long): TdMessageItem? {
        val fn = TdApi.GetChatPinnedMessage().apply {
            this.chatId = chatId
        }
        val res = sendSuspend(fn)
        return if (res is TdApi.Message) toMessageItem(res) else null
    }

    suspend fun editTextMessage(chatId: Long, messageId: Long, newText: String): Boolean {
        if (newText.isBlank()) return false
        val content = TdApi.InputMessageText().apply {
            this.text = TdApi.FormattedText(newText.trim(), null)
        }
        val fn = TdApi.EditMessageText().apply {
            this.chatId = chatId
            this.messageId = messageId
            this.inputMessageContent = content
        }
        val res = sendSuspend(fn)
        return res is TdApi.Message
    }

    suspend fun deleteMessages(chatId: Long, messageIds: LongArray, revokeForAll: Boolean): Boolean {
        val fn = TdApi.DeleteMessages().apply {
            this.chatId = chatId
            this.messageIds = messageIds
            this.revoke = revokeForAll
        }
        val res = sendSuspend(fn)
        return res is TdApi.Ok
    }

    suspend fun pinMessage(chatId: Long, messageId: Long): Boolean {
        val fn = TdApi.PinChatMessage().apply {
            this.chatId = chatId
            this.messageId = messageId
            this.disableNotification = false
            this.onlyForSelf = false
        }
        val res = sendSuspend(fn)
        return res is TdApi.Ok
    }

    fun extractContentText(content: TdApi.MessageContent?): String = extractMessageText(content)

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

    suspend fun sendPhotoFile(chatId: Long, localPath: String, caption: String = ""): Boolean {
        val inputPhoto = TdApi.InputPhoto().apply {
            this.photo = TdApi.InputFileLocal(localPath)
        }
        val content = TdApi.InputMessagePhoto().apply {
            this.photo = inputPhoto
            if (caption.isNotBlank()) {
                this.caption = TdApi.FormattedText(caption.trim(), null)
            }
        }
        val fn = TdApi.SendMessage().apply {
            this.chatId = chatId
            this.inputMessageContent = content
        }
        val res = sendSuspend(fn)
        if (res is TdApi.Message) {
            val photoContent = res.content as? TdApi.MessagePhoto
            val fileId = photoContent?.photo?.sizes?.lastOrNull()?.photo?.id
            if (fileId != null && fileId != 0) {
                filePathsMap[fileId] = localPath
                _filePaths.value = filePathsMap.toMap()
            }
            return true
        }
        return false
    }

    suspend fun sendDocumentFile(chatId: Long, localPath: String): Boolean {
        val inputDoc = TdApi.InputDocument().apply {
            this.document = TdApi.InputFileLocal(localPath)
        }
        val content = TdApi.InputMessageDocument().apply {
            this.document = inputDoc
        }
        val fn = TdApi.SendMessage().apply {
            this.chatId = chatId
            this.inputMessageContent = content
        }
        val res = sendSuspend(fn)
        return res is TdApi.Message
    }

    suspend fun sendSticker(chatId: Long, item: TdStickerItem): Boolean {
        val inputSticker = TdApi.InputSticker().apply {
            this.sticker = TdApi.InputFileId(item.fileId)
        }
        val content = TdApi.InputMessageSticker().apply {
            this.sticker = inputSticker
            this.emoji = item.emoji
        }
        val fn = TdApi.SendMessage().apply {
            this.chatId = chatId
            this.inputMessageContent = content
        }
        val res = sendSuspend(fn)
        return res is TdApi.Message
    }

    suspend fun loadStickerSets(): List<TdStickerSetSummary> {
        val result = mutableListOf<TdStickerSetSummary>()

        val recentRes = sendSuspend(TdApi.GetRecentStickers(false))
        if (recentRes is TdApi.Stickers && recentRes.stickers.isNotEmpty()) {
            val items = recentRes.stickers.map { st -> toStickerItem(st) }
            result.add(TdStickerSetSummary(id = -1L, title = "Недавние", stickers = items))
        }

        val setsRes = sendSuspend(TdApi.GetInstalledStickerSets(TdApi.StickerTypeRegular()))
        if (setsRes is TdApi.StickerSets) {
            setsRes.sets.forEach { info ->
                val fullSet = sendSuspend(TdApi.GetStickerSet().apply { setId = info.id })
                if (fullSet is TdApi.StickerSet) {
                    val items = fullSet.stickers.map { st -> toStickerItem(st) }
                    if (items.isNotEmpty()) {
                        result.add(TdStickerSetSummary(id = fullSet.id, title = fullSet.title, stickers = items))
                    }
                }
            }
        }
        return result
    }

    private fun toStickerItem(st: TdApi.Sticker): TdStickerItem {
        val thumbFile = st.thumbnail?.file
        trackAndDownloadFile(thumbFile)
        if (st.format is TdApi.StickerFormatWebp) {
            trackAndDownloadFile(st.sticker)
        }
        return TdStickerItem(
            fileId = st.sticker.id,
            thumbnailFileId = thumbFile?.id ?: if (st.format is TdApi.StickerFormatWebp) st.sticker.id else null,
            emoji = st.emoji ?: "✨",
            format = st.format ?: TdApi.StickerFormatWebp()
        )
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

        var photoFileId: Int? = null
        var stickerFileId: Int? = null
        var stickerEmoji: String? = null

        when (val c = msg.content) {
            is TdApi.MessagePhoto -> {
                val bestPhoto = c.photo?.sizes?.lastOrNull()?.photo
                if (bestPhoto != null) {
                    photoFileId = bestPhoto.id
                    trackAndDownloadFile(bestPhoto, priority = 32)
                }
            }
            is TdApi.MessageSticker -> {
                stickerEmoji = c.sticker?.emoji
                val preview = c.sticker?.thumbnail?.file ?: c.sticker?.sticker
                if (preview != null) {
                    stickerFileId = preview.id
                    trackAndDownloadFile(preview, priority = 16)
                }
            }
        }

        return TdMessageItem(
            id = msg.id,
            chatId = msg.chatId,
            isOutgoing = msg.isOutgoing,
            senderName = sender,
            text = extractMessageText(msg.content),
            timestamp = msg.date,
            replyToMessageId = replyId,
            photoFileId = photoFileId,
            stickerFileId = stickerFileId,
            stickerEmoji = stickerEmoji
        )
    }

    private fun extractMessageText(content: TdApi.MessageContent?): String {
        return when (content) {
            is TdApi.MessageText -> content.text?.text ?: ""
            is TdApi.MessagePhoto -> content.caption?.text.orEmpty()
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

    private fun trackAndDownloadFile(file: TdApi.File?, priority: Int = 4) {
        if (file == null || file.id == 0) return
        if (file.local?.isDownloadingCompleted == true && file.local.path.isNotBlank()) {
            if (!filePathsMap.containsKey(file.id)) {
                filePathsMap[file.id] = file.local.path
                _filePaths.value = filePathsMap.toMap()
            }
        } else {
            scope.launch {
                sendSuspend(TdApi.DownloadFile(file.id, priority, 0, 0, false))
            }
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
        val isChannel = type is TdApi.ChatTypeSupergroup && type.isChannel
        val isGroup = type is TdApi.ChatTypeBasicGroup || (type is TdApi.ChatTypeSupergroup && !type.isChannel)
        val avatarId = chat.photo?.small?.id ?: 0
        val avatarPath = filePathsMap[avatarId] ?: chat.photo?.small?.local?.path?.ifBlank { null }
        val username = user?.usernames?.activeUsernames?.firstOrNull()
        return TdChatSummary(
            id = chat.id,
            title = chat.title.ifBlank { "Без названия" },
            lastMessageText = extractMessageText(chat.lastMessage?.content).ifBlank { "📷 Фотография" },
            lastMessageTimestamp = chat.lastMessage?.date ?: 0,
            unreadCount = chat.unreadCount,
            avatarPath = avatarPath,
            isBot = isBot,
            isPrivate = type is TdApi.ChatTypePrivate,
            isChannel = isChannel,
            isGroup = isGroup,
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
