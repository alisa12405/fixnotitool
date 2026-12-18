package com.hangn05.fixximitool.ui.apps

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.hangn05.fixximitool.domain.model.AppInfoItem
import com.hangn05.fixximitool.ui.MainUiState
import com.hangn05.fixximitool.ui.MainViewModel
import com.hangn05.fixximitool.ui.theme.AuroraGradientCard
import com.hangn05.fixximitool.ui.theme.GradientPillButton
import com.hangn05.fixximitool.ui.theme.LocalFixXimiPalette
import com.hangn05.fixximitool.ui.theme.SwissCard
import com.hangn05.fixximitool.ui.theme.SwissStatusPill
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun AppsScreen(
    state: MainUiState,
    viewModel: MainViewModel,
    cameFromFixPrompt: Boolean,
    onStartFixFromApps: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalFixXimiPalette.current
    var showAddMoreDialog by remember { mutableStateOf(false) }

    val displayedApps = remember(state.apps) {
        state.apps.filter { app ->
            !app.isCoreGoogleService && (app.isRecommendedMessagingOrBank || app.isEnabledForGuard)
        }
    }

    val otherApps = remember(state.apps) {
        state.apps.filter { app ->
            !app.isCoreGoogleService && !app.isRecommendedMessagingOrBank && !app.isEnabledForGuard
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
                        text = "Tích chọn các ứng dụng bạn muốn nhận thông báo nhanh (Zalo, Messenger, Gmail...) rồi bấm nút Fix ở dưới.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        // Compact header + "Chọn thêm app" button
        SwissCard(borderColor = palette.brand.copy(alpha = 0.25f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Ứng dụng phổ biến",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "Google Services (GMS/GSF) luôn được bảo vệ tự động",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                SwissStatusPill(
                    text = "${state.selectedUserAppCount} đã chọn",
                    containerColor = if (state.selectedUserAppCount > 0) {
                        palette.brandContainer
                    } else {
                        palette.surfaceMuted
                    },
                    contentColor = if (state.selectedUserAppCount > 0) {
                        palette.onBrandContainer
                    } else {
                        palette.textSecondary
                    }
                )
            }

            if (otherApps.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { showAddMoreDialog = true },
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 42.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Chọn thêm app khác (${otherApps.size})",
                        maxLines = 2,
                        textAlign = TextAlign.Center,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (displayedApps.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "Chưa có ứng dụng phổ biến nào được cài đặt",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary,
                        textAlign = TextAlign.Center
                    )
                    if (otherApps.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = { showAddMoreDialog = true },
                            shape = CircleShape
                        ) {
                            Text("Chọn thêm app từ danh sách")
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                items(displayedApps, key = { it.packageName }) { app ->
                    CompactSelectableAppRow(
                        app = app,
                        onToggle = { viewModel.toggleAppGuard(app.packageName, !app.isEnabledForGuard) }
                    )
                }
            }
        }

        AnimatedVisibility(visible = state.selectedUserAppCount > 0 && state.isConnectedOrReady) {
            Spacer(modifier = Modifier.height(10.dp))
            GradientPillButton(
                text = "Fix ${state.selectedUserAppCount} app đã chọn",
                gradientColors = listOf(Color(0xFF059669), Color(0xFF06B6D4), Color(0xFF3B82F6)),
                trailingIcon = Icons.AutoMirrored.Filled.ArrowForward,
                onClick = onStartFixFromApps
            )
        }
    }

    if (showAddMoreDialog) {
        val initialExtraPackages = remember(showAddMoreDialog) {
            state.apps
                .filter { !it.isCoreGoogleService && !it.isRecommendedMessagingOrBank }
                .map { it.packageName }
                .toSet()
        }
        val extraCandidates = remember(state.apps, initialExtraPackages) {
            state.apps.filter { initialExtraPackages.contains(it.packageName) }
        }
        AddMoreAppsDialog(
            apps = extraCandidates,
            onToggleApp = { pkg, enabled -> viewModel.toggleAppGuard(pkg, enabled) },
            onDismiss = { showAddMoreDialog = false }
        )
    }
}

@Composable
private fun CompactSelectableAppRow(
    app: AppInfoItem,
    onToggle: () -> Unit
) {
    val palette = LocalFixXimiPalette.current
    val context = LocalContext.current
    val appIconBitmap by produceState<ImageBitmap?>(initialValue = null, key1 = app.packageName) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                context.packageManager
                    .getApplicationIcon(app.packageName)
                    .toBitmap(width = 96, height = 96)
                    .asImageBitmap()
            }.getOrNull()
        }
    }

    val selected = app.isEnabledForGuard
    Surface(
        color = if (selected) palette.brandCardSurface else palette.surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) palette.brand.copy(alpha = 0.55f) else palette.border
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onToggle)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val iconBmp = appIconBitmap
            if (iconBmp != null) {
                Image(
                    bitmap = iconBmp,
                    contentDescription = app.appName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.brandContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = app.appName.take(1).uppercase(),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = palette.onBrandContainer
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = app.appName,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (app.milletProtected) {
                    Text(
                        text = "Đã bảo vệ nền & thông báo",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.success
                    )
                }
            }

            Spacer(modifier = Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(if (selected) palette.brand else Color.Transparent)
                    .border(
                        width = if (selected) 0.dp else 1.8.dp,
                        color = if (selected) Color.Transparent else palette.border,
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (selected) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Đã chọn",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AddMoreAppsDialog(
    apps: List<AppInfoItem>,
    onToggleApp: (String, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalFixXimiPalette.current
    var query by remember { mutableStateOf("") }

    val filtered = remember(apps, query) {
        if (query.isBlank()) {
            apps
        } else {
            apps.filter {
                it.appName.contains(query, ignoreCase = true) ||
                    it.packageName.contains(query, ignoreCase = true)
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Chọn thêm ứng dụng",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    placeholder = { Text("Tìm tên app...") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                if (filtered.isEmpty()) {
                    Text(
                        text = "Không tìm thấy ứng dụng phù hợp.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        modifier = Modifier.padding(vertical = 16.dp)
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp)
                    ) {
                        items(filtered, key = { it.packageName }) { app ->
                            CompactSelectableAppRow(
                                app = app,
                                onToggle = { onToggleApp(app.packageName, !app.isEnabledForGuard) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                shape = CircleShape
            ) {
                Text("Xong")
            }
        }
    )
}
