package com.uoigram.app.ui.screens

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.uoigram.app.tdlib.TdAccountClient
import com.uoigram.app.tdlib.TdMessageItem
import com.uoigram.app.tdlib.TdStickerSetSummary
import com.uoigram.app.ui.components.AvatarView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.drinkless.tdlib.TdApi
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatDetailScreen(
    client: TdAccountClient,
    chatId: Long,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val messages = remember { mutableStateListOf<TdMessageItem>() }
    val filePaths by client.filePaths.collectAsState()
    val readOutboxMap by client.readOutboxMap.collectAsState()
    val lastReadOutboxId = readOutboxMap[chatId] ?: 0L

    val chatSummary = remember(chatId) { client.getChatSummary(chatId) }
    val chatTitle = chatSummary?.title ?: client.getChatTitle(chatId)

    var inputText by remember { mutableStateOf("") }
    var replyTo by remember { mutableStateOf<TdMessageItem?>(null) }
    var editingMessage by remember { mutableStateOf<TdMessageItem?>(null) }
    var actionTargetMessage by remember { mutableStateOf<TdMessageItem?>(null) }
    var deleteConfirmMessage by remember { mutableStateOf<TdMessageItem?>(null) }

    var pinnedMessage by remember { mutableStateOf<TdMessageItem?>(null) }
    var fullscreenPhotoPath by remember { mutableStateOf<String?>(null) }
    var showStickerPicker by remember { mutableStateOf(false) }
    var stickerSets by remember { mutableStateOf<List<TdStickerSetSummary>>(emptyList()) }
    var loadingStickers by remember { mutableStateOf(false) }
    var isPhotoAttachMode by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val path = copyUriToCache(context, uri)
                if (path != null) {
                    client.sendDocumentFile(chatId, path)
                }
            }
        }
    }

    val galleryPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val path = copyUriToCache(context, uri)
                if (path != null) {
                    client.sendPhotoFile(chatId, path)
                }
            }
        }
    }

    LaunchedEffect(client.accountId, chatId) {
        messages.clear()
        val localHistory = client.getChatHistory(chatId, limit = 30, onlyLocal = true)
        if (localHistory.isNotEmpty()) {
            messages.addAll(localHistory)
            listState.scrollToItem(messages.lastIndex)
        }
        launch {
            pinnedMessage = client.getPinnedMessage(chatId)
        }
        launch {
            val remoteHistory = client.getChatHistory(chatId, limit = 50, onlyLocal = false)
            if (remoteHistory.isNotEmpty()) {
                messages.clear()
                messages.addAll(remoteHistory)
                listState.scrollToItem(messages.lastIndex)
            }
        }
        client.updates.collect { update ->
            when (update) {
                is TdApi.UpdateNewMessage -> {
                    if (update.message.chatId == chatId) {
                        val item = client.toMessageItem(update.message)
                        if (messages.none { it.id == item.id }) {
                            messages.add(item)
                            listState.animateScrollToItem(messages.lastIndex)
                        }
                    }
                }
                is TdApi.UpdateMessageContent -> {
                    if (update.chatId == chatId) {
                        val idx = messages.indexOfFirst { it.id == update.messageId }
                        if (idx >= 0) {
                            val updatedText = client.extractContentText(update.newContent)
                            messages[idx] = messages[idx].copy(text = updatedText)
                        }
                    }
                }
                is TdApi.UpdateDeleteMessages -> {
                    if (update.chatId == chatId && update.isPermanent) {
                        val toRemove = update.messageIds.toSet()
                        messages.removeAll { it.id in toRemove }
                    }
                }
                is TdApi.UpdateMessageIsPinned -> {
                    if (update.chatId == chatId) {
                        pinnedMessage = client.getPinnedMessage(chatId)
                    }
                }
            }
        }
    }

    val messageLookup = remember(messages.size, messages.lastOrNull()?.id) {
        messages.associateBy { it.id }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent
                ),
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AvatarView(
                            title = chatTitle,
                            avatarPath = chatSummary?.avatarPath,
                            size = 38.dp,
                            isBot = chatSummary?.isBot == true
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = chatTitle,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (chatSummary?.isBot == true) {
                                Text(
                                    text = "бот",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Назад")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
        ) {
            // Прозрачная таблетка закреплённого сообщения без серых полос/рамок
            pinnedMessage?.let { pinned ->
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.28f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(50))
                        .clickable {
                            val idx = messages.indexOfFirst { it.id == pinned.id }
                            if (idx >= 0) {
                                scope.launch { listState.animateScrollToItem(idx) }
                            }
                        }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PushPin,
                            contentDescription = "Закреплено",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = pinned.text.ifBlank { "📷 Изображение" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (messages.isEmpty()) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Сообщений пока нет",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (chatSummary?.isBot == true) {
                        FilledTonalButton(
                            onClick = {
                                scope.launch { client.sendTextMessage(chatId, "/start") }
                            },
                            modifier = Modifier.padding(top = 12.dp)
                        ) {
                            Text("Запустить бота (/start)")
                        }
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(
                        items = messages,
                        key = { it.id },
                        contentType = { if (it.stickerFileId != null) "sticker" else if (it.photoFileId != null) "photo" else "text" }
                    ) { msg ->
                        val photoPath = msg.photoFileId?.let { filePaths[it] }
                        val stickerPath = msg.stickerFileId?.let { filePaths[it] }
                        val replyTarget = msg.replyToMessageId?.let { messageLookup[it] }
                        val isRead = msg.isOutgoing && lastReadOutboxId >= msg.id && msg.id != 0L
                        MessageBubble(
                            message = msg,
                            replyTarget = replyTarget,
                            isRead = isRead,
                            photoPath = photoPath,
                            stickerPath = stickerPath,
                            onPhotoClick = { path -> fullscreenPhotoPath = path },
                            onClick = { replyTo = msg; editingMessage = null },
                            onLongClick = { actionTargetMessage = msg }
                        )
                    }
                }
            }

            // Баннер ответа или редактирования (прозрачная таблетка без рамок)
            if (replyTo != null || editingMessage != null) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (editingMessage != null) Icons.Rounded.Edit else Icons.AutoMirrored.Rounded.Reply,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (editingMessage != null) {
                                    "Редактирование сообщения"
                                } else {
                                    "Ответ для ${replyTo!!.senderName.ifBlank { "сообщения" }}"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = (editingMessage?.text ?: replyTo?.text).orEmpty().ifBlank { "📷 Фото" },
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = {
                            replyTo = null
                            if (editingMessage != null) {
                                editingMessage = null
                                inputText = ""
                            }
                        }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Отмена")
                        }
                    }
                }
            }

            // Прозрачная нижняя панель ввода в форме таблетки без серых полос
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.24f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            showStickerPicker = true
                            if (stickerSets.isEmpty() && !loadingStickers) {
                                loadingStickers = true
                                scope.launch {
                                    stickerSets = client.loadStickerSets()
                                    loadingStickers = false
                                }
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EmojiEmotions,
                            contentDescription = "Стикеры",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }

                    // Скрепка (1× = проводник, 2× = заменяет кнопку на Фото для галереи)
                    Surface(
                        shape = CircleShape,
                        color = if (isPhotoAttachMode) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                        else Color.Transparent,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .pointerInput(isPhotoAttachMode) {
                                detectTapGestures(
                                    onTap = {
                                        if (isPhotoAttachMode) {
                                            galleryPickerLauncher.launch("image/*")
                                        } else {
                                            filePickerLauncher.launch(arrayOf("*/*"))
                                        }
                                    },
                                    onDoubleTap = {
                                        isPhotoAttachMode = !isPhotoAttachMode
                                    }
                                )
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isPhotoAttachMode) Icons.Rounded.Image else Icons.Rounded.AttachFile,
                                contentDescription = if (isPhotoAttachMode) "Галерея" else "Файл",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        placeholder = { Text("Сообщение") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent,
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent
                        ),
                        maxLines = 4,
                        modifier = Modifier.weight(1f)
                    )

                    FilledIconButton(
                        onClick = {
                            val textToSend = inputText
                            val editTarget = editingMessage
                            val replyId = replyTo?.id
                            inputText = ""
                            editingMessage = null
                            replyTo = null
                            scope.launch {
                                if (editTarget != null) {
                                    client.editTextMessage(chatId, editTarget.id, textToSend)
                                } else {
                                    client.sendTextMessage(chatId, textToSend, replyId)
                                }
                            }
                        },
                        enabled = inputText.isNotBlank()
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Отправить")
                    }
                }
            }
        }
    }

    // Меню действий с сообщением по долгому нажатию (ответить, изменить, скопировать, закрепить, удалить)
    actionTargetMessage?.let { target ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { actionTargetMessage = null },
            sheetState = sheetState,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ListItem(
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    leadingContent = { Icon(Icons.AutoMirrored.Rounded.Reply, contentDescription = null) },
                    headlineContent = { Text("Ответить") },
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .clickable {
                            replyTo = target
                            editingMessage = null
                            actionTargetMessage = null
                        }
                )
                if (target.text.isNotBlank()) {
                    ListItem(
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        leadingContent = { Icon(Icons.Rounded.ContentCopy, contentDescription = null) },
                        headlineContent = { Text("Скопировать текст") },
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                clipboard.setText(AnnotatedString(target.text))
                                actionTargetMessage = null
                            }
                    )
                }
                if (target.isOutgoing && target.text.isNotBlank() && target.photoFileId == null && target.stickerFileId == null) {
                    ListItem(
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        leadingContent = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                        headlineContent = { Text("Изменить сообщение") },
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                editingMessage = target
                                replyTo = null
                                inputText = target.text
                                actionTargetMessage = null
                            }
                    )
                }
                ListItem(
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    leadingContent = { Icon(Icons.Rounded.PushPin, contentDescription = null) },
                    headlineContent = { Text("Закрепить сообщение") },
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .clickable {
                            actionTargetMessage = null
                            scope.launch { client.pinMessage(chatId, target.id) }
                        }
                )
                ListItem(
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    leadingContent = {
                        Icon(Icons.Rounded.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    },
                    headlineContent = {
                        Text("Удалить", color = MaterialTheme.colorScheme.error)
                    },
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .clickable {
                            deleteConfirmMessage = target
                            actionTargetMessage = null
                        }
                )
            }
        }
    }

    // Выбор удаления: для себя или для всех
    deleteConfirmMessage?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteConfirmMessage = null },
            title = { Text("Удалить сообщение?") },
            text = { Text("Выберите, как удалить это сообщение:") },
            confirmButton = {
                TextButton(
                    onClick = {
                        deleteConfirmMessage = null
                        messages.removeAll { it.id == target.id }
                        scope.launch { client.deleteMessages(chatId, longArrayOf(target.id), revokeForAll = true) }
                    }
                ) {
                    Text("Удалить для всех", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { deleteConfirmMessage = null }) {
                        Text("Отмена")
                    }
                    TextButton(
                        onClick = {
                            deleteConfirmMessage = null
                            messages.removeAll { it.id == target.id }
                            scope.launch { client.deleteMessages(chatId, longArrayOf(target.id), revokeForAll = false) }
                        }
                    ) {
                        Text("Для себя")
                    }
                }
            }
        )
    }

    // Полноэкранный просмотр картинок (полное качество)
    fullscreenPhotoPath?.let { path ->
        val bmp by produceState<ImageBitmap?>(initialValue = null, key1 = path) {
            value = withContext(Dispatchers.IO) {
                val f = File(path)
                if (f.exists()) BitmapFactory.decodeFile(f.absolutePath)?.asImageBitmap() else null
            }
        }
        Dialog(
            onDismissRequest = { fullscreenPhotoPath = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.94f))
                    .clickable { fullscreenPhotoPath = null },
                contentAlignment = Alignment.Center
            ) {
                if (bmp != null) {
                    Image(
                        bitmap = bmp!!,
                        contentDescription = "Фото",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp)
                    )
                } else {
                    CircularProgressIndicator(color = Color.White)
                }
                IconButton(
                    onClick = { fullscreenPhotoPath = null },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(16.dp)
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Закрыть", tint = Color.White)
                }
            }
        }
    }

    // Бесконечная панель стикеров БЕЗ фона
    if (showStickerPicker) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var selectedSetIndex by remember { mutableIntStateOf(0) }

        ModalBottomSheet(
            onDismissRequest = { showStickerPicker = false },
            sheetState = sheetState,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(420.dp)
                    .padding(horizontal = 16.dp)
            ) {
                Text(
                    text = "Стикеры",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.padding(bottom = 10.dp)
                )

                if (loadingStickers) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                } else if (stickerSets.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "Добавьте наборы стикеров в Telegram, и они появятся здесь",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    val safeIndex = selectedSetIndex.coerceIn(0, stickerSets.lastIndex)
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(bottom = 10.dp)
                    ) {
                        items(stickerSets.size) { idx ->
                            val set = stickerSets[idx]
                            FilterChip(
                                selected = safeIndex == idx,
                                onClick = { selectedSetIndex = idx },
                                label = {
                                    Text(
                                        text = set.title,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            )
                        }
                    }

                    val currentStickers = stickerSets[safeIndex].stickers
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(4),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(currentStickers) { st ->
                            val thumbPath = st.thumbnailFileId?.let { filePaths[it] } ?: filePaths[st.fileId]
                            val bmp by produceState<ImageBitmap?>(initialValue = null, key1 = thumbPath) {
                                value = if (!thumbPath.isNullOrBlank()) {
                                    withContext(Dispatchers.IO) {
                                        decodeSampledBitmap(thumbPath, 2)
                                    }
                                } else null
                            }
                            Box(
                                modifier = Modifier
                                    .size(76.dp)
                                    .clickable {
                                        showStickerPicker = false
                                        scope.launch {
                                            client.sendSticker(chatId, st)
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp!!,
                                        contentDescription = st.emoji,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(4.dp)
                                    )
                                } else {
                                    Text(
                                        text = st.emoji,
                                        style = MaterialTheme.typography.headlineMedium
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageBubble(
    message: TdMessageItem,
    replyTarget: TdMessageItem?,
    isRead: Boolean,
    photoPath: String?,
    stickerPath: String?,
    onPhotoClick: (String) -> Unit,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val alignment = if (message.isOutgoing) Alignment.End else Alignment.Start
    // Прозрачные таблетки без серых полос/рамок
    val bubbleColor = if (message.isOutgoing) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.22f)
    }
    val textColor = MaterialTheme.colorScheme.onSurface

    val photoBmp by produceState<ImageBitmap?>(initialValue = null, key1 = photoPath) {
        value = if (!photoPath.isNullOrBlank()) {
            withContext(Dispatchers.IO) { decodeSampledBitmap(photoPath, 2) }
        } else null
    }

    val stickerBmp by produceState<ImageBitmap?>(initialValue = null, key1 = stickerPath) {
        value = if (!stickerPath.isNullOrBlank()) {
            withContext(Dispatchers.IO) { decodeSampledBitmap(stickerPath, 1) }
        } else null
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = alignment
    ) {
        // Стикеры без фона
        if (message.stickerFileId != null || message.stickerEmoji != null) {
            Column(
                horizontalAlignment = alignment,
                modifier = Modifier.combinedClickable(
                    onClick = onClick,
                    onLongClick = onLongClick
                )
            ) {
                if (stickerBmp != null) {
                    Image(
                        bitmap = stickerBmp!!,
                        contentDescription = message.stickerEmoji ?: "Стикер",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(144.dp)
                    )
                } else {
                    Text(
                        text = message.stickerEmoji ?: "✨",
                        style = MaterialTheme.typography.displayLarge
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = formatMsgTime(message.timestamp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (message.isOutgoing) {
                        Spacer(modifier = Modifier.width(3.dp))
                        Icon(
                            imageVector = if (isRead) Icons.Rounded.DoneAll else Icons.Rounded.Done,
                            contentDescription = if (isRead) "Прочитано" else "Отправлено",
                            tint = if (isRead) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
            return
        }

        // Фотки без рамок сверху, а текст снизу в прозрачной таблетке (не трогая сам текст)
        if (message.photoFileId != null) {
            Column(
                horizontalAlignment = alignment,
                modifier = Modifier
                    .widthIn(max = 290.dp)
                    .combinedClickable(
                        onClick = onClick,
                        onLongClick = onLongClick
                    )
            ) {
                if (photoBmp != null && photoPath != null) {
                    Image(
                        bitmap = photoBmp!!,
                        contentDescription = "Изображение",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 140.dp, max = 260.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .combinedClickable(
                                onClick = { onPhotoClick(photoPath) },
                                onLongClick = onLongClick
                            )
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp)
                            .clip(RoundedCornerShape(20.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.dp)
                    }
                }

                if (message.text.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Surface(
                        shape = RoundedCornerShape(32.dp),
                        color = bubbleColor,
                        modifier = Modifier.widthIn(min = 84.dp, max = 290.dp)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                            Text(
                                text = message.text,
                                style = MaterialTheme.typography.bodyLarge,
                                color = textColor
                            )
                            Row(
                                modifier = Modifier.align(Alignment.End),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = formatMsgTime(message.timestamp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = textColor.copy(alpha = 0.65f)
                                )
                                if (message.isOutgoing) {
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(
                                        imageVector = if (isRead) Icons.Rounded.DoneAll else Icons.Rounded.Done,
                                        contentDescription = null,
                                        tint = if (isRead) MaterialTheme.colorScheme.primary else textColor.copy(alpha = 0.6f),
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.padding(top = 2.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = formatMsgTime(message.timestamp),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (message.isOutgoing) {
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = if (isRead) Icons.Rounded.DoneAll else Icons.Rounded.Done,
                                contentDescription = null,
                                tint = if (isRead) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
            return
        }

        // Обычное текстовое сообщение: прозрачная таблетка без серых полос
        Surface(
            shape = RoundedCornerShape(32.dp),
            color = bubbleColor,
            modifier = Modifier
                .widthIn(min = 84.dp, max = 310.dp)
                .clip(RoundedCornerShape(32.dp))
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onLongClick
                )
        ) {
            Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)) {
                if (message.replyToMessageId != null && message.replyToMessageId != 0L) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)) {
                            Text(
                                text = replyTarget?.senderName?.ifBlank { "Ответ" } ?: "Ответ",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1
                            )
                            Text(
                                text = replyTarget?.text?.ifBlank { "📷 Фото" } ?: "Сообщение",
                                style = MaterialTheme.typography.bodySmall,
                                color = textColor.copy(alpha = 0.8f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                if (!message.isOutgoing && message.senderName.isNotBlank()) {
                    Text(
                        text = message.senderName,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                }

                if (message.text.isNotBlank()) {
                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.bodyLarge,
                        color = textColor
                    )
                }

                Row(
                    modifier = Modifier.align(Alignment.End),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = formatMsgTime(message.timestamp),
                        style = MaterialTheme.typography.labelSmall,
                        color = textColor.copy(alpha = 0.65f)
                    )
                    if (message.isOutgoing) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = if (isRead) Icons.Rounded.DoneAll else Icons.Rounded.Done,
                            contentDescription = if (isRead) "Прочитано" else "Отправлено",
                            tint = if (isRead) MaterialTheme.colorScheme.primary else textColor.copy(alpha = 0.6f),
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun decodeSampledBitmap(path: String, sampleSize: Int): ImageBitmap? {
    return try {
        val f = File(path)
        if (!f.exists()) return null
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
        }
        BitmapFactory.decodeFile(f.absolutePath, opts)?.asImageBitmap()
    } catch (_: Exception) {
        null
    }
}

private suspend fun copyUriToCache(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
    try {
        var fileName = "file_${System.currentTimeMillis()}"
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (nameIdx >= 0 && cursor.moveToFirst()) {
                fileName = cursor.getString(nameIdx) ?: fileName
            }
        }
        val outFile = File(context.cacheDir, fileName)
        context.contentResolver.openInputStream(uri)?.use { input ->
            outFile.outputStream().use { output ->
                input.copyTo(output)
            }
        }
        outFile.absolutePath
    } catch (_: Exception) {
        null
    }
}

private fun formatMsgTime(unixSeconds: Int): String {
    if (unixSeconds <= 0) return ""
    val sdf = SimpleDateFormat("HH:mm", Locale.getDefault())
    return sdf.format(Date(unixSeconds.toLong() * 1000L))
}
