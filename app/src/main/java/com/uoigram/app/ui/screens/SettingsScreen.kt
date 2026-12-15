package com.uoigram.app.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.uoigram.app.data.AccountMeta
import com.uoigram.app.data.BotBinding
import com.uoigram.app.data.SpecialChatConfig
import com.uoigram.app.data.ThemeMode
import com.uoigram.app.tdlib.TdChatSummary
import com.uoigram.app.ui.components.AvatarView
import com.uoigram.app.ui.components.BotWithAccountAvatar
import kotlinx.coroutines.launch
import java.util.UUID

private val ACCENT_PRESETS = listOf(
    0xFF6750A4L,
    0xFF1E88E5L,
    0xFF00897BL,
    0xFF43A047L,
    0xFFF9A825L,
    0xFFE53935L,
    0xFFD81B60L
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    activeAccountId: String,
    accountIds: List<String>,
    accountMetas: Map<String, AccountMeta>,
    chats: List<TdChatSummary>,
    botBindings: List<BotBinding>,
    specialChat: SpecialChatConfig?,
    themeMode: ThemeMode,
    dynamicColor: Boolean,
    accentColor: Long,
    onBack: () -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
    onAccentColorChange: (Long) -> Unit,
    onSwitchAccount: (String) -> Unit,
    onAddAccount: () -> Unit,
    onEditApi: () -> Unit,
    onAddBotBinding: (BotBinding) -> Unit,
    onToggleBotBinding: (String, Boolean) -> Unit,
    onRemoveBotBinding: (String) -> Unit,
    onSearchPublicBot: suspend (accountId: String, username: String) -> TdChatSummary?,
    onSetSpecialChat: (SpecialChatConfig?) -> Unit
) {
    val scope = rememberCoroutineScope()
    var showAddBotDialog by remember { mutableStateOf(false) }
    var showPickSpecialChatDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Настройки", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Назад")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Тема оформления и выбор цвета
            item {
                ElevatedCard(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.elevatedCardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Тема оформления",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                ThemeMode.SYSTEM to "Системная",
                                ThemeMode.LIGHT to "Светлая",
                                ThemeMode.DARK to "Тёмная"
                            ).forEach { (mode, label) ->
                                FilterChip(
                                    selected = themeMode == mode,
                                    onClick = { onThemeModeChange(mode) },
                                    label = { Text(label) }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Цвет акцента",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(ACCENT_PRESETS) { colorHex ->
                                val selected = accentColor == colorHex
                                Surface(
                                    shape = CircleShape,
                                    color = Color(colorHex),
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .then(
                                            if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                            else Modifier
                                        )
                                        .clickable { onAccentColorChange(colorHex) }
                                ) {
                                    if (selected) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                Icons.Rounded.Check,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Material You (обои системы)",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Switch(
                                checked = dynamicColor,
                                onCheckedChange = { enabled ->
                                    if (enabled) onAccentColorChange(0L)
                                    onDynamicColorChange(enabled)
                                }
                            )
                        }
                    }
                }
            }

            // 2. Боты для быстрого входа
            item {
                ElevatedCard(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.elevatedCardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Боты (быстрый вход)",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            FilledTonalButton(onClick = { showAddBotDialog = true }) {
                                Icon(Icons.Rounded.Add, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Добавить")
                            }
                        }

                        if (botBindings.isEmpty()) {
                            Text(
                                text = "Выберите ботов из чатов или добавьте по @username. Можно привязать ботов с разных аккаунтов.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 8.dp)
                            )
                        } else {
                            Spacer(modifier = Modifier.height(8.dp))
                            botBindings.forEach { bot ->
                                val accMeta = accountMetas[bot.accountId]
                                ListItem(
                                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                    leadingContent = {
                                        BotWithAccountAvatar(
                                            botTitle = bot.botTitle,
                                            botAvatarPath = bot.botAvatarPath,
                                            accountTitle = accMeta?.displayName ?: bot.accountId,
                                            accountAvatarPath = accMeta?.avatarPath,
                                            size = 44.dp
                                        )
                                    },
                                    headlineContent = { Text(bot.botTitle, fontWeight = FontWeight.Medium) },
                                    supportingContent = {
                                        Text("Аккаунт: ${accMeta?.displayName ?: bot.accountId}")
                                    },
                                    trailingContent = {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Switch(
                                                checked = bot.enabled,
                                                onCheckedChange = { onToggleBotBinding(bot.id, it) }
                                            )
                                            IconButton(onClick = { onRemoveBotBinding(bot.id) }) {
                                                Icon(Icons.Rounded.Delete, contentDescription = "Удалить")
                                            }
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // 3. Особенный чат
            item {
                ElevatedCard(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.elevatedCardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text(
                            text = "Особенный чат (личный)",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = specialChat?.title ?: "Не выбран",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(onClick = { showPickSpecialChatDialog = true }) {
                                Icon(Icons.Rounded.Favorite, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Выбрать чат")
                            }
                            if (specialChat != null) {
                                TextButton(onClick = { onSetSpecialChat(null) }) {
                                    Text("Сбросить")
                                }
                            }
                        }
                    }
                }
            }

            // 4. Аккаунты (скруглённые плашки) и зашифрованный API
            item {
                ElevatedCard(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.elevatedCardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Аккаунты",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            FilledTonalButton(onClick = onAddAccount) {
                                Icon(Icons.Rounded.PersonAdd, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Добавить")
                            }
                        }

                        accountIds.forEach { accId ->
                            val meta = accountMetas[accId]
                            val isCurrent = accId == activeAccountId
                            Surface(
                                shape = RoundedCornerShape(24.dp),
                                color = if (isCurrent) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceContainerHighest,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(24.dp))
                                    .clickable { onSwitchAccount(accId) }
                            ) {
                                ListItem(
                                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                    leadingContent = {
                                        AvatarView(
                                            title = meta?.displayName ?: accId,
                                            avatarPath = meta?.avatarPath,
                                            size = 42.dp
                                        )
                                    },
                                    headlineContent = {
                                        Text(
                                            text = meta?.displayName ?: "Аккаунт $accId",
                                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium
                                        )
                                    },
                                    supportingContent = {
                                        Text(if (isCurrent) "Активный" else "Нажмите для переключения")
                                    },
                                    trailingContent = {
                                        if (isCurrent) {
                                            Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                )
                            }
                        }

                        TextButton(onClick = onEditApi) {
                            Icon(Icons.Rounded.Key, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Изменить API (защищено AES-256)")
                        }
                    }
                }
            }

            // 5. О приложении
            item {
                ElevatedCard(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.elevatedCardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 24.dp)
                ) {
                    ListItem(
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        leadingContent = {
                            Icon(Icons.Rounded.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        },
                        headlineContent = {
                            Text("uoigram • версия 1.0.0 beta", fontWeight = FontWeight.Bold)
                        },
                        supportingContent = {
                            Text("Авторы: @pidar_sik × GEMINI")
                        }
                    )
                }
            }
        }
    }

    if (showAddBotDialog) {
        var usernameInput by remember { mutableStateOf("") }
        var selectedAccountId by remember { mutableStateOf(activeAccountId) }
        var searchError by remember { mutableStateOf<String?>(null) }
        val botChats = remember(chats) { chats.filter { it.isBot } }

        AlertDialog(
            onDismissRequest = { showAddBotDialog = false },
            title = { Text("Добавить бота") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (accountIds.size > 1) {
                        Text("Привязать к аккаунту:", style = MaterialTheme.typography.labelMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            accountIds.forEach { accId ->
                                val label = accountMetas[accId]?.displayName ?: accId
                                FilledTonalButton(
                                    onClick = { selectedAccountId = accId }
                                ) {
                                    Text(if (selectedAccountId == accId) "✓ $label" else label)
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = usernameInput,
                        onValueChange = {
                            usernameInput = it
                            searchError = null
                        },
                        label = { Text("@username бота") },
                        placeholder = { Text("@BotFather") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (searchError != null) {
                        Text(searchError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }

                    if (botChats.isNotEmpty()) {
                        Text("Или выберите из ваших чатов:", style = MaterialTheme.typography.labelMedium)
                        LazyColumn(modifier = Modifier.height(180.dp)) {
                            items(botChats, key = { it.id }) { chat ->
                                ListItem(
                                    modifier = Modifier.clickable {
                                        onAddBotBinding(
                                            BotBinding(
                                                id = UUID.randomUUID().toString(),
                                                chatId = chat.id,
                                                username = chat.username.orEmpty(),
                                                botTitle = chat.title,
                                                accountId = activeAccountId,
                                                botAvatarPath = chat.avatarPath,
                                                enabled = true
                                            )
                                        )
                                        showAddBotDialog = false
                                    },
                                    leadingContent = {
                                        AvatarView(chat.title, chat.avatarPath, size = 36.dp, isBot = true)
                                    },
                                    headlineContent = { Text(chat.title) }
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        scope.launch {
                            val found = onSearchPublicBot(selectedAccountId, usernameInput)
                            if (found != null) {
                                onAddBotBinding(
                                    BotBinding(
                                        id = UUID.randomUUID().toString(),
                                        chatId = found.id,
                                        username = found.username ?: usernameInput.trim().removePrefix("@"),
                                        botTitle = found.title,
                                        accountId = selectedAccountId,
                                        botAvatarPath = found.avatarPath,
                                        enabled = true
                                    )
                                )
                                showAddBotDialog = false
                            } else {
                                searchError = "Бот не найден"
                            }
                        }
                    },
                    enabled = usernameInput.isNotBlank()
                ) {
                    Text("Найти и добавить")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddBotDialog = false }) {
                    Text("Отмена")
                }
            }
        )
    }

    if (showPickSpecialChatDialog) {
        val personalChats = remember(chats) { chats.filter { it.isPrivate && !it.isBot }.ifEmpty { chats } }
        AlertDialog(
            onDismissRequest = { showPickSpecialChatDialog = false },
            title = { Text("Выберите особенный чат") },
            text = {
                LazyColumn(modifier = Modifier.height(280.dp)) {
                    items(personalChats, key = { it.id }) { chat ->
                        ListItem(
                            modifier = Modifier.clickable {
                                onSetSpecialChat(
                                    SpecialChatConfig(
                                        chatId = chat.id,
                                        title = chat.title,
                                        accountId = activeAccountId
                                    )
                                )
                                showPickSpecialChatDialog = false
                            },
                            leadingContent = {
                                AvatarView(chat.title, chat.avatarPath, size = 38.dp)
                            },
                            headlineContent = { Text(chat.title) }
                        )
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showPickSpecialChatDialog = false }) {
                    Text("Закрыть")
                }
            }
        )
    }
}
