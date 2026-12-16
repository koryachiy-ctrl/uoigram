package com.uoigram.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.setValue
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.uoigram.app.tdlib.TdAuthState
import com.uoigram.app.ui.screens.ApiSetupScreen
import com.uoigram.app.ui.screens.ChatDetailScreen
import com.uoigram.app.ui.screens.ChatListScreen
import com.uoigram.app.ui.screens.HomeHubScreen
import com.uoigram.app.ui.screens.LoginScreen
import com.uoigram.app.ui.screens.SettingsScreen
import com.uoigram.app.ui.theme.UoigramTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as UoigramApp
        setContent {
            val themeMode by app.settingsRepository.themeMode.collectAsState()
            val dynamicColor by app.settingsRepository.dynamicColor.collectAsState()
            val accentColor by app.settingsRepository.accentColor.collectAsState()
            UoigramTheme(
                themeMode = themeMode,
                dynamicColor = dynamicColor,
                accentColor = accentColor
            ) {
                UoigramNavRoot(app)
            }
        }
    }
}

@Composable
private fun UoigramNavRoot(app: UoigramApp) {
    val manager = app.telegramManager
    val settings = app.settingsRepository

    val apiId by settings.apiId.collectAsState()
    val apiHash by settings.apiHash.collectAsState()
    val themeMode by settings.themeMode.collectAsState()
    val dynamicColor by settings.dynamicColor.collectAsState()
    val accentColor by settings.accentColor.collectAsState()
    val activeAccountId by settings.activeAccountId.collectAsState()
    val accountIds by settings.accountIds.collectAsState()
    val accountMetas by settings.accountMetas.collectAsState()
    val botBindings by settings.botBindings.collectAsState()
    val specialChat by settings.specialChat.collectAsState()

    val activeClient by manager.activeClient.collectAsState()
    val authState by activeClient.authState.collectAsState()
    val authError by activeClient.authError.collectAsState()
    val chats by activeClient.chats.collectAsState()
    val tdlibVersion by activeClient.tdlibVersion.collectAsState()
    val isOnline by activeClient.isOnline.collectAsState()
    val meUser by activeClient.me.collectAsState()
    val myBio by activeClient.myBio.collectAsState()
    val rootScope = rememberCoroutineScope()

    var editingApiManually by remember { mutableStateOf(false) }

    if (apiId <= 0 || apiHash.isBlank() || editingApiManually) {
        ApiSetupScreen(
            initialApiId = apiId,
            initialApiHash = apiHash,
            onContinue = { newId, newHash ->
                settings.saveApiCredentials(newId, newHash)
                editingApiManually = false
                manager.startAccount(activeAccountId)
            }
        )
        return
    }

    if (authState !is TdAuthState.Ready) {
        LoginScreen(
            authState = authState,
            authError = authError,
            canEditApi = true,
            onEditApi = { editingApiManually = true },
            onSendPhone = { phone -> activeClient.sendPhoneNumber(phone) },
            onSendCode = { code -> activeClient.sendCode(code) },
            onSendPassword = { pass -> activeClient.sendPassword(pass) }
        )
        return
    }

    val navController = rememberNavController()
    val animDuration = 180

    NavHost(
        navController = navController,
        startDestination = "hub",
        enterTransition = {
            fadeIn(tween(animDuration, easing = FastOutSlowInEasing)) +
                slideInHorizontally(tween(animDuration, easing = FastOutSlowInEasing)) { it / 6 } +
                scaleIn(initialScale = 0.96f, animationSpec = tween(animDuration, easing = FastOutSlowInEasing))
        },
        exitTransition = {
            fadeOut(tween(150, easing = FastOutSlowInEasing)) +
                slideOutHorizontally(tween(150, easing = FastOutSlowInEasing)) { -it / 8 }
        },
        popEnterTransition = {
            fadeIn(tween(animDuration, easing = FastOutSlowInEasing)) +
                slideInHorizontally(tween(animDuration, easing = FastOutSlowInEasing)) { -it / 6 }
        },
        popExitTransition = {
            fadeOut(tween(150, easing = FastOutSlowInEasing)) +
                slideOutHorizontally(tween(150, easing = FastOutSlowInEasing)) { it / 6 }
        }
    ) {
        composable("hub") {
            HomeHubScreen(
                activeAccount = accountMetas[activeAccountId],
                meUser = meUser,
                myBio = myBio,
                accountMetas = accountMetas,
                botBindings = botBindings,
                specialChat = specialChat,
                tdlibVersion = tdlibVersion,
                isOnline = isOnline,
                onToggleOnline = { online ->
                    rootScope.launch { activeClient.setOnline(online) }
                },
                onUpdateBio = { newBio ->
                    rootScope.launch { activeClient.updateMyBio(newBio) }
                },
                onOpenBotChat = { accId, chatId ->
                    if (accId != activeAccountId) {
                        manager.switchAccount(accId)
                    }
                    navController.navigate("chat/$chatId")
                },
                onOpenAllChats = {
                    navController.navigate("chats")
                },
                onOpenSpecialChat = { accId, chatId ->
                    if (accId != activeAccountId) {
                        manager.switchAccount(accId)
                    }
                    navController.navigate("chat/$chatId")
                },
                onOpenSettings = {
                    navController.navigate("settings")
                }
            )
        }

        composable("chats") {
            ChatListScreen(
                chats = chats,
                activeAccountId = activeAccountId,
                accountIds = accountIds,
                accountMetas = accountMetas,
                onBack = { navController.popBackStack() },
                onRefresh = { activeClient.loadChats() },
                onOpenChat = { chatId ->
                    navController.navigate("chat/$chatId")
                },
                onSwitchAccount = { accId ->
                    manager.switchAccount(accId)
                },
                onAddAccount = {
                    manager.addNewAccount()
                },
                onOpenSettings = {
                    navController.navigate("settings")
                }
            )
        }

        composable(
            route = "chat/{chatId}",
            arguments = listOf(navArgument("chatId") { type = NavType.LongType })
        ) { backStackEntry ->
            val chatId = backStackEntry.arguments?.getLong("chatId") ?: 0L
            ChatDetailScreen(
                client = activeClient,
                chatId = chatId,
                onBack = { navController.popBackStack() }
            )
        }

        composable("settings") {
            SettingsScreen(
                activeAccountId = activeAccountId,
                accountIds = accountIds,
                accountMetas = accountMetas,
                chats = chats,
                botBindings = botBindings,
                specialChat = specialChat,
                themeMode = themeMode,
                dynamicColor = dynamicColor,
                accentColor = accentColor,
                onBack = { navController.popBackStack() },
                onThemeModeChange = { settings.setThemeMode(it) },
                onDynamicColorChange = { settings.setDynamicColor(it) },
                onAccentColorChange = { settings.setAccentColor(it) },
                onSwitchAccount = { accId ->
                    manager.switchAccount(accId)
                },
                onAddAccount = {
                    manager.addNewAccount()
                },
                onEditApi = {
                    editingApiManually = true
                },
                onAddBotBinding = { binding ->
                    settings.addOrUpdateBotBinding(binding)
                },
                onToggleBotBinding = { id, enabled ->
                    settings.toggleBotBinding(id, enabled)
                },
                onRemoveBotBinding = { id ->
                    settings.removeBotBinding(id)
                },
                onSearchPublicBot = { accId, username ->
                    val targetClient = manager.getOrCreateClient(accId)
                    targetClient.searchPublicChat(username)
                },
                onSetSpecialChat = { config ->
                    settings.setSpecialChat(config)
                }
            )
        }
    }
}
