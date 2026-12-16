package com.uoigram.app.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.uoigram.app.data.AccountMeta
import com.uoigram.app.data.BotBinding
import com.uoigram.app.data.SpecialChatConfig
import com.uoigram.app.tdlib.TelegramManager
import com.uoigram.app.ui.components.AvatarView
import com.uoigram.app.ui.components.BotWithAccountAvatar
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.drinkless.tdlib.TdApi
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin

private enum class WheelActionType {
    BOTS, SPECIAL, CHATS
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HomeHubScreen(
    activeAccount: AccountMeta?,
    meUser: TdApi.User?,
    myBio: String,
    accountMetas: Map<String, AccountMeta>,
    botBindings: List<BotBinding>,
    specialChat: SpecialChatConfig?,
    tdlibVersion: String,
    isOnline: Boolean,
    onToggleOnline: (Boolean) -> Unit,
    onUpdateBio: (String) -> Unit,
    onOpenBotChat: (accountId: String, chatId: Long) -> Unit,
    onOpenAllChats: () -> Unit,
    onOpenSpecialChat: (accountId: String, chatId: Long) -> Unit,
    onOpenSettings: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val greeting = remember { TelegramManager.getMoscowGreeting() }
    val enabledBots = remember(botBindings) { botBindings.filter { it.enabled } }
    var showBotsSheet by remember { mutableStateOf(false) }
    var showProfileSheet by remember { mutableStateOf(false) }

    // Плавное появление аватарки и приветствия
    val contentAlpha = remember { Animatable(0f) }
    val contentScale = remember { Animatable(0.92f) }
    LaunchedEffect(Unit) {
        launch { contentAlpha.animateTo(1f, tween(500, easing = FastOutSlowInEasing)) }
        launch { contentScale.animateTo(1f, spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessLow)) }
    }

    // Револьверное колесо: 6 камер по 60°, свободное вращение с затуханием 5-10 секунд
    val wheelAngle = remember { Animatable(0f) }
    var isSpinning by remember { mutableStateOf(false) }
    var spinJob by remember { mutableStateOf<Job?>(null) }

    val wheelBgColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.65f)
    val density = LocalDensity.current
    val radiusPx = with(density) { 155.dp.toPx() }
    val yCenterOffsetPx = with(density) { 40.dp.toPx() }

    fun stopAndSnapWheel() {
        spinJob?.cancel()
        spinJob = scope.launch {
            isSpinning = false
            val target = (wheelAngle.value / 60f).roundToInt() * 60f
            wheelAngle.animateTo(
                target,
                spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)
            )
        }
    }

    fun startRevolverSpin(initialVelocityDegPerSec: Float) {
        spinJob?.cancel()
        spinJob = scope.launch {
            isSpinning = true
            var velocity = initialVelocityDegPerSec.coerceIn(-2400f, 2400f)
            if (abs(velocity) < 380f) {
                velocity = if (velocity >= 0f) 420f else -420f
            }
            var lastNanos = withFrameNanos { it }
            // Затухание ~0.58/с: скорость плавно угасает за 6-8 секунд, если не трогать колесо
            val damping = 0.58f
            while (abs(velocity) > 18f) {
                val now = withFrameNanos { it }
                val dt = ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                lastNanos = now
                wheelAngle.snapTo(wheelAngle.value + velocity * dt)
                velocity *= exp(-damping * dt)
            }
            isSpinning = false
            val snapped = (wheelAngle.value / 60f).roundToInt() * 60f
            wheelAngle.animateTo(
                snapped,
                spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)
            )
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                title = {
                    Surface(
                        onClick = { onToggleOnline(!isOnline) },
                        shape = RoundedCornerShape(50),
                        color = if (isOnline) Color(0xFF43A047).copy(alpha = 0.22f)
                        else MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.65f)
                    ) {
                        Text(
                            text = if (isOnline) "● В сети" else "○ Не в сети",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (isOnline) Color(0xFF66BB6A) else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Rounded.Settings, contentDescription = "Настройки")
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Центр: большая аватарка (нажатие открывает профиль и описание) и приветствие
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset(y = (-72).dp)
                    .padding(horizontal = 24.dp)
                    .alpha(contentAlpha.value)
                    .scale(contentScale.value)
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.Transparent,
                    border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { showProfileSheet = true }
                ) {
                    Box(modifier = Modifier.padding(4.dp)) {
                        AvatarView(
                            title = activeAccount?.displayName ?: "uoigram",
                            avatarPath = activeAccount?.avatarPath,
                            size = 104.dp
                        )
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = greeting,
                    style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )
                if (activeAccount != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = activeAccount.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showProfileSheet = true }
                            .padding(horizontal = 10.dp, vertical = 2.dp)
                    )
                }
            }

            // Нижнее револьверное колесо (крутится по инерции 5-10 сек или останавливается касанием)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(235.dp)
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = {
                                if (isSpinning) {
                                    stopAndSnapWheel()
                                }
                            }
                        )
                    }
                    .pointerInput(Unit) {
                        val velocityTracker = VelocityTracker()
                        detectHorizontalDragGestures(
                            onDragStart = {
                                spinJob?.cancel()
                                isSpinning = false
                                velocityTracker.resetTracking()
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                velocityTracker.addPosition(change.uptimeMillis, change.position)
                                scope.launch {
                                    wheelAngle.snapTo(wheelAngle.value + dragAmount * 0.35f)
                                }
                            },
                            onDragEnd = {
                                val vx = velocityTracker.calculateVelocity().x
                                val angularVel = vx * 0.35f
                                if (abs(angularVel) > 95f) {
                                    startRevolverSpin(angularVel)
                                } else {
                                    stopAndSnapWheel()
                                }
                            },
                            onDragCancel = {
                                stopAndSnapWheel()
                            }
                        )
                    },
                contentAlignment = Alignment.BottomCenter
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                ) {
                    drawCircle(
                        color = wheelBgColor,
                        radius = size.width * 0.58f,
                        center = Offset(size.width / 2f, size.height + size.width * 0.14f)
                    )
                }

                // 6 камер револьвера: по кругу через каждые 60°
                val chambers = remember {
                    listOf(
                        WheelActionType.SPECIAL, // 0° (под аватаркой в начале)
                        WheelActionType.CHATS,   // 60° (справа)
                        WheelActionType.BOTS,    // 120°
                        WheelActionType.SPECIAL, // 180°
                        WheelActionType.CHATS,   // 240°
                        WheelActionType.BOTS     // 300° (-60°, слева)
                    )
                }

                val currentAngle = wheelAngle.value

                chambers.forEachIndexed { index, actionType ->
                    val baseAngle = index * 60f
                    val rawDiff = (baseAngle + currentAngle) % 360f
                    val normDiff = ((rawDiff + 540f) % 360f) - 180f // [-180, 180], 0° = ровно под аватаркой

                    // Отрисовываем только кнопки, находящиеся в видимой верхней части колеса
                    if (abs(normDiff) <= 105f) {
                        val rad = ((normDiff - 90f) * PI / 180.0)
                        val x = (radiusPx * cos(rad)).roundToInt()
                        val y = (radiusPx * sin(rad) + yCenterOffsetPx).roundToInt()

                        val isAtTopSlot = abs(normDiff) < 14f
                        val isLockedGreen = isAtTopSlot && !isSpinning
                        val scaleFactor = if (isAtTopSlot) 1.16f else 0.90f

                        val (icon, desc, defaultBg, defaultFg) = when (actionType) {
                            WheelActionType.BOTS -> QuadAction(
                                Icons.Rounded.SmartToy,
                                "Боты",
                                MaterialTheme.colorScheme.tertiaryContainer,
                                MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            WheelActionType.SPECIAL -> QuadAction(
                                Icons.Rounded.Star,
                                "Избранное",
                                Color(0xFFFFD54F),
                                Color(0xFF3E2723)
                            )
                            WheelActionType.CHATS -> QuadAction(
                                Icons.Rounded.Person,
                                "Обычные чаты",
                                MaterialTheme.colorScheme.primaryContainer,
                                MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }

                        val targetBg = if (isLockedGreen) Color(0xFF4CAF50) else defaultBg
                        val targetFg = if (isLockedGreen) Color.White else defaultFg
                        val animatedBg by animateColorAsState(
                            targetValue = targetBg,
                            animationSpec = tween(220),
                            label = "chamberBg"
                        )
                        val animatedFg by animateColorAsState(
                            targetValue = targetFg,
                            animationSpec = tween(220),
                            label = "chamberFg"
                        )

                        WheelCircleButton(
                            icon = icon,
                            contentDescription = desc,
                            containerColor = animatedBg,
                            contentColor = animatedFg,
                            border = if (isLockedGreen) BorderStroke(3.dp, Color(0xFFA5D6A7)) else null,
                            scaleFactor = scaleFactor,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .offset { IntOffset(x, y) },
                            onClick = {
                                if (isSpinning) {
                                    stopAndSnapWheel()
                                } else {
                                    when (actionType) {
                                        WheelActionType.BOTS -> {
                                            if (enabledBots.size == 1) {
                                                val b = enabledBots.first()
                                                onOpenBotChat(b.accountId, b.chatId)
                                            } else {
                                                showBotsSheet = true
                                            }
                                        }
                                        WheelActionType.SPECIAL -> {
                                            if (specialChat != null) {
                                                onOpenSpecialChat(specialChat.accountId, specialChat.chatId)
                                            } else {
                                                onOpenSettings()
                                            }
                                        }
                                        WheelActionType.CHATS -> onOpenAllChats()
                                    }
                                }
                            }
                        )
                    }
                }
            }

            // Правый нижний угол: версия настоящего Telegram (TDLib)
            Text(
                text = "TDLib $tdlibVersion",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = 14.dp, bottom = 10.dp)
            )
        }
    }

    // Профиль пользователя (открывается по нажатию на аватарку)
    if (showProfileSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var editingBio by remember { mutableStateOf(false) }
        var bioDraft by remember(myBio) { mutableStateOf(myBio) }
        val username = meUser?.usernames?.activeUsernames?.firstOrNull()

        ModalBottomSheet(
            onDismissRequest = { showProfileSheet = false },
            sheetState = sheetState,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp)
                    .padding(bottom = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AvatarView(
                    title = activeAccount?.displayName ?: "uoigram",
                    avatarPath = activeAccount?.avatarPath,
                    size = 86.dp
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = activeAccount?.displayName ?: "Профиль",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                )
                val subtitle = buildList {
                    if (!username.isNullOrBlank()) add("@$username")
                    if (!activeAccount?.phone.isNullOrBlank()) add("+${activeAccount!!.phone}")
                }.joinToString(" • ")
                if (subtitle.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Блок описания (О себе)
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "О себе",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            IconButton(
                                onClick = {
                                    if (editingBio) {
                                        onUpdateBio(bioDraft)
                                        editingBio = false
                                    } else {
                                        bioDraft = myBio
                                        editingBio = true
                                    }
                                },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = if (editingBio) Icons.Rounded.Check else Icons.Rounded.Edit,
                                    contentDescription = if (editingBio) "Сохранить" else "Редактировать",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        if (editingBio) {
                            OutlinedTextField(
                                value = bioDraft,
                                onValueChange = { if (it.length <= 70) bioDraft = it },
                                placeholder = { Text("Напишите о себе...") },
                                singleLine = false,
                                maxLines = 3,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(onClick = { editingBio = false }) { Text("Отмена") }
                                Spacer(modifier = Modifier.width(6.dp))
                                Button(onClick = {
                                    onUpdateBio(bioDraft)
                                    editingBio = false
                                }) {
                                    Text("Сохранить")
                                }
                            }
                        } else {
                            Text(
                                text = myBio.ifBlank { "Описание не указано. Нажмите карандаш, чтобы добавить." },
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (myBio.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant
                                else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Кнопки действий, привязанные к аватарке / профилю
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(onClick = {
                        showProfileSheet = false
                        onOpenAllChats()
                    }) {
                        Icon(Icons.Rounded.ChatBubbleOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Чаты")
                    }
                    FilledTonalButton(onClick = {
                        showProfileSheet = false
                        if (specialChat != null) {
                            onOpenSpecialChat(specialChat.accountId, specialChat.chatId)
                        } else {
                            onOpenSettings()
                        }
                    }) {
                        Icon(Icons.Rounded.Star, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Избранное")
                    }
                    OutlinedButton(onClick = { onToggleOnline(!isOnline) }) {
                        Icon(
                            if (isOnline) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isOnline) "В сети" else "Невидимка")
                    }
                    OutlinedButton(onClick = {
                        showProfileSheet = false
                        onOpenSettings()
                    }) {
                        Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Настройки")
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

private data class QuadAction(
    val icon: ImageVector,
    val desc: String,
    val bg: Color,
    val fg: Color
)

@Composable
private fun WheelCircleButton(
    icon: ImageVector,
    contentDescription: String,
    containerColor: Color,
    contentColor: Color,
    border: BorderStroke? = null,
    scaleFactor: Float,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val animatedScale by animateFloatAsState(
        targetValue = if (isPressed) scaleFactor * 0.88f else scaleFactor,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "wheelButtonScale"
    )

    Surface(
        shape = CircleShape,
        color = containerColor,
        border = border,
        shadowElevation = 6.dp,
        modifier = modifier
            .size(72.dp)
            .scale(animatedScale)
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
                modifier = Modifier.size(32.dp)
            )
        }
    }
}
