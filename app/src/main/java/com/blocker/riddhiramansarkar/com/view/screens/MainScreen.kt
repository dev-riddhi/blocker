package com.blocker.riddhiramansarkar.com.view.screens

import android.app.Application
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.blocker.riddhiramansarkar.com.ui.theme.BlockerTheme
import com.blocker.riddhiramansarkar.com.viewmodel.FilterListViewModel
import com.blocker.riddhiramansarkar.com.viewmodel.MainViewModel
import com.blocker.riddhiramansarkar.com.viewmodel.SettingsViewModel
import com.blocker.riddhiramansarkar.com.viewmodel.StatisticsViewModel

enum class Screen(val title: String, val icon: ImageVector) {
    DASHBOARD("Home", Icons.Default.Home),
    STATISTICS("Stats", Icons.Default.BarChart),
    FILTERS("Filters", Icons.Default.FilterList),
    APPS("Apps", Icons.Default.Apps),
    SETTINGS("Settings", Icons.Default.Settings)
}

@Composable
fun MainScreen() {
    val context = LocalContext.current
    val application = context.applicationContext as Application
    val factory = remember(application) {
        ViewModelProvider.AndroidViewModelFactory.getInstance(application)
    }

    val mainViewModel: MainViewModel = viewModel(factory = factory)
    val statisticsViewModel: StatisticsViewModel = viewModel(factory = factory)
    val filterListViewModel: FilterListViewModel = viewModel(factory = factory)
    val settingsViewModel: SettingsViewModel = viewModel(factory = factory)

    val settings by settingsViewModel.userSettings.collectAsState()

    val darkTheme = when (settings.themeMode) {
        "light" -> false
        "dark" -> true
        else -> isSystemInDarkTheme()
    }

    BlockerTheme(
        darkTheme = darkTheme,
        dynamicColor = settings.useDynamicColor
    ) {
        var currentScreen by remember { mutableStateOf(Screen.DASHBOARD) }

        Scaffold(
            containerColor = androidx.compose.material3.MaterialTheme.colorScheme.background,
            bottomBar = {
                NavigationBar(
                    containerColor = androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainerLow,
                    tonalElevation = androidx.compose.ui.unit.Dp(0f)
                ) {
                    Screen.values().forEach { screen ->
                        NavigationBarItem(
                            selected = currentScreen == screen,
                            onClick = { currentScreen = screen },
                            icon = { Icon(imageVector = screen.icon, contentDescription = screen.title) },
                            label = { Text(screen.title) }
                        )
                    }
                }
            },
            modifier = Modifier.fillMaxSize()
        ) { innerPadding ->
            val modifier = Modifier.padding(innerPadding)
            when (currentScreen) {
                Screen.DASHBOARD -> DashboardScreen(viewModel = mainViewModel, modifier = modifier)
                Screen.STATISTICS -> StatisticsScreen(viewModel = statisticsViewModel, modifier = modifier)
                Screen.FILTERS -> FiltersScreen(viewModel = filterListViewModel, modifier = modifier)
                Screen.APPS -> AppsScreen(viewModel = settingsViewModel, modifier = modifier)
                Screen.SETTINGS -> SettingsScreen(viewModel = settingsViewModel, modifier = modifier)
            }
        }
    }
}
