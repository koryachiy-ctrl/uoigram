package com.uoigram.app.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "Быстрый вход",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )

                Spacer(modifier = Modifier.height(28.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.Top
                ) {
                    // Кружок 1: Боты
                    QuickCircleItem(
                        label = "Боты",
                        sublabel = if (enabledBots.isNotEmpty()) "${enabledBots.size}" else null,
                        icon = Icons.Rounded.SmartToy,
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        onClick = {
                            if (enabledBots.size == 1) {
                                val b = enabledBots.first()
                                onOpenBotChat(b.accountId, b.chatId)
                            } else {
                                showBotsSheet = true
                            }
                        }
                    )

                    // Кружок 2: Обычные чаты (иконка человека)
                    QuickCircleItem(
                        label = "Чаты",
                        sublabel = null,
                        icon = Icons.Rounded.Person,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        onClick = onOpenAllChats
                    )

                    // Кружок 3: Особенный чат (иконка звезды)
                    QuickCircleItem(
                        label = specialChat?.title ?: "Особенный",
                        sublabel = null,
                        icon = Icons.Rounded.Star,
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
                }
            }

            Text(
                text = "uoigram 1.0.0 beta",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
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
private fun QuickCircleItem(
    label: String,
    sublabel: String?,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.90f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "circleScale"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .scale(scale)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 6.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = containerColor,
            tonalElevation = 4.dp,
            shadowElevation = 4.dp,
            modifier = Modifier.size(86.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = contentColor,
                    modifier = Modifier.size(36.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )

        if (sublabel != null) {
            Text(
                text = sublabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}
