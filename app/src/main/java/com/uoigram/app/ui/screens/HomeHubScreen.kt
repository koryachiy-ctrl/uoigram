package com.uoigram.app.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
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
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeHubScreen(
    activeAccount: AccountMeta?,
    accountMetas: Map<String, AccountMeta>,
    botBindings: List<BotBinding>,
    specialChat: SpecialChatConfig?,
    tdlibVersion: String,
    isOnline: Boolean,
    onToggleOnline: (Boolean) -> Unit,
    onOpenBotChat: (accountId: String, chatId: Long) -> Unit,
    onOpenAllChats: () -> Unit,
    onOpenSpecialChat: (accountId: String, chatId: Long) -> Unit,
    onOpenSettings: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val greeting = remember { TelegramManager.getMoscowGreeting() }
    val enabledBots = remember(botBindings) { botBindings.filter { it.enabled } }
    var showBotsSheet by remember { mutableStateOf(false) }

    // Плавное появление аватарки и приветствия
    val contentAlpha = remember { Animatable(0f) }
    val contentScale = remember { Animatable(0.92f) }
    LaunchedEffect(Unit) {
        launch { contentAlpha.animateTo(1f, tween(500, easing = FastOutSlowInEasing)) }
        launch { contentScale.animateTo(1f, spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessLow)) }
    }

    // Угол поворота нижнего полукруглого колеса (в градусах)
    val wheelAngle = remember { Animatable(0f) }
    var dragTarget by remember { mutableFloatStateOf(0f) }

    val wheelBgColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.65f)
    val density = LocalDensity.current
    val radiusPx = with(density) { 155.dp.toPx() }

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
            // Центр: большая аватарка и приветствие (как на рисунке жёлтым)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset(y = (-68).dp)
                    .padding(horizontal = 24.dp)
                    .alpha(contentAlpha.value)
                    .scale(contentScale.value)
            ) {
                AvatarView(
                    title = activeAccount?.displayName ?: "uoigram",
                    avatarPath = activeAccount?.avatarPath,
                    size = 104.dp
                )
                Spacer(modifier = Modifier.height(16.dp))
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
                        textAlign = TextAlign.Center
                    )
                }
            }

            // Нижнее полукруглое колесо, которое можно вертеть
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(230.dp)
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures(
                            onHorizontalDrag = { _, dragAmount ->
                                dragTarget = (dragTarget + dragAmount * 0.28f).coerceIn(-65f, 65f)
                                scope.launch {
                                    wheelAngle.snapTo(dragTarget)
                                }
                            },
                            onDragEnd = {
                                val snapped = when {
                                    dragTarget < -22f -> -46f
                                    dragTarget > 22f -> 46f
                                    else -> 0f
                                }
                                dragTarget = snapped
                                scope.launch {
                                    wheelAngle.animateTo(
                                        snapped,
                                        spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)
                                    )
                                }
                            }
                        )
                    },
                contentAlignment = Alignment.BottomCenter
            ) {
                // Полукруглый фон колеса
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

                // 3 кнопки на колесе: Боты (-46°), Жёлтая звезда (0°), Чаты (+46°)
                val baseAngles = listOf(-46f, 0f, 46f)
                val currentAngle = wheelAngle.value

                // Кнопка 1: Боты
                val a1Rad = ((baseAngles[0] + currentAngle - 90f) * PI / 180.0)
                val x1 = (radiusPx * cos(a1Rad)).roundToInt()
                val y1 = (radiusPx * sin(a1Rad)).roundToInt() + with(density) { 40.dp.toPx() }.roundToInt()
                val s1 = if (kotlin.math.abs(baseAngles[0] + currentAngle) < 20f) 1.14f else 0.92f

                WheelCircleButton(
                    icon = Icons.Rounded.SmartToy,
                    contentDescription = "Боты",
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    scaleFactor = s1,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .offset { IntOffset(x1, y1) },
                    onClick = {
                        if (enabledBots.size == 1) {
                            val b = enabledBots.first()
                            onOpenBotChat(b.accountId, b.chatId)
                        } else {
                            showBotsSheet = true
                        }
                    }
                )

                // Кнопка 2: Жёлтая звезда (Избранное)
                val a2Rad = ((baseAngles[1] + currentAngle - 90f) * PI / 180.0)
                val x2 = (radiusPx * cos(a2Rad)).roundToInt()
                val y2 = (radiusPx * sin(a2Rad)).roundToInt() + with(density) { 40.dp.toPx() }.roundToInt()
                val s2 = if (kotlin.math.abs(baseAngles[1] + currentAngle) < 20f) 1.14f else 0.92f

                WheelCircleButton(
                    icon = Icons.Rounded.Star,
                    contentDescription = "Избранное",
                    containerColor = Color(0xFFFFD54F),
                    contentColor = Color(0xFF3E2723),
                    scaleFactor = s2,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .offset { IntOffset(x2, y2) },
                    onClick = {
                        if (specialChat != null) {
                            onOpenSpecialChat(specialChat.accountId, specialChat.chatId)
                        } else {
                            onOpenSettings()
                        }
                    }
                )

                // Кнопка 3: Обычные чаты
                val a3Rad = ((baseAngles[2] + currentAngle - 90f) * PI / 180.0)
                val x3 = (radiusPx * cos(a3Rad)).roundToInt()
                val y3 = (radiusPx * sin(a3Rad)).roundToInt() + with(density) { 40.dp.toPx() }.roundToInt()
                val s3 = if (kotlin.math.abs(baseAngles[2] + currentAngle) < 20f) 1.14f else 0.92f

                WheelCircleButton(
                    icon = Icons.Rounded.Person,
                    contentDescription = "Обычные чаты",
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    scaleFactor = s3,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .offset { IntOffset(x3, y3) },
                    onClick = onOpenAllChats
                )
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
private fun WheelCircleButton(
    icon: ImageVector,
    contentDescription: String,
    containerColor: Color,
    contentColor: Color,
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
