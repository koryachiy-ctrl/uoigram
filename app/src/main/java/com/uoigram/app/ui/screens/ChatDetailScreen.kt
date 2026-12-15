package com.uoigram.app.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.layout.ContentScale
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
    val scope = rememberCoroutineScope()
    val messages = remember { mutableStateListOf<TdMessageItem>() }
    val filePaths by client.filePaths.collectAsState()
    val chatSummary = remember(chatId) { client.getChatSummary(chatId) }
    val chatTitle = chatSummary?.title ?: client.getChatTitle(chatId)

    var inputText by remember { mutableStateOf("") }
    var replyTo by remember { mutableStateOf<TdMessageItem?>(null) }
    var pinnedMessage by remember { mutableStateOf<TdMessageItem?>(null) }
    var fullscreenPhotoPath by remember { mutableStateOf<String?>(null) }
    var showStickerPicker by remember { mutableStateOf(false) }
    var stickerSets by remember { mutableStateOf<List<TdStickerSetSummary>>(emptyList()) }
    var loadingStickers by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()

    LaunchedEffect(client.accountId, chatId) {
        messages.clear()
        pinnedMessage = client.getPinnedMessage(chatId)
        val history = client.getChatHistory(chatId, limit = 50)
        messages.addAll(history)
        if (messages.isNotEmpty()) {
            listState.scrollToItem(messages.lastIndex)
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
                is TdApi.UpdateChatPinnedMessage -> {
                    if (update.chatId == chatId) {
                        pinnedMessage = if (update.pinnedMessageId != 0L) {
                            client.getPinnedMessage(chatId)
                        } else null
                    }
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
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
            // Закреплённое сообщение (ТГК, группы, личные чаты)
            pinnedMessage?.let { pinned ->
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                    modifier = Modifier
                        .fillMaxWidth()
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
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PushPin,
                            contentDescription = "Закреплено",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Закреплённое сообщение",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = pinned.text.ifBlank { "📷 Изображение" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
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
                    items(messages, key = { it.id }) { msg ->
                        val photoPath = msg.photoFileId?.let { filePaths[it] }
                        val stickerPath = msg.stickerFileId?.let { filePaths[it] }
                        MessageBubble(
                            message = msg,
                            photoPath = photoPath,
                            stickerPath = stickerPath,
                            onPhotoClick = { path -> fullscreenPhotoPath = path },
                            onReply = { replyTo = msg }
                        )
                    }
                }
            }

            if (replyTo != null) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.Reply,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Ответ для ${replyTo!!.senderName.ifBlank { "сообщения" }}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = replyTo!!.text.ifBlank { "Медиа" },
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = { replyTo = null }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Отмена")
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 10.dp),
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

                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = { Text("Сообщение") },
                    shape = RoundedCornerShape(24.dp),
                    maxLines = 4,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                FilledIconButton(
                    onClick = {
                        val textToSend = inputText
                        val replyId = replyTo?.id
                        inputText = ""
                        replyTo = null
                        scope.launch {
                            client.sendTextMessage(chatId, textToSend, replyId)
                        }
                    },
                    enabled = inputText.isNotBlank()
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Отправить")
                }
            }
        }
    }

    // Полноэкранный просмотр картинок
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

    // Бесконечная панель стикеров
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
                                        val f = File(thumbPath)
                                        if (f.exists()) BitmapFactory.decodeFile(f.absolutePath)?.asImageBitmap() else null
                                    }
                                } else null
                            }
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier
                                    .size(76.dp)
                                    .clickable {
                                        showStickerPicker = false
                                        scope.launch {
                                            client.sendSticker(chatId, st.fileId, st.width, st.height)
                                        }
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    if (bmp != null) {
                                        Image(
                                            bitmap = bmp!!,
                                            contentDescription = st.emoji,
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(6.dp)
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
}

@Composable
private fun MessageBubble(
    message: TdMessageItem,
    photoPath: String?,
    stickerPath: String?,
    onPhotoClick: (String) -> Unit,
    onReply: () -> Unit
) {
    val alignment = if (message.isOutgoing) Alignment.End else Alignment.Start
    val bubbleColor = if (message.isOutgoing) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerHighest
    }
    val textColor = if (message.isOutgoing) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    val photoBmp by produceState<ImageBitmap?>(initialValue = null, key1 = photoPath) {
        value = if (!photoPath.isNullOrBlank()) {
            withContext(Dispatchers.IO) {
                val f = File(photoPath)
                if (f.exists()) BitmapFactory.decodeFile(f.absolutePath)?.asImageBitmap() else null
            }
        } else null
    }

    val stickerBmp by produceState<ImageBitmap?>(initialValue = null, key1 = stickerPath) {
        value = if (!stickerPath.isNullOrBlank()) {
            withContext(Dispatchers.IO) {
                val f = File(stickerPath)
                if (f.exists()) BitmapFactory.decodeFile(f.absolutePath)?.asImageBitmap() else null
            }
        } else null
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = alignment
    ) {
        if (message.stickerFileId != null || message.stickerEmoji != null) {
            Column(
                horizontalAlignment = alignment,
                modifier = Modifier.clickable { onReply() }
            ) {
                if (stickerBmp != null) {
                    Image(
                        bitmap = stickerBmp!!,
                        contentDescription = message.stickerEmoji ?: "Стикер",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(140.dp)
                    )
                } else {
                    Text(
                        text = message.stickerEmoji ?: "✨",
                        style = MaterialTheme.typography.displayLarge
                    )
                }
                Text(
                    text = formatMsgTime(message.timestamp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            return
        }

        Surface(
            onClick = onReply,
            shape = RoundedCornerShape(
                topStart = 20.dp,
                topEnd = 20.dp,
                bottomStart = if (message.isOutgoing) 20.dp else 6.dp,
                bottomEnd = if (message.isOutgoing) 6.dp else 20.dp
            ),
            color = bubbleColor,
            modifier = Modifier.widthIn(max = 310.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                if (!message.isOutgoing && message.senderName.isNotBlank()) {
                    Text(
                        text = message.senderName,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                }

                if (message.photoFileId != null) {
                    if (photoBmp != null && photoPath != null) {
                        Image(
                            bitmap = photoBmp!!,
                            contentDescription = "Изображение",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 140.dp, max = 260.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onPhotoClick(photoPath) }
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(150.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(textColor.copy(alpha = 0.08f)),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.dp)
                        }
                    }
                    if (message.text.isNotBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                }

                if (message.text.isNotBlank()) {
                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.bodyLarge,
                        color = textColor
                    )
                }

                Text(
                    text = formatMsgTime(message.timestamp),
                    style = MaterialTheme.typography.labelSmall,
                    color = textColor.copy(alpha = 0.65f),
                    modifier = Modifier.align(Alignment.End)
                )
            }
        }
    }
}

private fun formatMsgTime(unixSeconds: Int): String {
    if (unixSeconds <= 0) return ""
    val sdf = SimpleDateFormat("HH:mm", Locale.getDefault())
    return sdf.format(Date(unixSeconds.toLong() * 1000L))
}
