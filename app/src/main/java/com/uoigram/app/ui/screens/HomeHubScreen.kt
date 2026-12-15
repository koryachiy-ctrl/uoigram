package com.uoigram.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForwardIos
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.uoigram.app.data.AccountMeta
import com.uoigram.app.data.BotBinding
import com.uoigram.app.data.SpecialChatConfig
import com.uoigram.app.tdlib.TelegramManager
import com.uoigram.app.ui.components.AvatarView
import com.uoigram.app.ui.components.BotWithAccountAvatar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeHubScreen(
    activeAccount: AccountMeta?,
    accountMetas: Map<String, AccountMeta>,
    botBindings: List<BotBinding>,
    specialChat: SpecialChatConfig?,
    onOpenBotChat: (accountId: String, chatId: Long) -> Unit,
    onOpenAllChats: () -> Unit,
    onOpenSpecialChat: (accountId: String, chatId: Long) -> Unit,
    onOpenSettings: () -> Unit
) {
    val greeting = remember { TelegramManager.getMoscowGreeting() }
    val enabledBots = remember(botBindings) { botBindings.filter { it.enabled } }
    var showBotsSheet by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            LargeTopAppBar(
                title = {
                    Column {
                        Text(
                            text = "uoigram",
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "$greeting${if (activeAccount != null) ", ${activeAccount.displayName}" else ""}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    if (activeAccount != null) {
                        AvatarView(
                            title = activeAccount.displayName,
                            avatarPath = activeAccount.avatarPath,
                            size = 36.dp,
                            modifier = Modifier
                                .padding(end = 4.dp)
                                .clickable { onOpenSettings() }
                        )
                    }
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
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Быстрый вход",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )

            // Способ 1: Боты
            QuickWayCard(
                title = "Боты",
                subtitle = when {
                    enabledBots.isEmpty() -> "Настройте ботов в настройках"
                    enabledBots.size == 1 -> "Открыть: ${enabledBots.first().botTitle}"
                    else -> "Доступно ботов: ${enabledBots.size} • открыть плашку"
                },
                icon = Icons.Rounded.SmartToy,
                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                onClick = {
                    when {
                        enabledBots.size == 1 -> {
                            val b = enabledBots.first()
                            onOpenBotChat(b.accountId, b.chatId)
                        }
                        else -> showBotsSheet = true
                    }
                }
            )

            // Способ 2: Обычные чаты
            QuickWayCard(
                title = "Обычные чаты",
                subtitle = "Все переписки, группы и каналы в 1 нажатие",
                icon = Icons.Rounded.Chat,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                onClick = onOpenAllChats
            )

            // Способ 3: Особенный чат (личный чат из настроек)
            QuickWayCard(
                title = specialChat?.title ?: "Особенный чат",
                subtitle = if (specialChat != null) {
                    "Личный быстрый чат • настроен"
                } else {
                    "Выберите личный чат в настройках"
                },
                icon = Icons.Rounded.Favorite,
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                onClick = {
                    if (specialChat != null) {
                        onOpenSpecialChat(specialChat.accountId, specialChat.chatId)
                    } else {
                        onOpenSettings()
                    }
                }
            )

            Spacer(modifier = Modifier.weight(1f))

            Text(
                text = "uoigram 1.0.0 beta",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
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
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(enabledBots, key = { it.id }) { bot ->
                            val linkedAcc = accountMetas[bot.accountId]
                            val isOtherAccount = activeAccount?.accountId != bot.accountId
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier
                                    .fillMaxWidth()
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
private fun QuickWayCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit
) {
    ElevatedCard(
        onClick = onClick,
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = containerColor,
            contentColor = contentColor
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 22.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = contentColor.copy(alpha = 0.12f),
                modifier = Modifier.size(52.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.padding(13.dp)
                )
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = contentColor.copy(alpha = 0.8f)
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForwardIos,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = contentColor.copy(alpha = 0.7f)
            )
        }
    }
}
