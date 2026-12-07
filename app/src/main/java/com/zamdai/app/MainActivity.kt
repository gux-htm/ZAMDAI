package com.zamdai.app

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.zamdai.app.ui.components.BuddyMood
import com.zamdai.app.ui.components.DoodleBuddyAvatar
import com.zamdai.app.ui.screens.chat.ChatScreen
import com.zamdai.app.ui.screens.gallery.GalleryScreen
import com.zamdai.app.ui.screens.lock.LockScreen
import com.zamdai.app.ui.screens.models.ModelsScreen
import com.zamdai.app.ui.screens.projects.ProjectsScreen
import com.zamdai.app.ui.screens.settings.SettingsScreen
import com.zamdai.app.ui.theme.LocalZamdaiColors
import com.zamdai.app.ui.theme.ZamdaiTheme
import com.zamdai.app.ui.viewmodel.ChatViewModel
import com.zamdai.app.ui.viewmodel.WorkspaceViewModel
import kotlinx.serialization.Serializable

@Serializable data object ChatRoute
@Serializable data object ProjectsRoute
@Serializable data object ModelsRoute
@Serializable data object GalleryRoute
@Serializable data object SettingsRoute

private data class TopLevelDestination(
    val label: String,
    val route: Any,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val TOP_DESTINATIONS = listOf(
    TopLevelDestination("Chat", ChatRoute, Icons.Filled.ChatBubble, Icons.Outlined.ChatBubbleOutline, "nav_chat"),
    TopLevelDestination("Projects", ProjectsRoute, Icons.Filled.Folder, Icons.Outlined.FolderOpen, "nav_projects"),
    TopLevelDestination("Models", ModelsRoute, Icons.Filled.Memory, Icons.Outlined.Memory, "nav_models"),
    TopLevelDestination("Gallery", GalleryRoute, Icons.Filled.PhotoLibrary, Icons.Outlined.PhotoLibrary, "nav_gallery"),
    TopLevelDestination("Settings", SettingsRoute, Icons.Filled.Settings, Icons.Outlined.Settings, "nav_settings"),
)

class MainActivity : FragmentActivity() {

    private lateinit var chatViewModel: ChatViewModel
    private lateinit var workspaceViewModel: WorkspaceViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val container = (application as ZamdaiApplication).container
        chatViewModel = ViewModelProvider(this, ChatViewModel.factory(container))[ChatViewModel::class.java]
        workspaceViewModel = ViewModelProvider(this, WorkspaceViewModel.factory(container))[WorkspaceViewModel::class.java]

        setContent {
            val themeMode by workspaceViewModel.themeMode.collectAsStateWithLifecycle()
            ZamdaiTheme(themeMode = themeMode) {
                ZamdaiRootApp(
                    chatViewModel = chatViewModel,
                    workspaceViewModel = workspaceViewModel,
                )
            }
        }
    }

    override fun onStop() {
        super.onStop()
        if (::workspaceViewModel.isInitialized) {
            workspaceViewModel.lockNowIfEnabled()
        }
    }
}

@Composable
private fun ZamdaiRootApp(
    chatViewModel: ChatViewModel,
    workspaceViewModel: WorkspaceViewModel,
) {
    val isAppLocked by workspaceViewModel.isAppLocked.collectAsStateWithLifecycle()
    val securitySettings by workspaceViewModel.securitySettings.collectAsStateWithLifecycle()
    val toastMessage by workspaceViewModel.toastMessage.collectAsStateWithLifecycle()

    if (isAppLocked) {
        LockScreen(
            biometricEnabled = securitySettings.isBiometricEnabled,
            onVerifyPassphrase = workspaceViewModel::unlockWithPassphrase,
            onBiometricUnlocked = workspaceViewModel::unlockWithBiometricSuccess,
        )
        return
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val snackbarHostState = remember { SnackbarHostState() }
    val extended = LocalZamdaiColors.current

    LaunchedEffect(toastMessage) {
        toastMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            workspaceViewModel.consumeToast()
        }
    }

    fun navigateTopLevel(route: Any) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 680.dp

        Scaffold(
            snackbarHost = {
                SnackbarHost(snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        shape = RoundedCornerShape(16.dp),
                        containerColor = MaterialTheme.colorScheme.onBackground,
                        contentColor = MaterialTheme.colorScheme.background,
                    )
                }
            },
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                if (!useNavRail) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.dp)
                                .background(extended.inkBorder),
                        )
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp,
                        ) {
                            TOP_DESTINATIONS.forEach { dest ->
                                val selected = currentDestination?.hasRoute(dest.route::class) == true
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTopLevel(dest.route) },
                                    icon = {
                                        DoodleNavIcon(
                                            icon = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            label = dest.label,
                                            selected = selected,
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = dest.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.onSurface,
                                        selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                        indicatorColor = Color.Transparent,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    ),
                                    modifier = Modifier.testTag(dest.testTag),
                                )
                            }
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useNavRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        header = {
                            DoodleBuddyAvatar(
                                size = 40.dp,
                                mood = BuddyMood.HAPPY,
                                modifier = Modifier.padding(vertical = 8.dp),
                            )
                        },
                    ) {
                        TOP_DESTINATIONS.forEach { dest ->
                            val selected = currentDestination?.hasRoute(dest.route::class) == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopLevel(dest.route) },
                                icon = {
                                    DoodleNavIcon(
                                        icon = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        label = dest.label,
                                        selected = selected,
                                    )
                                },
                                label = {
                                    Text(
                                        text = dest.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    )
                                },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onSurface,
                                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                    indicatorColor = Color.Transparent,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                                modifier = Modifier.testTag(dest.testTag),
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .width(2.dp)
                            .background(extended.inkBorder),
                    )
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    NavHost(
                        navController = navController,
                        startDestination = ChatRoute,
                    ) {
                        composable<ChatRoute> {
                            ChatScreen(
                                viewModel = chatViewModel,
                                decodeModels = workspaceViewModel::decodeModels,
                                onNavigateToModels = { navigateTopLevel(ModelsRoute) },
                            )
                        }
                        composable<ProjectsRoute> {
                            ProjectsScreen(
                                viewModel = workspaceViewModel,
                                onStartProjectChat = { projectId ->
                                    chatViewModel.startNewChat(projectId = projectId)
                                    navigateTopLevel(ChatRoute)
                                },
                            )
                        }
                        composable<ModelsRoute> {
                            ModelsScreen(
                                viewModel = workspaceViewModel,
                                onOpenChatAfterSelect = { navigateTopLevel(ChatRoute) },
                            )
                        }
                        composable<GalleryRoute> {
                            GalleryScreen(
                                viewModel = workspaceViewModel,
                                onCreateImageInChat = {
                                    chatViewModel.startNewChat()
                                    chatViewModel.toggleImageMode(true)
                                    navigateTopLevel(ChatRoute)
                                },
                            )
                        }
                        composable<SettingsRoute> {
                            SettingsScreen(viewModel = workspaceViewModel)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DoodleNavIcon(
    icon: ImageVector,
    label: String,
    selected: Boolean,
) {
    val extended = LocalZamdaiColors.current
    if (selected) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = extended.accentSoft,
            border = BorderStroke(1.8.dp, extended.inkBorder),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    } else {
        Icon(
            imageVector = icon,
            contentDescription = label,
            modifier = Modifier.size(22.dp),
        )
    }
}
