package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.ai.ClassroomAiService
import com.example.data.local.AppDatabase
import com.example.data.local.PickHistoryRepository
import com.example.data.local.RosterRepository
import com.example.data.local.UserPrefsRepository
import com.example.ui.screens.CameraPickerScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.RosterScreen
import com.example.ui.theme.TraBaiAiTheme
import com.example.ui.viewmodel.CameraPickerViewModel
import com.example.ui.viewmodel.HistoryViewModel
import com.example.ui.viewmodel.RosterViewModel

private enum class AppTab(
    val labelRes: Int,
    val activeIcon: ImageVector,
    val inactiveIcon: ImageVector,
    val testTag: String
) {
    CAMERA_AI(R.string.tab_camera_ai, Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome, "tab_camera_ai"),
    ROSTER(R.string.tab_roster, Icons.Rounded.Groups, Icons.Outlined.Groups, "tab_roster"),
    HISTORY(R.string.tab_history, Icons.Rounded.History, Icons.Outlined.History, "tab_history")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent BEFORE Compose UI, ViewModels, or Firebase calls.
        configureAppCheck(this, intent)
        enableEdgeToEdge()

        val db = AppDatabase.getInstance(applicationContext)
        val historyRepo = PickHistoryRepository(db.pickHistoryDao())
        val rosterRepo = RosterRepository(db.studentDao())
        val prefsRepo = UserPrefsRepository(applicationContext)
        val aiService = ClassroomAiService()

        setContent {
            TraBaiAiTheme {
                TraBaiAiRoot(
                    historyRepo = historyRepo,
                    rosterRepo = rosterRepo,
                    prefsRepo = prefsRepo,
                    aiService = aiService
                )
            }
        }
    }
}

@Composable
private fun TraBaiAiRoot(
    historyRepo: PickHistoryRepository,
    rosterRepo: RosterRepository,
    prefsRepo: UserPrefsRepository,
    aiService: ClassroomAiService
) {
    val cameraVm: CameraPickerViewModel = viewModel(
        factory = remember {
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return CameraPickerViewModel(aiService, historyRepo, prefsRepo) as T
                }
            }
        }
    )
    val rosterVm: RosterViewModel = viewModel(
        factory = remember {
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return RosterViewModel(rosterRepo, historyRepo, aiService, prefsRepo) as T
                }
            }
        }
    )
    val historyVm: HistoryViewModel = viewModel(
        factory = remember {
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return HistoryViewModel(historyRepo) as T
                }
            }
        }
    )

    var selectedTab by rememberSaveable { mutableStateOf(AppTab.CAMERA_AI) }

    // Return to primary Camera AI tab when pressing Back on secondary tabs
    BackHandler(enabled = selectedTab != AppTab.CAMERA_AI) {
        selectedTab = AppTab.CAMERA_AI
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 600.dp

        if (isWideScreen) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
            ) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxHeight()
                ) {
                    AppTab.entries.forEach { tab ->
                        val selected = selectedTab == tab
                        NavigationRailItem(
                            selected = selected,
                            onClick = { selectedTab = tab },
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.activeIcon else tab.inactiveIcon,
                                    contentDescription = stringResource(tab.labelRes)
                                )
                            },
                            label = { Text(stringResource(tab.labelRes)) },
                            modifier = Modifier.testTag(tab.testTag)
                        )
                    }
                }
                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    TabContent(
                        selectedTab = selectedTab,
                        cameraVm = cameraVm,
                        rosterVm = rosterVm,
                        historyVm = historyVm,
                        onSelectTab = { selectedTab = it }
                    )
                }
            }
        } else {
            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { selectedTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.activeIcon else tab.inactiveIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    TabContent(
                        selectedTab = selectedTab,
                        cameraVm = cameraVm,
                        rosterVm = rosterVm,
                        historyVm = historyVm,
                        onSelectTab = { selectedTab = it }
                    )
                }
            }
        }
    }
}

@Composable
private fun TabContent(
    selectedTab: AppTab,
    cameraVm: CameraPickerViewModel,
    rosterVm: RosterViewModel,
    historyVm: HistoryViewModel,
    onSelectTab: (AppTab) -> Unit
) {
    when (selectedTab) {
        AppTab.CAMERA_AI -> CameraPickerScreen(
            viewModel = cameraVm,
            onJumpToRoster = { onSelectTab(AppTab.ROSTER) }
        )
        AppTab.ROSTER -> RosterScreen(viewModel = rosterVm)
        AppTab.HISTORY -> HistoryScreen(
            viewModel = historyVm,
            onJumpToCamera = { onSelectTab(AppTab.CAMERA_AI) }
        )
    }
}
