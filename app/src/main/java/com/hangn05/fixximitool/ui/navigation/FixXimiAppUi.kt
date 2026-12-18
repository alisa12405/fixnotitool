package com.hangn05.fixximitool.ui.navigation

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hangn05.fixximitool.R
import com.hangn05.fixximitool.ui.MainViewModel
import com.hangn05.fixximitool.ui.apps.AppsScreen
import com.hangn05.fixximitool.ui.dashboard.DashboardScreen
import com.hangn05.fixximitool.ui.diagnostics.DiagnosticsScreen
import com.hangn05.fixximitool.ui.settings.SettingsScreen
import com.hangn05.fixximitool.ui.theme.LocalFixXimiPalette
import com.hangn05.fixximitool.ui.utilities.UtilitiesScreen
import kotlinx.coroutines.flow.collectLatest

enum class MainTab(val title: String, val icon: ImageVector) {
    DASHBOARD("Tổng quan", Icons.Default.Home),
    APPS("Ứng dụng", Icons.Default.Menu),
    UTILITIES("Tiện ích", Icons.Default.Build),
    DIAGNOSTICS("Chẩn đoán", Icons.Default.Info),
    SETTINGS("Cài đặt", Icons.Default.Settings)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FixXimiAppUi(viewModel: MainViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var currentTab by rememberSaveable { mutableStateOf(MainTab.DASHBOARD) }
    var cameFromFixPrompt by rememberSaveable { mutableStateOf(false) }
    val palette = LocalFixXimiPalette.current

    LaunchedEffect(Unit) {
        viewModel.events.collectLatest { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    Scaffold(
        containerColor = palette.background,
        topBar = {
            Column {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = palette.surface,
                        titleContentColor = palette.textPrimary
                    ),
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.ic_launcher_art),
                                    contentDescription = "FixXimi Tool Icon",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "FixXimi Tool",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = currentTab.title,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.brand,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color(0xFF4F46E5),
                                    Color(0xFF7C3AED),
                                    Color(0xFFEC4899),
                                    Color(0xFF06B6D4)
                                )
                            )
                        )
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            Column {
                HorizontalDivider(color = palette.border, thickness = 1.dp)
                NavigationBar(
                    containerColor = palette.surface,
                    tonalElevation = 0.dp
                ) {
                    MainTab.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = currentTab == tab,
                            onClick = {
                                if (tab != MainTab.APPS) cameFromFixPrompt = false
                                currentTab = tab
                            },
                            icon = { Icon(tab.icon, contentDescription = tab.title) },
                            label = {
                                Text(
                                    text = tab.title,
                                    maxLines = 1,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (currentTab == tab) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = palette.brand,
                                selectedTextColor = palette.brand,
                                indicatorColor = palette.brandContainer,
                                unselectedIconColor = palette.textSecondary,
                                unselectedTextColor = palette.textSecondary
                            )
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        val modifier = Modifier.padding(innerPadding)
        when (currentTab) {
            MainTab.DASHBOARD -> DashboardScreen(
                state = state,
                viewModel = viewModel,
                onNavigateToAppsToPick = {
                    cameFromFixPrompt = true
                    currentTab = MainTab.APPS
                    viewModel.emitMessage("Hãy chọn ít nhất 1 ứng dụng cần nhận thông báo.")
                },
                modifier = modifier
            )
            MainTab.APPS -> AppsScreen(
                state = state,
                viewModel = viewModel,
                cameFromFixPrompt = cameFromFixPrompt,
                onStartFixFromApps = {
                    cameFromFixPrompt = false
                    currentTab = MainTab.DASHBOARD
                    viewModel.runBootstrapAndFixAll()
                },
                modifier = modifier
            )
            MainTab.UTILITIES -> UtilitiesScreen(state = state, viewModel = viewModel, modifier = modifier)
            MainTab.DIAGNOSTICS -> DiagnosticsScreen(state = state, viewModel = viewModel, modifier = modifier)
            MainTab.SETTINGS -> SettingsScreen(state = state, viewModel = viewModel, modifier = modifier)
        }
    }
}
