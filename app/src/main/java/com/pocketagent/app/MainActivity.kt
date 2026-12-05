package com.pocketagent.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.NavType
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.pocketagent.app.agent.AgentActionBus
import com.pocketagent.app.ui.MainViewModel
import com.pocketagent.app.ui.screens.AgentHooksScreen
import com.pocketagent.app.ui.screens.ApiSettingsScreen
import com.pocketagent.app.ui.screens.AppConnectorsScreen
import com.pocketagent.app.ui.screens.ChatScreen
import com.pocketagent.app.ui.screens.McpScreen
import com.pocketagent.app.ui.screens.MiniAppScreen
import com.pocketagent.app.ui.screens.MiniAppToolsScreen
import com.pocketagent.app.ui.screens.RolesAndNotesScreen
import com.pocketagent.app.ui.screens.SkillsScreen
import com.pocketagent.app.ui.screens.ToolsOverviewScreen
import com.pocketagent.app.ui.screens.UsageScreen
import com.pocketagent.app.ui.screens.im.ChatThreadScreen
import com.pocketagent.app.ui.screens.im.MessagesScreen
import com.pocketagent.app.ui.components.AuroraBackground
import com.pocketagent.app.ui.theme.PocketAgentTheme
import com.pocketagent.app.ui.theme.ThemeMode

class MainActivity : ComponentActivity() {

    private var pendingOAuthUri: android.net.Uri? = null
    private var viewModelRef: MainViewModel? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleOAuthIntent(intent)

        // 上次启动如果崩过，把栈摆出来（可一键复制），不用连电脑抓 logcat
        CrashGuard.consumeLast(this)?.let { crash ->
            val brief = crash.lineSequence().take(6).joinToString("\n")
            AgentActionBus.showPopup(
                com.pocketagent.app.agent.NativePopupRequest(
                    title = "上次启动崩了一次",
                    message = brief,
                    confirmLabel = "知道了",
                    copyText = crash
                )
            )
        }

        setContent {
            val viewModel: MainViewModel = viewModel()
            viewModelRef = viewModel
            val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
            val popupRequest by AgentActionBus.popupRequests.collectAsStateWithLifecycle()
            val clipboard = LocalClipboardManager.current

            // 状态栏 / 导航栏图标跟随实际深浅色：暗色下用亮色图标，避免“深色屏幕上深色图标”看不见
            val systemDark = androidx.compose.foundation.isSystemInDarkTheme()
            val darkUi = when (themeMode) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            androidx.compose.runtime.SideEffect {
                val controller =
                    androidx.core.view.WindowCompat.getInsetsController(window, window.decorView)
                controller.isAppearanceLightStatusBars = !darkUi
                controller.isAppearanceLightNavigationBars = !darkUi
            }

            PocketAgentTheme(mode = themeMode) {
                AuroraBackground {
                val navController = rememberNavController()

                popupRequest?.let { req ->
                    AlertDialog(
                        onDismissRequest = { AgentActionBus.dismissPopup() },
                        title = { Text(req.title) },
                        text = { Text(req.message) },
                        dismissButton = {
                            if (!req.copyText.isNullOrBlank()) {
                                TextButton(onClick = {
                                    clipboard.setText(AnnotatedString(req.copyText))
                                    AgentActionBus.dismissPopup()
                                }) {
                                    Text("复制")
                                }
                            } else if (!req.cancelLabel.isNullOrBlank()) {
                                TextButton(onClick = { AgentActionBus.dismissPopup() }) {
                                    Text(req.cancelLabel)
                                }
                            }
                        },
                        confirmButton = {
                            Button(onClick = {
                                val nextPrompt = req.actionPrompt?.takeIf { it.isNotBlank() }
                                AgentActionBus.dismissPopup()
                                if (nextPrompt != null) {
                                    viewModel.sendMessage(nextPrompt)
                                }
                            }) {
                                Text(req.confirmLabel)
                            }
                        }
                    )
                }

                NavHost(
                    navController = navController,
                    startDestination = "messages",
                    enterTransition = {
                        slideIntoContainer(
                            towards = AnimatedContentTransitionScope.SlideDirection.Start,
                            animationSpec = tween(260)
                        )
                    },
                    exitTransition = {
                        slideOutOfContainer(
                            towards = AnimatedContentTransitionScope.SlideDirection.Start,
                            animationSpec = tween(260)
                        )
                    },
                    popEnterTransition = {
                        slideIntoContainer(
                            towards = AnimatedContentTransitionScope.SlideDirection.End,
                            animationSpec = tween(260)
                        )
                    },
                    popExitTransition = {
                        slideOutOfContainer(
                            towards = AnimatedContentTransitionScope.SlideDirection.End,
                            animationSpec = tween(260)
                        )
                    }
                ) {
                    composable("chat") {
                        ChatScreen(
                            viewModel = viewModel,
                            onOpenApiSettings = { navController.navigate("api_settings") },
                            onOpenRolesAndNotes = { navController.navigate("roles_notes") },
                            onOpenMcp = { navController.navigate("mcp") },
                            onOpenUsage = { navController.navigate("usage") },
                            onOpenMiniApps = { navController.navigate("mini_apps") },
                            onOpenMiniAppTools = { navController.navigate("mini_app_tools") },
                            onOpenSkills = { navController.navigate("skills") },
                            onOpenConnectors = { navController.navigate("connectors") },
                        onOpenAgentHooks = { navController.navigate("agent_hooks") },
                        onOpenToolsOverview = { navController.navigate("tools_overview") },
                        onOpenMiniApp = { appId -> navController.navigate("mini_apps?appId=$appId") },
                        onOpenMessages = { navController.popBackStack() },
                        onBack = { navController.popBackStack() }
                        )
                    }
                    composable("messages") {
                        MessagesScreen(
                            onOpenChat = { id ->
                                navController.navigate("messages/${android.net.Uri.encode(id)}")
                            },
                            onOpenAiChat = { navController.navigate("chat") }
                        )
                    }
                    composable(
                        route = "messages/{conversationId}",
                        arguments = listOf(
                            navArgument("conversationId") { type = NavType.StringType }
                        )
                    ) { entry ->
                        ChatThreadScreen(
                            conversationId = android.net.Uri.decode(
                                entry.arguments?.getString("conversationId") ?: ""
                            ),
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable("api_settings") {
                        ApiSettingsScreen(
                            viewModel = viewModel,
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable("roles_notes") {
                        RolesAndNotesScreen(
                            viewModel = viewModel,
                            onStartChatWithRole = {
                                navController.popBackStack("chat", inclusive = false)
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable("mcp") {
                        McpScreen(
                            viewModel = viewModel,
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable("usage") {
                        UsageScreen(
                            viewModel = viewModel,
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable("mini_app_tools") {
                        MiniAppToolsScreen(
                            viewModel = viewModel,
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable("skills") {
                        SkillsScreen(
                            viewModel = viewModel,
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable("connectors") {
                        AppConnectorsScreen(
                            viewModel = viewModel,
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable("agent_hooks") {
                        AgentHooksScreen(
                            viewModel = viewModel,
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable("tools_overview") {
                        ToolsOverviewScreen(
                            viewModel = viewModel,
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable(
                        route = "mini_apps?appId={appId}",
                        arguments = listOf(
                            navArgument("appId") {
                                type = NavType.LongType
                                defaultValue = 0L
                            }
                        )
                    ) { entry ->
                        MiniAppScreen(
                            viewModel = viewModel,
                            initialAppId = entry.arguments?.getLong("appId") ?: 0L,
                            onBack = { navController.popBackStack() },
                            onAskAi = { navController.popBackStack("chat", inclusive = false) }
                        )
                    }
                }
                }
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleOAuthIntent(intent)
    }

    /**
     * 处理 pocketagent://mcp/oauth?code=...&state=... 回调。
     */
    private fun handleOAuthIntent(intent: android.content.Intent?) {
        val data = intent?.data ?: return
        if (data.scheme != "pocketagent") return

        // MCP 授权回调
        if (data.host == "mcp") {
            val vm = viewModelRef
            if (vm == null) pendingOAuthUri = data else vm.handleMcpOAuthCallback(data)
            return
        }

        // 连接应用（开放平台）授权回调
        if (data.host == "connector") {
            viewModelRef?.handleConnectorOAuthCallback(data)
        }
    }

    override fun onResume() {
        super.onResume()
        val uri = pendingOAuthUri ?: return
        pendingOAuthUri = null
        viewModelRef?.handleMcpOAuthCallback(uri)
    }
}
