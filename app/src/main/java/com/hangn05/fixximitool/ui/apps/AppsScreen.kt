package com.hangn05.fixximitool.ui.apps

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hangn05.fixximitool.data.hyperos.HyperOsIntentHelper
import com.hangn05.fixximitool.domain.model.AppInfoItem
import com.hangn05.fixximitool.ui.MainUiState
import com.hangn05.fixximitool.ui.MainViewModel
import com.hangn05.fixximitool.ui.theme.AuroraGradientCard
import com.hangn05.fixximitool.ui.theme.GradientPillButton
import com.hangn05.fixximitool.ui.theme.LocalFixXimiPalette
import com.hangn05.fixximitool.ui.theme.SwissCard
import com.hangn05.fixximitool.ui.theme.SwissStatusPill

private enum class AppFilter(val label: String) {
    ALL("Tất cả"),
    RECOMMENDED("Chat & Bank"),
    GUARDED("Đang bảo vệ"),
    BANKING_GUARD("Ngân hàng / VNeID")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppsScreen(
    state: MainUiState,
    viewModel: MainViewModel,
    cameFromFixPrompt: Boolean,
    onStartFixFromApps: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalFixXimiPalette.current
    var query by remember { mutableStateOf("") }
    var filter by remember {
        mutableStateOf(if (cameFromFixPrompt) AppFilter.RECOMMENDED else AppFilter.ALL)
    }

    val filtered = remember(state.apps, query, filter) {
        state.apps.filter { app ->
            val matchesQuery = query.isBlank() ||
                app.appName.contains(query, ignoreCase = true) ||
                app.packageName.contains(query, ignoreCase = true)
            val matchesFilter = when (filter) {
                AppFilter.ALL -> true
                AppFilter.RECOMMENDED -> app.isCoreGoogleService || app.isRecommendedMessagingOrBank
                AppFilter.GUARDED -> app.isEnabledForGuard
                AppFilter.BANKING_GUARD -> app.isSensitiveBankingApp
            }
            matchesQuery && matchesFilter
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        AnimatedVisibility(visible = cameFromFixPrompt) {
            AuroraGradientCard(
                gradientColors = listOf(Color(0xFF4F46E5), Color(0xFFEC4899)),
                modifier = Modifier.padding(bottom = 12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        tint = Color.White
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Hãy gạt chọn các app cần nhận thông báo (Zalo, Messenger, Gmail...) rồi bấm Bắt đầu thực hiện ở bên dưới.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            placeholder = { Text("Tìm tên app hoặc package...") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppFilter.entries.forEach { f ->
                FilterChip(
                    selected = filter == f,
                    onClick = { filter = f },
                    label = { Text(f.label) }
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            items(filtered, key = { it.packageName }) { app ->
                AppItemCard(
                    app = app,
                    onToggleGuard = { enabled -> viewModel.toggleAppGuard(app.packageName, enabled) },
                    onToggleSensitive = { sensitive ->
                        viewModel.toggleSensitiveApp(app.packageName, sensitive)
                    }
                )
            }
        }

        AnimatedVisibility(visible = state.selectedUserAppCount > 0 && state.isConnectedOrReady) {
            Spacer(modifier = Modifier.height(10.dp))
            GradientPillButton(
                text = "Đã chọn ${state.selectedUserAppCount} app • Bắt đầu thực hiện",
                gradientColors = listOf(Color(0xFF059669), Color(0xFF06B6D4), Color(0xFF3B82F6)),
                trailingIcon = Icons.AutoMirrored.Filled.ArrowForward,
                onClick = onStartFixFromApps
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppItemCard(
    app: AppInfoItem,
    onToggleGuard: (Boolean) -> Unit,
    onToggleSensitive: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val palette = LocalFixXimiPalette.current

    SwissCard(
        containerColor = if (app.isEnabledForGuard && !app.isCoreGoogleService) {
            palette.brandCardSurface
        } else {
            palette.surface
        },
        borderColor = if (app.isEnabledForGuard) palette.brand.copy(alpha = 0.35f) else palette.border
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = app.appName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
                Text(
                    text = app.packageName,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }
            Switch(
                checked = app.isEnabledForGuard,
                enabled = !app.isCoreGoogleService,
                onCheckedChange = onToggleGuard
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SwissStatusPill(
                text = if (app.milletProtected) "MILLET: OK" else "MILLET: Chưa",
                containerColor = if (app.milletProtected) palette.successContainer else palette.surfaceMuted,
                contentColor = if (app.milletProtected) palette.onSuccessContainer else palette.textSecondary
            )
            if (app.isCoreGoogleService) {
                SwissStatusPill(
                    text = "Google Core",
                    containerColor = palette.brandContainer,
                    contentColor = palette.onBrandContainer
                )
            }
            if (app.isSensitiveBankingApp) {
                SwissStatusPill(
                    text = "Banking Guard",
                    containerColor = palette.warningContainer,
                    contentColor = palette.onWarningContainer
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = { HyperOsIntentHelper.openMiuiBatterySaver(context, app.packageName) },
                shape = CircleShape
            ) {
                Text("Pin")
            }
            OutlinedButton(
                onClick = { HyperOsIntentHelper.openAutostartSettings(context, app.packageName) },
                shape = CircleShape
            ) {
                Text("Autostart")
            }
            OutlinedButton(
                onClick = { HyperOsIntentHelper.openAppNotificationSettings(context, app.packageName) },
                shape = CircleShape
            ) {
                Text("Thông báo")
            }
            if (!app.isCoreGoogleService) {
                TextButton(onClick = { onToggleSensitive(!app.isSensitiveBankingApp) }) {
                    Text(if (app.isSensitiveBankingApp) "Bỏ Bank Guard" else "Đánh dấu Bank/VNeID")
                }
            }
        }
    }
}
