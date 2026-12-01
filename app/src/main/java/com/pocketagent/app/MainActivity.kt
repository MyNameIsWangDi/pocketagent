package com.pocketagent.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.NavType
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.pocketagent.app.ui.MainViewModel
import com.pocketagent.app.ui.screens.ApiSettingsScreen
import com.pocketagent.app.ui.screens.ChatScreen
import com.pocketagent.app.ui.screens.CustomModuleScreen
import com.pocketagent.app.ui.screens.McpScreen
import com.pocketagent.app.ui.screens.MiniAppScreen
import com.pocketagent.app.ui.screens.ReminderScreen
import com.pocketagent.app.ui.screens.RolesAndNotesScreen
import com.pocketagent.app.ui.screens.TripPlanScreen
import com.pocketagent.app.ui.screens.UsageScreen
import com.pocketagent.app.ui.screens.WorkbenchScreen
import com.pocketagent.app.ui.theme.PocketAgentTheme

class MainActivity : ComponentActivity() {

    private var pendingOAuthUri: android.net.Uri? = null
    private var viewModelRef: MainViewModel? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleOAuthIntent(intent)

        setContent {
            val viewModel: MainViewModel = viewModel()
            viewModelRef = viewModel
            val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()

            PocketAgentTheme(mode = themeMode) {
                val navController = rememberNavController()

                NavHost(
                    navController = navController,
                    startDestination = "chat",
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
                            onOpenWorkbench = { navController.navigate("workbench") },
                            onOpenMcp = { navController.navigate("mcp") },
                            onOpenUsage = { navController.navigate("usage") },
                            onOpenTrip = { navController.navigate("trip") },
                            onOpenModules = { navController.navigate("modules") },
                            onOpenMiniApps = { navController.navigate("mini_apps") },
                        onOpenMiniApp = { appId -> navController.navigate("mini_apps?appId=$appId") },
                            onOpenReminders = { navController.navigate("reminders") }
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
                    composable("workbench") {
                        WorkbenchScreen(
                            viewModel = viewModel,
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
                    composable("trip") {                        TripPlanScreen(
                            viewModel = viewModel,
                            onBack = { navController.popBackStack() },
                            onAskAiToPlan = {
                                navController.popBackStack("chat", inclusive = false)
                            }
                        )
                    }
                    composable("modules") {                        CustomModuleScreen(
                            viewModel = viewModel,
                            onBack = { navController.popBackStack() },
                            onAskAi = { navController.popBackStack("chat", inclusive = false) }
                        )
                    }
                    composable("reminders") {                        ReminderScreen(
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
                            onAskAi = { navController.popBackStack("chat", inclusive = false) },
                            onOpenModules = { navController.navigate("modules") }
                        )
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
        if (data.host != "mcp") return

        val vm = viewModelRef
        if (vm == null) {
            pendingOAuthUri = data
        } else {
            vm.handleMcpOAuthCallback(data)
        }
    }

    override fun onResume() {
        super.onResume()
        val uri = pendingOAuthUri ?: return
        pendingOAuthUri = null
        viewModelRef?.handleMcpOAuthCallback(uri)
    }
}
