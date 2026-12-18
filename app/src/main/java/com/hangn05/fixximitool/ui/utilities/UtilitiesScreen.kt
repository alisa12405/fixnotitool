package com.hangn05.fixximitool.ui.utilities

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hangn05.fixximitool.data.hyperos.HyperOsIntentHelper
import com.hangn05.fixximitool.domain.model.ArabicFixAppTarget
import com.hangn05.fixximitool.domain.model.EmbeddedAdbStatus
import com.hangn05.fixximitool.domain.model.LocalePreset
import com.hangn05.fixximitool.domain.model.MtzSourceType
import com.hangn05.fixximitool.domain.model.MtzThemeMetadata
import com.hangn05.fixximitool.ui.MainUiState
import com.hangn05.fixximitool.ui.MainViewModel
import com.hangn05.fixximitool.ui.theme.AuroraGradientCard
import com.hangn05.fixximitool.ui.theme.GlowingIconBadge
import com.hangn05.fixximitool.ui.theme.GradientPillButton
import com.hangn05.fixximitool.ui.theme.LocalFixXimiPalette
import com.hangn05.fixximitool.ui.theme.SwissCard
import com.hangn05.fixximitool.ui.theme.SwissStatusPill

private data class PendingGlobalApkInstall(
    val target: ArabicFixAppTarget,
    val uri: Uri
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UtilitiesScreen(
    state: MainUiState,
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = LocalFixXimiPalette.current
    val util = state.utilities
    val stealth = state.liveAudit?.stealthStatus
    val isAdbConnected = state.adbStatus == EmbeddedAdbStatus.CONNECTED_READY

    var showRestoreLocaleDialog by remember { mutableStateOf(false) }
    var showMtzGuide by remember { mutableStateOf(false) }
    var showFallbackApkSection by remember { mutableStateOf(false) }
    var pendingApkTarget by remember { mutableStateOf<ArabicFixAppTarget?>(null) }
    var pendingApkInstall by remember { mutableStateOf<PendingGlobalApkInstall?>(null) }
    var uninstallCnBeforeInstall by remember { mutableStateOf(true) }

    val mtzPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.inspectUserMtzTheme(uri)
        }
    }

    val globalApkPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val target = pendingApkTarget
        pendingApkTarget = null
        if (uri != null && target != null) {
            uninstallCnBeforeInstall = true
            pendingApkInstall = PendingGlobalApkInstall(target, uri)
        }
    }

    val openStagedThemeUi: (MtzThemeMetadata) -> Unit = { meta ->
        viewModel.stageMtzTheme(meta) { shareUri ->
            if (shareUri != null) {
                HyperOsIntentHelper.openThemeFileWithManager(context, shareUri)
            } else {
                HyperOsIntentHelper.openThemeManager(context)
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Hero Banner + Live Locale & ADB Status
        AuroraGradientCard(
            gradientColors = listOf(Color(0xFF7C3AED), Color(0xFFEC4899), Color(0xFFF59E0B))
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Build,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Việt hóa, SetEdit & Theme (.mtz)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Tự kiểm tra trạng thái hiện tại và bỏ qua bước đã làm sẵn.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.9f)
                        )
                    }
                }
                Surface(
                    color = Color.White.copy(alpha = 0.2f),
                    shape = CircleShape
                ) {
                    IconButton(
                        onClick = { viewModel.refreshUtilities() },
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Làm mới",
                            tint = Color.White
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val currentLocaleText = util.setEditState.currentSystemLocales ?: "Mặc định ROM"
                SwissStatusPill(
                    text = "Locale: $currentLocaleText",
                    containerColor = Color.White.copy(alpha = 0.22f),
                    contentColor = Color.White
                )
                SwissStatusPill(
                    text = if (isAdbConnected) "ADB Sẵn sàng" else "ADB Đang ngắt",
                    containerColor = Color.White.copy(alpha = 0.22f),
                    contentColor = Color.White
                )
            }
        }

        // Progress Indicator if running an action
        AnimatedVisibility(visible = util.isWorking && !util.workingMessage.isNullOrBlank()) {
            SwissCard(
                containerColor = palette.brandCardSurface,
                borderColor = palette.brand.copy(alpha = 0.4f)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.5.dp,
                        color = palette.brand
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = util.workingMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.onBrandContainer
                    )
                }
            }
        }

        // Quick ADB Reconnect Bar when disconnected or in Stealth Mode
        if (!isAdbConnected) {
            SwissCard(
                containerColor = palette.warningContainer,
                borderColor = palette.warning.copy(alpha = 0.45f)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = null,
                        tint = palette.onWarningContainer,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = if (stealth?.isBankingSafe == true) {
                            "Gỡ lỗi USB đang tắt (Chế độ An toàn Ngân hàng). Bật lại để ghi SetEdit / Fix app / đẩy .mtz:"
                        } else {
                            "Local ADB chưa nối. Kết nối lại để thao tác SetEdit & Fix tiếng Ả Rập:"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.onWarningContainer,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                when {
                    stealth?.hasWriteSecureSettings == true && stealth.isTlsKeyStored -> {
                        GradientPillButton(
                            text = "Bật lại Gỡ lỗi & Kết nối",
                            leadingIcon = Icons.Default.Refresh,
                            gradientColors = listOf(Color(0xFF06B6D4), Color(0xFF4F46E5)),
                            enabled = !state.isBusy && !util.isWorking,
                            onClick = { viewModel.enableAndReconnectWirelessAdb() }
                        )
                    }
                    stealth?.isTlsKeyStored == true -> {
                        OutlinedButton(
                            onClick = { viewModel.connectExisting() },
                            enabled = !state.isBusy && !util.isWorking,
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 44.dp)
                        ) {
                            Text(
                                text = "Kết nối lại Local ADB",
                                maxLines = 2,
                                textAlign = TextAlign.Center,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    else -> {
                        Text(
                            text = "Hãy ghép đôi Wireless ADB tại tab Tổng quan (mục 1) trước.",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.onWarningContainer
                        )
                    }
                }
            }
        }

        // 1. Card: Cài Theme Việt hóa (.mtz)
        SwissCard(borderColor = palette.accentPink.copy(alpha = 0.35f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    GlowingIconBadge(
                        icon = Icons.Default.Star,
                        gradientColors = listOf(Color(0xFFEC4899), Color(0xFF8B5CF6))
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "1. Cài Theme Việt hóa (.mtz)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "Kiểm tra & đẩy vào /sdcard/MIUI/theme/",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary
                        )
                    }
                }
                SwissStatusPill(
                    text = if (util.bundledThemes.isNotEmpty()) {
                        "Có sẵn mặc định"
                    } else {
                        "Sẵn sàng"
                    },
                    containerColor = if (util.bundledThemes.isNotEmpty()) {
                        palette.successContainer
                    } else {
                        palette.brandContainer
                    },
                    contentColor = if (util.bundledThemes.isNotEmpty()) {
                        palette.onSuccessContainer
                    } else {
                        palette.onBrandContainer
                    }
                )
            }

            if (util.bundledThemes.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Theme Việt hóa mặc định (tích hợp sẵn)",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.brand
                )
                Spacer(modifier = Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    util.bundledThemes.forEach { bundled ->
                        MtzPreviewCard(
                            metadata = bundled,
                            enabled = !state.isBusy && !util.isWorking,
                            onPushAndOpen = { openStagedThemeUi(bundled) }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { mtzPickerLauncher.launch(arrayOf("*/*")) },
                    enabled = !state.isBusy && !util.isWorking,
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 46.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (util.bundledThemes.isNotEmpty()) "Chọn .mtz khác" else "Chọn .mtz",
                        maxLines = 2,
                        textAlign = TextAlign.Center,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedButton(
                    onClick = { HyperOsIntentHelper.openThemeManager(context) },
                    enabled = util.isThemeManagerInstalled,
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 46.dp)
                ) {
                    Text(
                        text = if (util.isThemeManagerInstalled) "Mở Chủ đề" else "Thiếu Chủ đề",
                        maxLines = 2,
                        textAlign = TextAlign.Center,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            util.selectedUserTheme?.let { userMeta ->
                Spacer(modifier = Modifier.height(12.dp))
                MtzPreviewCard(
                    metadata = userMeta,
                    enabled = !state.isBusy && !util.isWorking,
                    onPushAndOpen = { openStagedThemeUi(userMeta) }
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
            TextButton(
                onClick = { showMtzGuide = !showMtzGuide },
                modifier = Modifier.align(Alignment.End)
            ) {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (showMtzGuide) "Ẩn hướng dẫn .mtz" else "Hướng dẫn & nhúng sẵn .mtz")
            }
            AnimatedVisibility(visible = showMtzGuide) {
                Surface(
                    color = palette.surfaceMuted,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "• HyperOS 4 CN Theme Manager xác thực giấy phép DRM chữ ký số (.mra) của Xiaomi chứ không kiểm tra tên tác giả (Author), nên không thể vượt qua bước xác thực của hệ thống.\n" +
                            "• Đường chính thống để áp dụng .mtz ngoài: đăng ký tài khoản Xiaomi Designer miễn phí tại designer.xiaomi.com bằng chính Mi Account trên máy, sau đó vào Chủ đề -> Hồ sơ -> Chủ đề -> Nhập file từ /sdcard/MIUI/theme/.\n" +
                            "• Nếu không cần đổi giao diện hệ thống, chỉ cần dùng Mục 2 (SetEdit vi-VN) + Mục 3 (Fix Tiếng Ả Rập) bên dưới là các ứng dụng người dùng đã hiển thị tiếng Việt đầy đủ.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }

        // 2. Card: Việt hóa app (SetEdit vi-VN)
        SwissCard(borderColor = palette.brand.copy(alpha = 0.35f)) {
            val setEdit = util.setEditState
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    GlowingIconBadge(
                        icon = Icons.Default.Settings,
                        gradientColors = listOf(Color(0xFF4F46E5), Color(0xFF06B6D4))
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "2. Việt hóa app (SetEdit vi-VN)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "Settings.System.system_locales",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.brand
                        )
                    }
                }
                SwissStatusPill(
                    text = if (setEdit.isVietnameseActive) "Đã là vi-VN" else "Chưa Việt hóa",
                    containerColor = if (setEdit.isVietnameseActive) palette.successContainer else palette.warningContainer,
                    contentColor = if (setEdit.isVietnameseActive) palette.onSuccessContainer else palette.onWarningContainer
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                color = palette.surfaceMuted,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Giá trị system_locales: ${setEdit.currentSystemLocales ?: "<chưa đặt / mặc định>"}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "Locale hệ thống đang chạy: ${setEdit.deviceEffectiveLocales.ifBlank { "-" }}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                    if (setEdit.hasOriginalSnapshot) {
                        Text(
                            text = "Snapshot gốc đã lưu: ${setEdit.originalSnapshotLocales ?: "<trống / mặc định ROM>"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.success
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Chọn cấu hình ngôn ngữ:",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary
            )
            Spacer(modifier = Modifier.height(4.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                LocalePreset.entries.forEach { preset ->
                    FilterChip(
                        selected = setEdit.selectedPreset == preset,
                        onClick = { viewModel.selectLocalePreset(preset) },
                        label = { Text(preset.label) }
                    )
                }
            }
            Text(
                text = setEdit.selectedPreset.description,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary
            )

            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = { viewModel.refreshUtilities() },
                    enabled = !state.isBusy && !util.isWorking,
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(
                        text = "Kiểm tra",
                        maxLines = 1
                    )
                }
                GradientPillButton(
                    text = if (setEdit.currentSystemLocales.equals(setEdit.selectedPreset.tag, ignoreCase = true)) {
                        "Đã bật ${setEdit.selectedPreset.tag}"
                    } else {
                        "Áp dụng ${setEdit.selectedPreset.tag}"
                    },
                    gradientColors = listOf(Color(0xFF4F46E5), Color(0xFF06B6D4)),
                    enabled = isAdbConnected && !state.isBusy && !util.isWorking,
                    onClick = { viewModel.applyVietnameseLocale() },
                    modifier = Modifier.weight(1f)
                )
            }

            if (setEdit.hasOriginalSnapshot) {
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { showRestoreLocaleDialog = true },
                    enabled = isAdbConnected && !state.isBusy && !util.isWorking,
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 44.dp)
                ) {
                    Text(
                        text = "Khôi phục gốc (${setEdit.originalSnapshotLocales ?: "ROM"})",
                        maxLines = 2,
                        textAlign = TextAlign.Center,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // 3. Card: Fix lỗi app bị tiếng Ả Rập (Thời tiết & Thư viện)
        val allInstalledEn = util.arabicApps.filter { it.isInstalled }.let { installed ->
            installed.isNotEmpty() && installed.all { it.isEnglishForced }
        }
        SwissCard(borderColor = palette.warning.copy(alpha = 0.35f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    GlowingIconBadge(
                        icon = Icons.Default.Build,
                        gradientColors = listOf(Color(0xFFF59E0B), Color(0xFFEF4444))
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "3. Fix lỗi app bị tiếng Ả Rập",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "Thời tiết & Thư viện khi dùng vi-VN",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary
                        )
                    }
                }
                SwissStatusPill(
                    text = if (allInstalledEn) "Đã ép en-US" else "Tầng 1: 1 chạm",
                    containerColor = if (allInstalledEn) palette.successContainer else palette.brandContainer,
                    contentColor = if (allInstalledEn) palette.onSuccessContainer else palette.onBrandContainer
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Tầng 1 (Không cần gỡ app): Ép riêng Thời tiết & Thư viện dùng Tiếng Anh (en-US) để tránh tiếng Ả Rập.\nLưu ý Thời tiết CN: Định vị tự động tại Việt Nam có thể không tải được do máy chủ bản đồ nội địa (nên nhập tên thành phố thủ công hoặc dùng APK Global ở Tầng 2).",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )

            Spacer(modifier = Modifier.height(12.dp))
            GradientPillButton(
                text = if (allInstalledEn) "Đã ép en-US • Kiểm tra" else "Ép Tiếng Anh cả 2 app",
                gradientColors = listOf(Color(0xFFF59E0B), Color(0xFFEC4899)),
                enabled = isAdbConnected && !state.isBusy && !util.isWorking,
                onClick = { viewModel.forceEnglishArabicApps() }
            )

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = palette.border)
            Spacer(modifier = Modifier.height(12.dp))

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                util.arabicApps.forEach { item ->
                    Surface(
                        color = palette.surfaceMuted,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.target.displayName,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.textPrimary
                                    )
                                    Text(
                                        text = "${item.target.packageName}${item.versionName?.let { " • v$it" } ?: ""}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textSecondary
                                    )
                                }
                                SwissStatusPill(
                                    text = when {
                                        !item.isInstalled -> "Chưa cài"
                                        item.isEnglishForced -> item.currentPerAppLocale ?: "en-US"
                                        !item.currentPerAppLocale.isNullOrBlank() -> item.currentPerAppLocale
                                        else -> "Mặc định"
                                    },
                                    containerColor = when {
                                        !item.isInstalled -> palette.dangerContainer
                                        item.isEnglishForced -> palette.successContainer
                                        else -> palette.surface
                                    },
                                    contentColor = when {
                                        !item.isInstalled -> palette.onDangerContainer
                                        item.isEnglishForced -> palette.onSuccessContainer
                                        else -> palette.textSecondary
                                    }
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = item.statusNote,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Button(
                                    onClick = { viewModel.forceEnglishArabicApps(listOf(item.target)) },
                                    enabled = isAdbConnected && item.isInstalled && !state.isBusy && !util.isWorking,
                                    shape = CircleShape
                                ) {
                                    Text(if (item.isEnglishForced) "Đã ép en-US" else "Ép en-US")
                                }
                                if (!item.currentPerAppLocale.isNullOrBlank()) {
                                    OutlinedButton(
                                        onClick = { viewModel.resetArabicAppLocale(item.target) },
                                        enabled = isAdbConnected && item.isInstalled && !state.isBusy && !util.isWorking,
                                        shape = CircleShape
                                    ) {
                                        Text("Mặc định")
                                    }
                                }
                                if (item.isInstalled) {
                                    TextButton(
                                        onClick = {
                                            HyperOsIntentHelper.openAppLocaleSettings(context, item.target.packageName)
                                        }
                                    ) {
                                        Text("Cài đặt app")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            TextButton(
                onClick = { showFallbackApkSection = !showFallbackApkSection },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Tầng 2 (Dự phòng): Nếu vẫn tiếng Ả Rập -> Thay bằng APK Global",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = if (showFallbackApkSection) {
                        Icons.Default.KeyboardArrowUp
                    } else {
                        Icons.Default.KeyboardArrowDown
                    },
                    contentDescription = null
                )
            }

            AnimatedVisibility(visible = showFallbackApkSection) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Nếu Thời tiết / Thư viện bản CN đọc thẳng system_locales từ Rust/ICU và bỏ qua ép en-US, bạn có thể chọn file APK bản Global để cài qua Local ADB (hoặc khôi phục bản CN gốc bất kỳ lúc nào).",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                    util.arabicApps.forEach { item ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = {
                                    pendingApkTarget = item.target
                                    globalApkPickerLauncher.launch(
                                        arrayOf("application/vnd.android.package-archive", "*/*")
                                    )
                                },
                                enabled = isAdbConnected && !state.isBusy && !util.isWorking,
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 44.dp)
                            ) {
                                Text(
                                    text = "APK Global (${item.target.displayName.substringBefore(" (")})",
                                    maxLines = 2,
                                    textAlign = TextAlign.Center,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (!item.isInstalled) {
                                Button(
                                    onClick = { viewModel.restoreOriginalArabicApp(item.target) },
                                    enabled = isAdbConnected && !state.isBusy && !util.isWorking,
                                    shape = CircleShape,
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                    modifier = Modifier.heightIn(min = 44.dp)
                                ) {
                                    Text(
                                        text = "Khôi phục CN",
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. Footer Card: Explicit Stealth Lockdown after all tasks are complete
        if (stealth?.hasWriteSecureSettings == true && !stealth.isBankingSafe) {
            SwissCard(
                containerColor = palette.successCardSurface,
                borderColor = palette.success.copy(alpha = 0.5f)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    GlowingIconBadge(
                        icon = Icons.Default.Lock,
                        gradientColors = listOf(Color(0xFF059669), Color(0xFF4F46E5))
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Hoàn tất tất cả thao tác?",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = palette.onSuccessContainer
                        )
                        Text(
                            text = "Bấm 1 lần để tắt toàn bộ Gỡ lỗi (USB/Wi-Fi/Debug phụ) trước, rồi tự động tắt sạch Tùy chọn nhà phát triển trước khi mở Ngân hàng / VNeID.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.onSuccessContainer.copy(alpha = 0.85f)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                GradientPillButton(
                    text = "Tắt sạch Gỡ lỗi -> Nhà phát triển",
                    leadingIcon = Icons.Default.Lock,
                    gradientColors = listOf(Color(0xFF4F46E5), Color(0xFF059669)),
                    enabled = !state.isBusy && !util.isWorking,
                    onClick = { viewModel.enterStealthMode() }
                )
            }
        }
    }

    if (showRestoreLocaleDialog) {
        val snap = util.setEditState.originalSnapshotLocales
        AlertDialog(
            onDismissRequest = { showRestoreLocaleDialog = false },
            title = { Text("Khôi phục ngôn ngữ gốc?") },
            text = {
                Text(
                    "Thao tác này sẽ đưa Settings.System.system_locales về lại giá trị ban đầu (${snap ?: "mặc định ROM"})."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showRestoreLocaleDialog = false
                        viewModel.restoreOriginalLocale()
                    },
                    shape = CircleShape
                ) {
                    Text("Khôi phục")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRestoreLocaleDialog = false }) {
                    Text("Hủy")
                }
            }
        )
    }

    pendingApkInstall?.let { pending ->
        AlertDialog(
            onDismissRequest = { pendingApkInstall = null },
            title = { Text("Cài APK Global cho ${pending.target.displayName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Ứng dụng đích bắt buộc khớp package: ${pending.target.packageName}.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = uninstallCnBeforeInstall,
                            onCheckedChange = { uninstallCnBeforeInstall = it }
                        )
                        Text(
                            text = "Gỡ bản CN (--user 0, giữ dữ liệu) trước khi cài để tránh lỗi xung đột chữ ký",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val req = pending
                        pendingApkInstall = null
                        viewModel.installGlobalApk(req.target, req.uri, uninstallCnBeforeInstall)
                    },
                    shape = CircleShape
                ) {
                    Text("Bắt đầu cài APK")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingApkInstall = null }) {
                    Text("Hủy")
                }
            }
        )
    }
}

@Composable
private fun MtzPreviewCard(
    metadata: MtzThemeMetadata,
    enabled: Boolean,
    onPushAndOpen: () -> Unit
) {
    val palette = LocalFixXimiPalette.current
    Surface(
        color = if (metadata.isValid) palette.surfaceMuted else palette.dangerContainer,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = metadata.title,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (metadata.isValid) palette.textPrimary else palette.onDangerContainer
                    )
                    Text(
                        text = "${metadata.sanitizedFileName} • ${formatSize(metadata.sizeBytes)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (metadata.isValid) palette.textSecondary else palette.onDangerContainer
                    )
                }
                SwissStatusPill(
                    text = when {
                        !metadata.isValid -> "Không hợp lệ"
                        metadata.isAlreadyStagedOnDevice -> "Đã có trên máy"
                        else -> metadata.uiVersion
                    },
                    containerColor = when {
                        !metadata.isValid -> palette.danger
                        metadata.isAlreadyStagedOnDevice -> palette.successContainer
                        else -> palette.brandContainer
                    },
                    contentColor = when {
                        !metadata.isValid -> Color.White
                        metadata.isAlreadyStagedOnDevice -> palette.onSuccessContainer
                        else -> palette.onBrandContainer
                    }
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Tác giả: ${metadata.author}",
                style = MaterialTheme.typography.labelSmall,
                color = if (metadata.isValid) palette.textSecondary else palette.onDangerContainer
            )
            if (metadata.detectedModules.isNotEmpty()) {
                Text(
                    text = "Module: ${metadata.detectedModules.joinToString(", ")}",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.brand
                )
            }
            metadata.validationMessage?.let { msg ->
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = msg,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (metadata.isValid) palette.warning else palette.onDangerContainer
                )
            }
            if (metadata.isValid) {
                Spacer(modifier = Modifier.height(10.dp))
                if (metadata.sourceType == MtzSourceType.BUNDLED_ASSET) {
                    GradientPillButton(
                        text = if (metadata.isAlreadyStagedOnDevice) {
                            "Đã có sẵn • Mở Chủ đề"
                        } else {
                            "Cài Theme mặc định"
                        },
                        leadingIcon = if (metadata.isAlreadyStagedOnDevice) {
                            Icons.Default.CheckCircle
                        } else {
                            Icons.Default.Star
                        },
                        gradientColors = listOf(Color(0xFFEC4899), Color(0xFF7C3AED)),
                        enabled = enabled,
                        onClick = onPushAndOpen
                    )
                } else {
                    Button(
                        onClick = onPushAndOpen,
                        enabled = enabled,
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 46.dp)
                    ) {
                        if (metadata.isAlreadyStagedOnDevice) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Đã có sẵn • Mở Chủ đề",
                                maxLines = 2,
                                textAlign = TextAlign.Center,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else {
                            Text(
                                text = "Đẩy theme & Mở Chủ đề",
                                maxLines = 2,
                                textAlign = TextAlign.Center,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun formatSize(bytes: Long): String {
    if (bytes <= 0L) return "0 KB"
    val kb = bytes / 1024.0
    return if (kb >= 1024.0) {
        String.format("%.2f MB", kb / 1024.0)
    } else {
        String.format("%.0f KB", kb)
    }
}
