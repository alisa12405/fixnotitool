package com.hangn05.fixximitool.ui.dashboard

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hangn05.fixximitool.data.hyperos.HyperOsIntentHelper
import com.hangn05.fixximitool.domain.model.AutoCheckAction
import com.hangn05.fixximitool.domain.model.AutoCheckItem
import com.hangn05.fixximitool.domain.model.EmbeddedAdbStatus
import com.hangn05.fixximitool.domain.model.FixPipelineStepStatus
import com.hangn05.fixximitool.ui.MainUiState
import com.hangn05.fixximitool.ui.MainViewModel
import com.hangn05.fixximitool.ui.theme.AuroraGradientCard
import com.hangn05.fixximitool.ui.theme.GlowingIconBadge
import com.hangn05.fixximitool.ui.theme.GradientPillButton
import com.hangn05.fixximitool.ui.theme.LocalFixXimiPalette
import com.hangn05.fixximitool.ui.theme.SwissCard
import com.hangn05.fixximitool.ui.theme.SwissStatusPill
import kotlin.math.roundToInt

@Composable
fun DashboardScreen(
    state: MainUiState,
    viewModel: MainViewModel,
    onNavigateToAppsToPick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = LocalFixXimiPalette.current
    var showManualPairDialog by remember { mutableStateOf(false) }
    var showNoAppConfirmDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Vibrant Aurora Device Summary Banner
        AuroraDeviceHeroCard(
            state = state,
            onRefresh = { viewModel.refreshAll() }
        )

        // GMS Warning (only when disabled/not installed)
        if (!state.environment.isGmsInstalled || !state.environment.isGmsEnabled) {
            SwissCard(
                containerColor = palette.dangerContainer,
                borderColor = palette.danger.copy(alpha = 0.45f)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    GlowingIconBadge(
                        icon = Icons.Default.Warning,
                        gradientColors = listOf(Color(0xFFE11D48), Color(0xFFF97316))
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Google Play Services (GMS) chưa bật",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = palette.onDangerContainer
                        )
                        Text(
                            text = "Hãy bật 'Google Basic Services' trên Xiaomi CN ROM trước khi chạy Fix.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.onDangerContainer
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                FilledTonalButton(
                    onClick = { HyperOsIntentHelper.openGoogleBasicServicesSettings(context) },
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.heightIn(min = 44.dp)
                ) {
                    Text(
                        text = "Mở Google Basic Services",
                        maxLines = 2,
                        textAlign = TextAlign.Center,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // CARD 1: Kết nối thiết bị + Tích hợp nút Tắt Gỡ lỗi USB & Tùy chọn nhà phát triển
        UnifiedConnectionAndStealthCard(
            state = state,
            onConnectWithPin = {
                viewModel.startPinPairingFlow()
                HyperOsIntentHelper.openWirelessDebuggingSettings(context)
            },
            onCancelPinWait = { viewModel.cancelPinWaiting() },
            onOpenManualPair = { showManualPairDialog = true },
            onReconnect = { viewModel.connectExisting() },
            onEnableAndReconnectAdb = { viewModel.enableAndReconnectWirelessAdb() },
            onEnterStealthMode = { viewModel.enterStealthMode() }
        )

        // CARD 2: Thực hiện Fix thông báo tự động + thanh tiến trình
        AutomatedFixPipelineCard(
            state = state,
            onStartFix = {
                if (state.selectedUserAppCount == 0) {
                    showNoAppConfirmDialog = true
                } else {
                    viewModel.runBootstrapAndFixAll()
                }
            },
            onPickApps = onNavigateToAppsToPick
        )

        // CARD 3: Kiểm tra hệ thống tự động (Không cần khóa đa nhiệm)
        AutoVerificationCard(
            checks = state.autoChecks,
            passedCount = state.passedAutoCheckCount,
            onAction = { action ->
                when (action) {
                    AutoCheckAction.OPEN_GOOGLE_BASIC ->
                        HyperOsIntentHelper.openGoogleBasicServicesSettings(context)
                    AutoCheckAction.OPEN_BATTERY_OPTIMIZATION ->
                        HyperOsIntentHelper.requestIgnoreBatteryOptimizations(context, context.packageName)
                    AutoCheckAction.OPEN_AUTOSTART ->
                        HyperOsIntentHelper.openAutostartSettings(context, context.packageName)
                    AutoCheckAction.RUN_FIX ->
                        if (state.selectedUserAppCount == 0) showNoAppConfirmDialog = true
                        else viewModel.runBootstrapAndFixAll()
                    AutoCheckAction.OPEN_NOTI_SETTINGS ->
                        HyperOsIntentHelper.openAppNotificationSettings(context, context.packageName)
                }
            }
        )
    }

    if (showNoAppConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showNoAppConfirmDialog = false },
            icon = {
                GlowingIconBadge(
                    icon = Icons.Default.Info,
                    gradientColors = listOf(Color(0xFFF59E0B), Color(0xFFEC4899))
                )
            },
            title = { Text("Chưa chọn ứng dụng nào") },
            text = {
                Text(
                    "Bạn chưa chọn ứng dụng cụ thể (Zalo, Messenger, Gmail...) trong tab Ứng dụng.\n\n" +
                        "Bạn muốn chuyển sang chọn ứng dụng ngay, hay vẫn thực hiện Fix thông báo chỉ cho Google (GMS) & Cầu nối để thử trước?"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showNoAppConfirmDialog = false
                        onNavigateToAppsToPick()
                    },
                    shape = CircleShape
                ) {
                    Text("Chọn ứng dụng")
                }
            },
            dismissButton = {
                FilledTonalButton(
                    onClick = {
                        showNoAppConfirmDialog = false
                        viewModel.runBootstrapAndFixAll()
                    },
                    shape = CircleShape
                ) {
                    Text("Vẫn thực hiện (Chỉ Google)")
                }
            }
        )
    }

    if (showManualPairDialog) {
        ManualPairDialog(
            initialPort = state.discoveredPairingService?.port?.toString().orEmpty(),
            onDismiss = { showManualPairDialog = false },
            onConfirm = { host, port, code ->
                showManualPairDialog = false
                viewModel.pairManual(host, port, code)
            }
        )
    }

    if (state.showSecuritySettingsGuideDialog) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissSecurityGuideDialog() },
            icon = {
                GlowingIconBadge(
                    icon = Icons.Default.Warning,
                    gradientColors = listOf(Color(0xFFF59E0B), Color(0xFFEF4444))
                )
            },
            title = { Text("Cần bật 'USB debugging (Security settings)'") },
            text = {
                Text(
                    "HyperOS chặn ghi MILLET_NO_RESTRICT_APP nếu thiếu công tắc này.\n\n" +
                        "Vào Tùy chọn nhà phát triển -> mục Gỡ lỗi USB -> bật 'USB debugging (Security settings)' " +
                        "(cần lắp SIM đang hoạt động & đăng nhập Mi Account), sau đó nhấn Bắt đầu thực hiện lại."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.dismissSecurityGuideDialog()
                        HyperOsIntentHelper.openDeveloperOptions(context)
                    },
                    shape = CircleShape
                ) {
                    Text("Mở Tùy chọn nhà phát triển")
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissSecurityGuideDialog() }) {
                    Text("Đóng")
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AuroraDeviceHeroCard(
    state: MainUiState,
    onRefresh: () -> Unit
) {
    val env = state.environment
    val osLabel = env.hyperOsVersion ?: env.miuiVersion ?: "Android ${android.os.Build.VERSION.RELEASE}"
    val regionLabel = if (env.isChinaRom) "CN ROM" else (env.miuiRegion ?: "Standard")

    AuroraGradientCard(
        gradientColors = listOf(
            Color(0xFF4338CA),
            Color(0xFF7C3AED),
            Color(0xFF0EA5E9)
        )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${env.manufacturer} ${env.model}",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "$osLabel • $regionLabel",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.88f)
                )
            }
            Surface(
                color = Color.White.copy(alpha = 0.2f),
                shape = CircleShape
            ) {
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Làm mới",
                        tint = Color.White
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SwissStatusPill(
                text = when (state.adbStatus) {
                    EmbeddedAdbStatus.UNPAIRED -> "Chưa ghép đôi"
                    EmbeddedAdbStatus.PAIRING -> "Đang ghép đôi"
                    EmbeddedAdbStatus.CONNECTED_READY -> "ADB Sẵn sàng"
                    EmbeddedAdbStatus.STEALTH_IDLE -> "Stealth Ready"
                    EmbeddedAdbStatus.STEALTH_BURSTING -> "Đang tự phục hồi"
                    EmbeddedAdbStatus.ERROR_SECURITY_SETTINGS -> "Thiếu Security Debug"
                },
                containerColor = Color.White.copy(alpha = 0.22f),
                contentColor = Color.White
            )
            SwissStatusPill(
                text = "Kiểm tra: ${state.passedAutoCheckCount}/${state.autoChecks.size} đạt",
                containerColor = Color.White.copy(alpha = 0.22f),
                contentColor = Color.White
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UnifiedConnectionAndStealthCard(
    state: MainUiState,
    onConnectWithPin: () -> Unit,
    onCancelPinWait: () -> Unit,
    onOpenManualPair: () -> Unit,
    onReconnect: () -> Unit,
    onEnableAndReconnectAdb: () -> Unit,
    onEnterStealthMode: () -> Unit
) {
    val palette = LocalFixXimiPalette.current
    val isConnectedOrReady = state.isConnectedOrReady
    val stealth = state.liveAudit?.stealthStatus
    val isBankingSafe = stealth?.isBankingSafe == true

    if (!isConnectedOrReady) {
        SwissCard(borderColor = palette.brand.copy(alpha = 0.35f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    GlowingIconBadge(
                        icon = Icons.Default.Share,
                        gradientColors = listOf(Color(0xFF4F46E5), Color(0xFF06B6D4))
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "1. Kết nối thiết bị",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "Wireless ADB tích hợp sẵn",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.brand
                        )
                    }
                }
                SwissStatusPill(
                    text = "Chưa nối",
                    containerColor = palette.brandContainer,
                    contentColor = palette.onBrandContainer
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Nhấn nút dưới để mở Gỡ lỗi không dây -> chọn 'Ghép đôi bằng mã', rồi kéo thanh thông báo để nhập mã PIN 6 số (hoặc nhập tay Port + Mã).",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )

            AnimatedVisibility(visible = state.isWaitingForPin) {
                Surface(
                    color = palette.brandContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = palette.brand
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Đang dò cổng Wireless ADB...",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.onBrandContainer,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = state.discoveredPairingService?.let {
                                    "Đã thấy cổng ${it.host}:${it.port} — Kéo thanh thông báo để nhập mã 6 số!"
                                } ?: "Hãy mở 'Ghép đôi thiết bị bằng mã ghép đôi'",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.onBrandContainer
                            )
                        }
                        IconButton(
                            onClick = onCancelPinWait,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Hủy",
                                tint = palette.onBrandContainer,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            GradientPillButton(
                text = if (state.isWaitingForPin) "Mở lại Gỡ lỗi không dây" else "Kết nối bằng mã PIN",
                gradientColors = listOf(Color(0xFF4F46E5), Color(0xFF7C3AED), Color(0xFFEC4899)),
                enabled = !state.isBusy,
                onClick = onConnectWithPin
            )

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenManualPair,
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp)
                ) {
                    Text(
                        text = "Nhập tay IP/Port",
                        maxLines = 2,
                        textAlign = TextAlign.Center,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (stealth?.isTlsKeyStored == true) {
                    OutlinedButton(
                        onClick = onReconnect,
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp)
                    ) {
                        Text(
                            text = "Kết nối lại",
                            maxLines = 2,
                            textAlign = TextAlign.Center,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    } else {
        // Connected State + Embedded Stealth Control
        SwissCard(
            containerColor = palette.successCardSurface,
            borderColor = palette.success.copy(alpha = 0.55f)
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
                    GlowingIconBadge(
                        icon = Icons.Default.CheckCircle,
                        gradientColors = listOf(Color(0xFF059669), Color(0xFF06B6D4))
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "1. Kết nối thành công",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = palette.onSuccessContainer
                        )
                        Text(
                            text = when (state.adbStatus) {
                                EmbeddedAdbStatus.CONNECTED_READY -> "Local ADB sẵn sàng (UID 2000)"
                                EmbeddedAdbStatus.STEALTH_BURSTING -> "Đang chạy tự phục hồi Stealth Burst..."
                                else -> "Đã lưu chứng chỉ ghép đôi nội bộ"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.onSuccessContainer.copy(alpha = 0.85f)
                        )
                    }
                }
                SwissStatusPill(
                    text = if (isBankingSafe) "An toàn Bank" else "Debug đang bật",
                    containerColor = palette.surface,
                    contentColor = if (isBankingSafe) palette.success else palette.warning
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = palette.success.copy(alpha = 0.25f))
            Spacer(modifier = Modifier.height(10.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SwissStatusPill(
                    text = "DevOptions=${if (stealth?.devOptionsEnabled == true) "1" else "0"}",
                    containerColor = palette.surface,
                    contentColor = palette.textPrimary
                )
                SwissStatusPill(
                    text = "USB_ADB=${if (stealth?.adbEnabled == true) "1" else "0"}",
                    containerColor = palette.surface,
                    contentColor = palette.textPrimary
                )
                SwissStatusPill(
                    text = "WiFi_ADB=${if (stealth?.adbWifiEnabled == true) "1" else "0"}",
                    containerColor = palette.surface,
                    contentColor = palette.textPrimary
                )
                SwissStatusPill(
                    text = "WRITE_SECURE=${if (stealth?.hasWriteSecureSettings == true) "OK" else "CHƯA"}",
                    containerColor = palette.surface,
                    contentColor = if (stealth?.hasWriteSecureSettings == true) palette.success else palette.warning
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            if (isBankingSafe) {
                Surface(
                    color = palette.surface,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            tint = palette.success,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Đã tắt sạch Gỡ lỗi USB & Tùy chọn nhà phát triển. An toàn cho Ngân hàng & VNeID.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.onSuccessContainer,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                if (stealth?.hasWriteSecureSettings == true && stealth.isTlsKeyStored) {
                    Spacer(modifier = Modifier.height(10.dp))
                    GradientPillButton(
                        text = "Bật lại Gỡ lỗi & Kết nối",
                        leadingIcon = Icons.Default.Refresh,
                        gradientColors = listOf(Color(0xFF06B6D4), Color(0xFF4F46E5)),
                        enabled = !state.isBusy,
                        onClick = onEnableAndReconnectAdb
                    )
                }
            } else {
                if (state.adbStatus != EmbeddedAdbStatus.CONNECTED_READY && stealth?.isTlsKeyStored == true) {
                    OutlinedButton(
                        onClick = onReconnect,
                        enabled = !state.isBusy,
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 44.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Tự kết nối lại Local ADB",
                            maxLines = 2,
                            textAlign = TextAlign.Center,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
                GradientPillButton(
                    text = "Tắt sạch Gỡ lỗi -> Nhà phát triển",
                    leadingIcon = Icons.Default.Lock,
                    gradientColors = listOf(Color(0xFF4F46E5), Color(0xFF7C3AED)),
                    enabled = stealth?.hasWriteSecureSettings == true && !state.isBusy,
                    onClick = onEnterStealthMode
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (stealth?.hasWriteSecureSettings != true) {
                        "Nút này sẽ tự mở khóa ngay sau khi chạy bước 'Bắt đầu thực hiện' bên dưới."
                    } else {
                        "Bấm 1 lần để tắt toàn bộ Gỡ lỗi (USB/Wi-Fi/Debug phụ) trước, rồi tự động tắt Tùy chọn nhà phát triển cho Ngân hàng & VNeID."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.onSuccessContainer.copy(alpha = 0.85f)
                )
            }
        }
    }
}

@Composable
private fun AutomatedFixPipelineCard(
    state: MainUiState,
    onStartFix: () -> Unit,
    onPickApps: () -> Unit
) {
    val context = LocalContext.current
    val palette = LocalFixXimiPalette.current
    val pipeline = state.pipelineState
    val animatedProgress by animateFloatAsState(
        targetValue = pipeline.progress,
        label = "fix_progress"
    )
    val selectedCount = state.selectedUserAppCount

    SwissCard(borderColor = palette.accentPink.copy(alpha = 0.35f)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                GlowingIconBadge(
                    icon = Icons.Default.Notifications,
                    gradientColors = listOf(Color(0xFFF59E0B), Color(0xFFEC4899))
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "2. Thực hiện Fix thông báo",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "Google GMS + Cầu nối 24/7 + Apps",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                }
            }
            SwissStatusPill(
                text = if (selectedCount > 0) "Đã chọn $selectedCount app" else "Chưa chọn app",
                containerColor = if (selectedCount > 0) palette.brandContainer else palette.warningContainer,
                contentColor = if (selectedCount > 0) palette.onBrandContainer else palette.onWarningContainer,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onPickApps)
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = if (selectedCount == 0) {
                "Chưa chọn ứng dụng nào. Nhấn 'Bắt đầu thực hiện' để chọn app hoặc thử chạy Fix chỉ cho dịch vụ Google (GMS)."
            } else {
                "Tự động chạy tuần tự: Cấp quyền hệ thống -> Cầu nối 24/7 (chạy nền không cần khóa đa nhiệm) -> Fix Google (GMS/GSF) -> Fix $selectedCount app đã chọn."
            },
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary
        )

        Spacer(modifier = Modifier.height(14.dp))
        GradientPillButton(
            text = when {
                pipeline.isRunning -> "Đang thực hiện tự động..."
                pipeline.completedSuccessfully -> "Chạy lại Fix thông báo"
                else -> "Bắt đầu thực hiện"
            },
            gradientColors = listOf(Color(0xFF059669), Color(0xFF06B6D4), Color(0xFF3B82F6)),
            enabled = state.isConnectedOrReady && !state.isBusy && !pipeline.isRunning,
            trailingIcon = if (!pipeline.isRunning) Icons.AutoMirrored.Filled.ArrowForward else null,
            onClick = onStartFix
        )

        if (!state.isConnectedOrReady) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Hoàn tất Bước 1 (Kết nối thiết bị) để mở khóa nút này.",
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary
            )
        }

        // Animated Gradient Progress Bar + 5 Step List
        AnimatedVisibility(visible = pipeline.steps.isNotEmpty()) {
            Column(modifier = Modifier.padding(top = 14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = pipeline.currentMessage,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (pipeline.errorMessage != null) palette.danger else palette.brand,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    SwissStatusPill(
                        text = "${(animatedProgress * 100).roundToInt()}%",
                        containerColor = palette.brandContainer,
                        contentColor = palette.onBrandContainer
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(CircleShape)
                        .background(palette.surfaceMuted)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(animatedProgress.coerceIn(0f, 1f))
                            .clip(CircleShape)
                            .background(
                                Brush.horizontalGradient(
                                    if (pipeline.errorMessage != null) {
                                        listOf(Color(0xFFE11D48), Color(0xFFF97316))
                                    } else {
                                        listOf(Color(0xFF6366F1), Color(0xFF06B6D4), Color(0xFF10B981))
                                    }
                                )
                            )
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    pipeline.steps.forEach { step ->
                        Row(
                            verticalAlignment = Alignment.Top,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            when (step.status) {
                                FixPipelineStepStatus.PENDING -> Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = palette.border,
                                    modifier = Modifier.size(18.dp)
                                )
                                FixPipelineStepStatus.RUNNING -> CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = palette.brand
                                )
                                FixPipelineStepStatus.SUCCESS -> Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = palette.success,
                                    modifier = Modifier.size(18.dp)
                                )
                                FixPipelineStepStatus.SKIPPED -> Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = palette.accentCyan,
                                    modifier = Modifier.size(18.dp)
                                )
                                FixPipelineStepStatus.WARNING -> Icon(
                                    imageVector = Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = palette.warning,
                                    modifier = Modifier.size(18.dp)
                                )
                                FixPipelineStepStatus.FAILED -> Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = null,
                                    tint = palette.danger,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = step.title,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.textPrimary
                                )
                                if (step.detail.isNotBlank()) {
                                    Text(
                                        text = step.detail,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textSecondary
                                    )
                                }
                            }
                        }
                    }
                }
                AnimatedVisibility(visible = pipeline.completedSuccessfully) {
                    Surface(
                        color = palette.surfaceMuted,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "Đã bật quyền Thông báo & AppOps nền. Trên HyperOS 4 (không Root), công tắc UI Tự khởi chạy bị hệ thống khóa chữ ký — nhấn nút dưới để gạt thêm cho app bạn chọn nếu cần:",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = { HyperOsIntentHelper.openAutostartSettings(context) },
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 42.dp)
                            ) {
                                Text(
                                    text = "Mở nhanh Tự khởi chạy (Autostart)",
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
}

@Composable
private fun AutoVerificationCard(
    checks: List<AutoCheckItem>,
    passedCount: Int,
    onAction: (AutoCheckAction) -> Unit
) {
    val palette = LocalFixXimiPalette.current
    val total = checks.size.coerceAtLeast(1)
    val ratio by animateFloatAsState(
        targetValue = passedCount.toFloat() / total.toFloat(),
        label = "auto_check_ratio"
    )

    SwissCard(borderColor = palette.accentCyan.copy(alpha = 0.35f)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                GlowingIconBadge(
                    icon = Icons.Default.Star,
                    gradientColors = listOf(Color(0xFF06B6D4), Color(0xFF3B82F6))
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "Kiểm tra hệ thống tự động",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "Tự quét trực tiếp • Không cần khóa đa nhiệm",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                }
            }
            SwissStatusPill(
                text = "$passedCount/${checks.size} đạt",
                containerColor = if (passedCount == checks.size) palette.successContainer else palette.brandContainer,
                contentColor = if (passedCount == checks.size) palette.onSuccessContainer else palette.onBrandContainer
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(CircleShape)
                .background(palette.surfaceMuted)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(ratio.coerceIn(0f, 1f))
                    .clip(CircleShape)
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color(0xFF06B6D4), Color(0xFF10B981))
                        )
                    )
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            checks.forEach { item ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (item.isPassed) Icons.Default.CheckCircle else Icons.Default.Warning,
                        contentDescription = null,
                        tint = if (item.isPassed) palette.success else palette.warning,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary
                        )
                        Text(
                            text = item.subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary
                        )
                    }
                    if (!item.isPassed && item.actionLabel != null && item.actionType != null) {
                        Spacer(modifier = Modifier.width(8.dp))
                        FilledTonalButton(
                            onClick = { onAction(item.actionType) },
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.heightIn(min = 36.dp)
                        ) {
                            Text(
                                text = item.actionLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ManualPairDialog(
    initialPort: String,
    onDismiss: () -> Unit,
    onConfirm: (host: String, port: Int, code: String) -> Unit
) {
    var host by remember { mutableStateOf("127.0.0.1") }
    var port by remember(initialPort) { mutableStateOf(initialPort) }
    var code by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ghép đôi Wireless ADB thủ công") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Vào Gỡ lỗi không dây -> Ghép đôi thiết bị bằng mã để lấy Port và Mã 6 số.",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = host,
                    onValueChange = { host = it },
                    label = { Text("IP (mặc định 127.0.0.1 hoặc IP Wi-Fi)") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = port,
                    onValueChange = { port = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Cổng ghép đôi (Port)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
                OutlinedTextField(
                    value = code,
                    onValueChange = { if (it.length <= 6) code = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Mã ghép đôi 6 chữ số") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
            }
        },
        confirmButton = {
            val portInt = port.toIntOrNull()
            Button(
                onClick = { if (portInt != null) onConfirm(host, portInt, code) },
                enabled = host.isNotBlank() && portInt != null && code.length == 6
            ) {
                Text("Ghép đôi")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Hủy") }
        }
    )
}
