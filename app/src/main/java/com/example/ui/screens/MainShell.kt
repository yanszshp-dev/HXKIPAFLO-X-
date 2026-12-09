package com.example.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.BuildConfig
import com.example.R
import com.example.data.local.ActiveSession
import com.example.data.local.UserRole
import com.example.ui.theme.FrostedSurface
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.FloatingGlassNavBar
import com.example.ui.theme.FloatingNavTab
import com.example.ui.theme.MonochromeBadge
import com.example.ui.theme.MonochromeLiquidBackground
import com.example.ui.theme.Obsidian
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SlateGray
import com.example.ui.theme.lc
import com.example.ui.viewmodel.HxkViewModel
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable object RouteDashboard
@Serializable object RouteChatAi
@Serializable object RouteChatGlobal
@Serializable object RouteSettings
@Serializable object RouteAdminPanel

@Composable
fun MainShell(
    session: ActiveSession,
    viewModel: HxkViewModel,
    initialTabExtra: String? = null
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    val settings by viewModel.settingsState.collectAsStateWithLifecycle()
    val account by viewModel.currentAccount.collectAsStateWithLifecycle()
    val weeklyUsage by viewModel.weeklyUsage.collectAsStateWithLifecycle()
    val totalWeeklyUsage by viewModel.totalWeeklyUsage.collectAsStateWithLifecycle()
    val activityLogs by viewModel.activityLogs.collectAsStateWithLifecycle()
    val aiMessages by viewModel.aiMessages.collectAsStateWithLifecycle()
    val chatAiState by viewModel.chatAiState.collectAsStateWithLifecycle()
    val globalMessagesState by viewModel.globalMessagesState.collectAsStateWithLifecycle()
    val globalComposerState by viewModel.globalComposerState.collectAsStateWithLifecycle()
    val accessCodes by viewModel.accessCodes.collectAsStateWithLifecycle()

    var showAccountDialog by remember { mutableStateOf(false) }
    var showCsDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }

    LaunchedEffect(initialTabExtra) {
        if (initialTabExtra == "chat_ai") {
            navController.navigate(RouteChatAi) { launchSingleTop = true }
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDest = navBackStackEntry?.destination
    val isAdminScreen = currentDest?.hasRoute<RouteAdminPanel>() == true

    val currentTabKey = when {
        currentDest?.hasRoute<RouteChatAi>() == true -> "chat_ai"
        currentDest?.hasRoute<RouteChatGlobal>() == true -> "chat_global"
        currentDest?.hasRoute<RouteSettings>() == true -> "setting"
        else -> "dashboard"
    }

    val bottomTabs = remember {
        listOf(
            FloatingNavTab("dashboard", "dashboard", Icons.Rounded.Dashboard, "tab_dashboard"),
            FloatingNavTab("chat_ai", "chat ai", Icons.AutoMirrored.Rounded.Chat, "tab_chat_ai"),
            FloatingNavTab("chat_global", "global", Icons.Rounded.Public, "tab_chat_global"),
            FloatingNavTab("setting", "setting", Icons.Rounded.Settings, "tab_setting")
        )
    }

    fun navigateToTab(routeKey: String) {
        viewModel.touchUserActivity()
        val dest: Any = when (routeKey) {
            "chat_ai" -> RouteChatAi
            "chat_global" -> RouteChatGlobal
            "setting" -> RouteSettings
            else -> RouteDashboard
        }
        navController.navigate(dest) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    if (showAccountDialog) {
        AlertDialog(
            onDismissRequest = { showAccountDialog = false },
            containerColor = PureWhite,
            title = { Text("info akun".lc(), color = Obsidian) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("nama: ${session.displayName.lc()}".lc(), color = Obsidian)
                    Text("kode: ${session.code.lowercase()}".lc(), color = Obsidian)
                    Text("role: ${session.role.name.lowercase()}".lc(), color = Obsidian)
                    Text("status: ${account?.status?.lowercase() ?: "approved"}".lc(), color = SlateGray)
                    Text("pakai: ${account?.usedCount ?: 1} / ${account?.maxUses ?: 100}".lc(), color = SlateGray)
                }
            },
            confirmButton = {
                TextButton(onClick = { showAccountDialog = false }) {
                    Text("tutup", color = Obsidian)
                }
            }
        )
    }

    if (showCsDialog) {
        AlertDialog(
            onDismissRequest = { showCsDialog = false },
            containerColor = PureWhite,
            title = { Text("customer service".lc(), color = Obsidian) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("hubungi tim resmi hxkipaflox:".lc(), color = SlateGray)
                    Text("• telegram: ${settings.csTelegram}".lc(), modifier = Modifier.clickable {
                        openExternalLink(context, settings.csTelegram) { viewModel.showToast(it) }
                    }, color = Obsidian)
                    Text("• whatsapp: ${settings.csWhatsapp}".lc(), modifier = Modifier.clickable {
                        openExternalLink(context, settings.csWhatsapp) { viewModel.showToast(it) }
                    }, color = Obsidian)
                    Text("• email: ${settings.csEmail}".lc(), modifier = Modifier.clickable {
                        openExternalLink(context, settings.csEmail) { viewModel.showToast(it) }
                    }, color = Obsidian)
                }
            },
            confirmButton = {
                TextButton(onClick = { showCsDialog = false }) {
                    Text("tutup", color = Obsidian)
                }
            }
        )
    }

    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            containerColor = PureWhite,
            title = { Text("about hxkipaflox".lc(), color = Obsidian) },
            text = {
                Text(
                    "hxkipaflox v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE}). suite monokrom liquid-glass dengan asisten ai multi-model, chat global realtime, panel bubble melayang, dan manajemen akses berbasis role.".lc(),
                    color = Obsidian
                )
            },
            confirmButton = {
                TextButton(onClick = { showAboutDialog = false }) {
                    Text("tutup", color = Obsidian)
                }
            }
        )
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = PureWhite,
                modifier = Modifier.width(290.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .systemBarsPadding()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(vertical = 10.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_avatar_kepala),
                            contentDescription = "avatar",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .border(1.5.dp, Obsidian, CircleShape)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("hxkipaflox".lc(), style = MaterialTheme.typography.titleLarge, color = Obsidian)
                            Text(
                                "${session.displayName.lc()} • ${session.role.name.lowercase()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = SlateGray
                            )
                        }
                    }

                    HorizontalDivider(color = HairlineBorder)
                    Spacer(Modifier.height(6.dp))

                    if (session.role == UserRole.DEVELOPER || session.role == UserRole.RESELLER) {
                        NavigationDrawerItem(
                            label = { Text("admin panel".lc()) },
                            selected = isAdminScreen,
                            onClick = {
                                scope.launch { drawerState.close() }
                                navController.navigate(RouteAdminPanel) { launchSingleTop = true }
                            },
                            icon = { Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null) },
                            colors = NavigationDrawerItemDefaults.colors(
                                selectedContainerColor = Obsidian,
                                selectedIconColor = PureWhite,
                                selectedTextColor = PureWhite,
                                unselectedContainerColor = FrostedSurface,
                                unselectedIconColor = Obsidian,
                                unselectedTextColor = Obsidian
                            )
                        )
                    }

                    NavigationDrawerItem(
                        label = { Text("info akun".lc()) },
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                            showAccountDialog = true
                        },
                        icon = { Icon(Icons.Rounded.Person, contentDescription = null) }
                    )

                    NavigationDrawerItem(
                        label = { Text("customer service".lc()) },
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                            showCsDialog = true
                        },
                        icon = { Icon(Icons.Rounded.SupportAgent, contentDescription = null) }
                    )

                    NavigationDrawerItem(
                        label = { Text("about app".lc()) },
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                            showAboutDialog = true
                        },
                        icon = { Icon(Icons.Rounded.Info, contentDescription = null) }
                    )

                    Spacer(Modifier.weight(1f))
                    HorizontalDivider(color = HairlineBorder)

                    NavigationDrawerItem(
                        label = { Text("logout".lc()) },
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                            viewModel.logout()
                        },
                        icon = { Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null) }
                    )
                }
            }
        }
    ) {
        MonochromeLiquidBackground {
            Scaffold(
                containerColor = Color.Transparent,
                topBar = {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { scope.launch { drawerState.open() } },
                            modifier = Modifier
                                .testTag("drawer_menu_button")
                                .clip(CircleShape)
                                .background(Color(0xD9FFFFFF))
                                .border(1.dp, HairlineBorder, CircleShape)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Menu,
                                contentDescription = "buka menu",
                                tint = Obsidian
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = "hxkipaflox".lc(),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = Obsidian,
                            modifier = Modifier.weight(1f)
                        )
                        MonochromeBadge(
                            text = session.role.name.lowercase(),
                            filled = true
                        )
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = RouteDashboard,
                        enterTransition = {
                            fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) +
                                slideInHorizontally(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) { it / 10 }
                        },
                        exitTransition = {
                            fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) +
                                slideOutHorizontally(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) { -it / 10 }
                        }
                    ) {
                        composable<RouteDashboard> {
                            DashboardScreen(
                                session = session,
                                account = account,
                                settings = settings,
                                weeklyUsage = weeklyUsage,
                                totalWeeklyUsage = totalWeeklyUsage,
                                logs = activityLogs,
                                onToggleFloating = { viewModel.toggleFloatingPanel(it) }
                            )
                        }
                        composable<RouteChatAi> {
                            ChatAiScreen(
                                messages = aiMessages,
                                uiState = chatAiState,
                                settings = settings,
                                onSelectModel = { viewModel.updateSelectedModel(it) },
                                onSendPrompt = { viewModel.sendAiMessage(it) },
                                onRetryError = { viewModel.retryLastAiMessage(it) },
                                onAttachDocument = { viewModel.attachDocumentUri(it) },
                                onAttachImage = { viewModel.attachImageUri(it) },
                                onAttachCameraBitmapBase64 = { viewModel.attachCapturedBitmapBase64(it) },
                                onClearPendingAttachments = { viewModel.clearPendingAiAttachments() },
                                onOnboardingDone = { viewModel.markChatOnboardingDone() },
                                onClearChat = { viewModel.clearAiChat() }
                            )
                        }
                        composable<RouteChatGlobal> {
                            ChatGlobalScreen(
                                session = session,
                                streamState = globalMessagesState,
                                composerState = globalComposerState,
                                onRefresh = { viewModel.refreshGlobalChat() },
                                onAttachImage = { viewModel.attachGlobalChatImage(it) },
                                onClearPendingImage = { viewModel.clearGlobalPendingImage() },
                                onSendMessage = { viewModel.sendGlobalMessage(it) }
                            )
                        }
                        composable<RouteSettings> {
                            SettingsScreen(
                                session = session,
                                settings = settings,
                                initialCustomApiKey = viewModel.repository.sessionManager.getCustomApiKey(),
                                onSelectModel = { viewModel.updateSelectedModel(it) },
                                onSaveAiConfig = { url, key -> viewModel.updateAiConfig(url, key) },
                                onOverlayAlphaChange = { viewModel.updateOverlayAlpha(it) },
                                onOverlayBackgroundSelected = { uri, isVideo ->
                                    viewModel.updateOverlayBackground(uri, isVideo)
                                },
                                onResetOverlayBackground = { viewModel.resetOverlayBackground() },
                                onToggleDeviceBinding = { viewModel.toggleDeviceBinding(it) },
                                onExportConfigJson = { viewModel.exportConfigJson() },
                                onImportConfigJson = { viewModel.importConfigJson(it) },
                                onCheckUpdateNow = { viewModel.checkUpdateNow() },
                                onOpenAccountInfo = { showAccountDialog = true },
                                onOpenAbout = { showAboutDialog = true },
                                onLogout = { viewModel.logout() },
                                onShowMessage = { viewModel.showToast(it) }
                            )
                        }
                        composable<RouteAdminPanel> {
                            AdminPanelScreen(
                                session = session,
                                settings = settings,
                                codes = accessCodes,
                                onCreateCode = { r, c, d, m, n -> viewModel.createAccessCode(r, c, d, m, n) },
                                onApproveCode = { viewModel.approveCode(it) },
                                onExtendCode = { viewModel.extendCode(it) },
                                onRevokeCode = { viewModel.revokeCode(it) },
                                onDeleteCode = { viewModel.deleteCode(it) },
                                onForceUpdate = { ver, url, chk -> viewModel.pushForceUpdate(ver, url, chk) },
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }

                    if (!isAdminScreen) {
                        FloatingGlassNavBar(
                            tabs = bottomTabs,
                            selectedRoute = currentTabKey,
                            onSelect = { navigateToTab(it) },
                            modifier = Modifier.align(Alignment.BottomCenter)
                        )
                    }
                }
            }
        }
    }
}
