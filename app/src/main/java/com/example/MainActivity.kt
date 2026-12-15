package com.example

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.fragment.app.FragmentActivity
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.FolderSpecial
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.FolderSpecial
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.core.common.CommandCenterViewModel
import com.example.core.design.AiInfinityTheme
import com.example.core.design.CommandCenterBackground
import com.example.core.design.LocalAiInfinityColors
import com.example.core.navigation.Routes
import com.example.core.voice.WelcomeVoiceSpeaker
import com.example.features.advanced.AdvancedSuiteScreen
import com.example.features.agents.AgentsScreen
import com.example.features.aicore.AiCoreScreen
import com.example.features.analyst.DataAnalystScreen
import com.example.features.appbuilder.AppBuilderScreen
import com.example.features.assistant.AssistantScreen
import com.example.features.code.CodeStudioScreen
import com.example.features.documents.DocumentsScreen
import com.example.features.home.AiToolsHubScreen
import com.example.features.home.HomeScreen
import com.example.features.images.ImagesScreen
import com.example.features.learning.LearningScreen
import com.example.features.planner.PlannerVaultScreen
import com.example.features.privacy.PrivacyCenterScreen
import com.example.features.research.ResearchScreen
import com.example.features.security.FaceScanLockScreen
import com.example.features.settings.SettingsScreen
import com.example.features.voice.VoiceScreen
import com.example.features.writer.WriterScreen

private data class TopNavItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

class MainActivity : FragmentActivity() {

    private var welcomeSpeaker: WelcomeVoiceSpeaker? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val speaker = WelcomeVoiceSpeaker(applicationContext)
        welcomeSpeaker = speaker

        setContent {
            val viewModel: CommandCenterViewModel = viewModel()
            val loadedPrefs by viewModel.loadedPreferences.collectAsStateWithLifecycle()
            val prefs by viewModel.preferences.collectAsStateWithLifecycle()
            val isUnlocked by viewModel.isSessionUnlocked.collectAsStateWithLifecycle()
            val isAssistantSpeaking by speaker.isSpeaking.collectAsStateWithLifecycle()

            AiInfinityTheme(
                themeMode = prefs.themeMode,
                fontSizePreference = prefs.fontSize
            ) {
                val activePrefs = loadedPrefs
                val enteredAppShell = activePrefs != null &&
                    activePrefs.isAccessCompleted &&
                    (!activePrefs.faceLockEnabled || isUnlocked)

                val welcomePhrase = if (activePrefs != null && activePrefs.userName.isNotBlank()) {
                    "Welcome to my assistant, ${activePrefs.userName}"
                } else {
                    "Welcome to my assistant"
                }

                LaunchedEffect(enteredAppShell) {
                    if (enteredAppShell && activePrefs.welcomeVoiceEnabled) {
                        speaker.speak(welcomePhrase)
                    }
                }

                when {
                    activePrefs == null -> {
                        CommandCenterBackground { }
                    }
                    !enteredAppShell -> {
                        FaceScanLockScreen(viewModel = viewModel)
                    }
                    else -> {
                        AiInfinityAppShell(
                            viewModel = viewModel,
                            onReplayWelcome = { speaker.speak(welcomePhrase) },
                            onSpeakText = { text -> speaker.speak(text) },
                            onStopSpeaking = { speaker.stop() },
                            onCloseApp = { moveTaskToBack(true) },
                            isAssistantSpeaking = isAssistantSpeaking
                        )
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        welcomeSpeaker?.shutdown()
        welcomeSpeaker = null
        super.onDestroy()
    }
}

@Composable
private fun AiInfinityAppShell(
    viewModel: CommandCenterViewModel,
    onReplayWelcome: () -> Unit,
    onSpeakText: (String) -> Unit,
    onStopSpeaking: () -> Unit,
    onCloseApp: () -> Unit,
    isAssistantSpeaking: Boolean
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: Routes.HOME
    val colors = LocalAiInfinityColors.current

    val topDestinations = listOf(
        TopNavItem(Routes.HOME, "Home", Icons.Filled.Home, Icons.Outlined.Home),
        TopNavItem(Routes.AI_TOOLS, "AI Tools", Icons.Filled.Apps, Icons.Outlined.Apps),
        TopNavItem(Routes.CODE_STUDIO, "Code", Icons.Filled.Code, Icons.Outlined.Code),
        TopNavItem(Routes.PROJECTS, "Projects", Icons.Filled.FolderSpecial, Icons.Outlined.FolderSpecial),
        TopNavItem(Routes.SETTINGS, "Settings", Icons.Filled.Settings, Icons.Outlined.Settings)
    )
    val topRoutesSet = topDestinations.map { it.route }.toSet()
    val isTopDestination = currentRoute in topRoutesSet

    fun navigateTo(route: String) {
        if (route in topRoutesSet) {
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        } else {
            navController.navigate(route) {
                launchSingleTop = true
            }
        }
    }

    CommandCenterBackground {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Row(modifier = Modifier.fillMaxSize()) {
                if (useRail && isTopDestination) {
                    NavigationRail(
                        containerColor = colors.secondaryBg.copy(alpha = 0.94f),
                        header = {
                            FloatingActionButton(
                                onClick = { navigateTo(Routes.AI_CORE) },
                                containerColor = colors.electricViolet,
                                contentColor = colors.primaryBg,
                                modifier = Modifier
                                    .padding(top = 8.dp)
                                    .testTag("rail_ai_core_fab")
                            ) {
                                Icon(Icons.Outlined.Psychology, contentDescription = "AI Core")
                            }
                        },
                        modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing)
                    ) {
                        topDestinations.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label
                                    )
                                },
                                label = { Text(item.label, style = MaterialTheme.typography.labelSmall) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = colors.cyberCyan,
                                    selectedTextColor = colors.cyberCyan,
                                    indicatorColor = colors.cyberCyan.copy(alpha = 0.16f),
                                    unselectedIconColor = colors.mutedText,
                                    unselectedTextColor = colors.mutedText
                                )
                            )
                        }
                    }
                }

                Scaffold(
                    containerColor = Color.Transparent,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    bottomBar = {
                        if (!useRail && isTopDestination) {
                            NavigationBar(
                                containerColor = colors.secondaryBg.copy(alpha = 0.96f),
                                tonalElevation = 0.dp,
                                modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                            ) {
                                topDestinations.forEach { item ->
                                    val selected = currentRoute == item.route
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { navigateTo(item.route) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                                contentDescription = item.label
                                            )
                                        },
                                        label = {
                                            Text(
                                                item.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1
                                            )
                                        },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = colors.cyberCyan,
                                            selectedTextColor = colors.cyberCyan,
                                            indicatorColor = colors.cyberCyan.copy(alpha = 0.16f),
                                            unselectedIconColor = colors.mutedText,
                                            unselectedTextColor = colors.mutedText
                                        ),
                                        modifier = Modifier.testTag("bottom_nav_${item.route}")
                                    )
                                }
                            }
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) { innerPadding ->
                    NavHost(
                        navController = navController,
                        startDestination = Routes.HOME,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .let { m ->
                                if (useRail) m.widthIn(max = 960.dp) else m
                            }
                    ) {
                        composable(Routes.HOME) {
                            HomeScreen(
                                viewModel = viewModel,
                                onNavigate = ::navigateTo,
                                onReplayWelcome = onReplayWelcome,
                                onSpeakText = onSpeakText,
                                onStopSpeaking = onStopSpeaking,
                                onCloseApp = onCloseApp,
                                isAssistantSpeaking = isAssistantSpeaking
                            )
                        }
                        composable(Routes.AI_TOOLS) {
                            AiToolsHubScreen(onNavigate = ::navigateTo)
                        }
                        composable(Routes.AI_CORE) {
                            AiCoreScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                        }
                        composable(Routes.CODE_STUDIO) {
                            CodeStudioScreen(viewModel = viewModel, onBack = null)
                        }
                        composable(Routes.PROJECTS) {
                            PlannerVaultScreen(viewModel = viewModel, onBack = null)
                        }
                        composable(Routes.SETTINGS) {
                            SettingsScreen(
                                viewModel = viewModel,
                                onNavigate = ::navigateTo,
                                onReplayWelcome = onReplayWelcome,
                                onBack = null
                            )
                        }
                        composable(Routes.ASSISTANT) {
                            AssistantScreen(
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() },
                                onNavigate = ::navigateTo,
                                onSpeakText = onSpeakText,
                                onStopSpeaking = onStopSpeaking,
                                onCloseApp = onCloseApp
                            )
                        }
                        composable(Routes.WRITER) {
                            WriterScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                        }
                        composable(Routes.RESEARCH) {
                            ResearchScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                        }
                        composable(Routes.DOCUMENTS) {
                            DocumentsScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                        }
                        composable(Routes.IMAGES) {
                            ImagesScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                        }
                        composable(Routes.VOICE) {
                            VoiceScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                        }
                        composable(Routes.APP_BUILDER) {
                            AppBuilderScreen(
                                viewModel = viewModel,
                                onOpenCodeStudio = { navigateTo(Routes.CODE_STUDIO) },
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable(Routes.DATA_ANALYST) {
                            DataAnalystScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                        }
                        composable(Routes.LEARNING) {
                            LearningScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                        }
                        composable(Routes.AGENTS) {
                            AgentsScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                        }
                        composable(Routes.PRIVACY) {
                            PrivacyCenterScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                        }
                        composable(Routes.ADVANCED_SUITE) {
                            AdvancedSuiteScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                        }
                    }
                }
            }
        }
    }
}
