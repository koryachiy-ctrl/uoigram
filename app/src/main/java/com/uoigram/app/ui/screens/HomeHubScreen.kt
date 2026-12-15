package com.uoigram.app.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForwardIos
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.uoigram.app.data.AccountMeta
import com.uoigram.app.data.BotBinding
import com.uoigram.app.data.SpecialChatConfig
import com.uoigram.app.tdlib.TdChatSummary
import com.uoigram.app.tdlib.TelegramManager
import com.uoigram.app.ui.components.AvatarView
import com.uoigram.app.ui.components.BotWithAccountAvatar
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.random.Random

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeHubScreen(
    activeAccount: AccountMeta?,
    accountMetas: Map<String, AccountMeta>,
    chats: List<TdChatSummary>,
    botBindings: List<BotBinding>,
    specialChat: SpecialChatConfig?,
    onOpenBotChat: (accountId: String, chatId: Long) -> Unit,
    onOpenAllChats: () -> Unit,
    onOpenSpecialChat: (accountId: String, chatId: Long) -> Unit,
    onOpenChat: (chatId: Long) -> Unit,
    onOpenSettings: () -> Unit
) {
    val greeting = remember { TelegramManager.getMoscowGreeting() }
    val enabledBots = remember(botBindings) { botBindings.filter { it.enabled } }
    var showBotsSheet by remember { mutableStateOf(false) }

    // Плавное появление текста и аватарки
    val textAlpha = remember { Animatable(0f) }
    val textScale = remember { Animatable(0.92f) }

    // Рандомные стартовые смещения для 3 кружков
    val randomStarts = remember {
        listOf(
            Pair(Random.nextInt(-320, -140).toFloat(), Random.nextInt(-180, 180).toFloat()),
            Pair(Random.nextInt(-120, 120).toFloat(), Random.nextInt(160, 340).toFloat()),
            Pair(Random.nextInt(140, 320).toFloat(), Random.nextInt(-180, 180).toFloat())
        )
    }
    val c1x = remember { Animatable(randomStarts[0].first) }
    val c1y = remember { Animatable(randomStarts[0].second) }
    val c2x = remember { Animatable(randomStarts[1].first) }
    val c2y = remember { Animatable(randomStarts[1].second) }
    val c3x = remember { Animatable(randomStarts[2].first) }
    val c3y = remember { Animatable(randomStarts[2].second) }

    LaunchedEffect(Unit) {
        launch { textAlpha.animateTo(1f, tween(600, easing = FastOutSlowInEasing)) }
        launch { textScale.animateTo(1f, spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessLow)) }
        val sp = spring<Float>(dampingRatio = 0.72f, stiffness = Spring.StiffnessLow)
        launch { c1x.animateTo(0f, sp) }
        launch { c1y.animateTo(0f, sp) }
        launch { c2x.animateTo(0f, sp) }
        launch { c2y.animateTo(0f, sp) }
        launch { c3x.animateTo(0f, sp) }
        launch { c3y.animateTo(0f, sp) }
    }

    val nowSeconds = remember(chats) { (System.currentTimeMillis() / 1000L).toInt() }
    val lastHourChats = remember(chats, nowSeconds) {
        val recent = chats.filter { it.lastMessageTimestamp > 0 && (nowSeconds - it.lastMessageTimestamp) <= 3600 }
        recent.ifEmpty { chats.take(6) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {},
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Rounded.Settings, contentDescription = "Настройки")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Большая аватарка и текст приветствия по середине
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(textAlpha.value)
                    .scale(textScale.value)
                    .padding(top = 4.dp, bottom = 22.dp)
            ) {
                AvatarView(
                    title = activeAccount?.displayName ?: "uoigram",
                    avatarPath = activeAccount?.avatarPath,
                    size = 92.dp
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = greeting,
                    style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )
                if (activeAccount != null) {
                    Text(
                        text = activeAccount.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center
                    )
                }
            }

            // 3 кружка без названий снизу: слева Боты, по центру жёлтое Избранное, справа Обычные чаты
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                QuickCircleButton(
                    icon = Icons.Rounded.SmartToy,
                    contentDescription = "Боты",
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.offset { IntOffset(c1x.value.roundToInt(), c1y.value.roundToInt()) },
                    onClick = {
                        if (enabledBots.size == 1) {
                            val b = enabledBots.first()
                            onOpenBotChat(b.accountId, b.chatId)
                        } else {
                            showBotsSheet = true
                        }
                    }
                )

                // Жёлтый кружок Избранное / Особенный чат (чуть выше остальных)
                QuickCircleButton(
                    icon = Icons.Rounded.Star,
                    contentDescription = "Избранное",
                    containerColor = Color(0xFFFFD54F),
                    contentColor = Color(0xFF3E2723),
                    modifier = Modifier
                        .offset { IntOffset(c2x.value.roundToInt(), c2y.value.roundToInt()) }
                        .offset(y = (-14).dp),
                    onClick = {
                        if (specialChat != null) {
                            onOpenSpecialChat(specialChat.accountId, specialChat.chatId)
                        } else {
                            onOpenSettings()
                        }
                    }
                )

                QuickCircleButton(
                    icon = Icons.Rounded.Person,
                    contentDescription = "Обычные чаты",
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.offset { IntOffset(c3x.value.roundToInt(), c3y.value.roundToInt()) },
                    onClick = onOpenAllChats
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Большая плашка: кто писал за последний час (ТГК / Группа / Личный чат + жёлтая подсветка избранного)
            ElevatedCard(
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(bottom = 16.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                ) {
                    Text(
                        text = "Писали за последний час",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    if (lastHourChats.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Пока нет новых сообщений",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(lastHourChats, key = { it.id }) { chat ->
                                val isFavorite = specialChat?.chatId == chat.id
                                val chatTypeLabel = when {
                                    chat.isChannel -> "ТГК"
                                    chat.isGroup -> "Группа"
                                    chat.isBot -> "Бот"
                                    else -> "Личный чат"
                                }
                                Surface(
                                    shape = RoundedCornerShape(22.dp),
                                    color = if (isFavorite) {
                                        Color(0xFFFFD54F).copy(alpha = 0.28f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f)
                                    },
                                    border = if (isFavorite) {
                                        BorderStroke(1.5.dp, Color(0xFFFBC02D))
                                    } else null,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(22.dp))
                                        .clickable { onOpenChat(chat.id) }
                                ) {
                                    ListItem(
                                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                        leadingContent = {
                                            AvatarView(
                                                title = chat.title,
                                                avatarPath = chat.avatarPath,
                                                size = 44.dp,
                                                isBot = chat.isBot
                                            )
                                        },
                                        headlineContent = {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = chat.title,
                                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                                Surface(
                                                    shape = RoundedCornerShape(50),
                                                    color = if (isFavorite) Color(0xFFFFD54F)
                                                    else MaterialTheme.colorScheme.secondaryContainer
                                                ) {
                                                    Text(
                                                        text = chatTypeLabel,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = if (isFavorite) Color(0xFF3E2723)
                                                        else MaterialTheme.colorScheme.onSecondaryContainer,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        },
                                        supportingContent = {
                                            Text(
                                                text = chat.lastMessageText,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        trailingContent = {
                                            if (chat.lastMessageTimestamp > 0) {
                                                Text(
                                                    text = formatTimeShort(chat.lastMessageTimestamp),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showBotsSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showBotsSheet = false },
            sheetState = sheetState,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Боты",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    TextButton(onClick = {
                        showBotsSheet = false
                        onOpenSettings()
                    }) {
                        Text("Настроить")
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                if (enabledBots.isEmpty()) {
                    Text(
                        text = "Пока нет выбранных ботов. Добавьте их в настройках, чтобы открывать в 1 касание.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 16.dp)
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.heightIn(max = 360.dp)
                    ) {
                        items(enabledBots, key = { it.id }) { bot ->
                            val linkedAcc = accountMetas[bot.accountId]
                            val isOtherAccount = activeAccount?.accountId != bot.accountId
                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(22.dp))
                                    .clickable {
                                        showBotsSheet = false
                                        onOpenBotChat(bot.accountId, bot.chatId)
                                    }
                            ) {
                                ListItem(
                                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                    leadingContent = {
                                        BotWithAccountAvatar(
                                            botTitle = bot.botTitle,
                                            botAvatarPath = bot.botAvatarPath,
                                            accountTitle = linkedAcc?.displayName ?: bot.accountId,
                                            accountAvatarPath = linkedAcc?.avatarPath
                                        )
                                    },
                                    headlineContent = {
                                        Text(
                                            text = bot.botTitle,
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                                        )
                                    },
                                    supportingContent = {
                                        val accLabel = linkedAcc?.displayName ?: bot.accountId
                                        val tag = if (isOtherAccount) "Аккаунт: $accLabel" else "Текущий аккаунт ($accLabel)"
                                        Text(
                                            text = if (bot.username.isNotBlank()) "@${bot.username} • $tag" else tag,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    },
                                    trailingContent = {
                                        Icon(
                                            Icons.AutoMirrored.Rounded.ArrowForwardIos,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickCircleButton(
    icon: ImageVector,
    contentDescription: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.88f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "circleScale"
    )

    Surface(
        shape = CircleShape,
        color = containerColor,
        tonalElevation = 6.dp,
        shadowElevation = 6.dp,
        modifier = modifier
            .size(82.dp)
            .scale(scale)
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = contentColor,
                modifier = Modifier.size(34.dp)
            )
        }
    }
}

private fun formatTimeShort(unixSeconds: Int): String {
    val sdf = SimpleDateFormat("HH:mm", Locale.getDefault())
    return sdf.format(Date(unixSeconds.toLong() * 1000L))
}
