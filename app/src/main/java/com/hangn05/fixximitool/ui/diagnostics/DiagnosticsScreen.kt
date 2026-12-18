package com.hangn05.fixximitool.ui.diagnostics

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hangn05.fixximitool.domain.model.AuditLogEntry
import com.hangn05.fixximitool.domain.util.MilletListParser
import com.hangn05.fixximitool.ui.MainUiState
import com.hangn05.fixximitool.ui.MainViewModel
import com.hangn05.fixximitool.ui.theme.AuroraGradientCard
import com.hangn05.fixximitool.ui.theme.GlowingIconBadge
import com.hangn05.fixximitool.ui.theme.GradientPillButton
import com.hangn05.fixximitool.ui.theme.LocalFixXimiPalette
import com.hangn05.fixximitool.ui.theme.SwissCard
import com.hangn05.fixximitool.ui.theme.SwissStatusPill
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DiagnosticsScreen(
    state: MainUiState,
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = LocalFixXimiPalette.current
    val audit = state.liveAudit
    val stealth = audit?.stealthStatus
    val diag = state.inAppDiagnostic
    val formatter = SimpleDateFormat("HH:mm:ss • dd/MM", Locale.getDefault())
    var showRawDetails by rememberSaveable { mutableStateOf(false) }

    val milletPackages = MilletListParser.parse(audit?.rawMilletValue)
    val gmsOk = state.environment.isGmsInstalled && state.environment.isGmsEnabled
    val milletOk = audit?.isGmsInMillet == true && audit.isBridgeInMillet
    val stealthSafe = stealth?.isBankingSafe == true
    val bridgeOk = state.bridgeHealth.isForegroundServiceRunning &&
        stealth?.hasWriteSecureSettings == true
    val allCoreHealthy = gmsOk && milletOk && bridgeOk && (diag.fcmServerReachable != false)

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Friendly Aurora Health Hero Card (100% in-app)
        item {
            AuroraGradientCard(
                gradientColors = if (allCoreHealthy) {
                    listOf(Color(0xFF059669), Color(0xFF0D9488), Color(0xFF0284C7))
                } else {
                    listOf(Color(0xFF4F46E5), Color(0xFF7C3AED), Color(0xFFEC4899))
                }
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (allCoreHealthy) Icons.Default.CheckCircle else Icons.Default.Info,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (allCoreHealthy) {
                                "Hệ thống thông báo đang khỏe mạnh"
                            } else {
                                "Chẩn đoán sức khỏe thông báo"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = diag.summaryMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.92f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                FilledTonalButton(
                    onClick = { viewModel.runInAppDiagnostics() },
                    enabled = !diag.isChecking,
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    if (diag.isChecking) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Đang kiểm tra kết nối FCM...",
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            textAlign = TextAlign.Center,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        Icon(Icons.Default.Refresh, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Chạy chẩn đoán ngay",
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            textAlign = TextAlign.Center,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { viewModel.sendTestNotification() },
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 44.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Notifications,
                        contentDescription = null,
                        tint = Color.White
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Gửi thông báo thử nghiệm",
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        textAlign = TextAlign.Center,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // 2. Human-Readable Diagnostic Summary Card
        item {
            SwissCard(borderColor = palette.brand.copy(alpha = 0.3f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    GlowingIconBadge(
                        icon = Icons.Default.Info,
                        gradientColors = listOf(Color(0xFF06B6D4), Color(0xFF4F46E5))
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Kết quả kiểm tra từng hạng mục",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "Hiển thị dễ hiểu theo trạng thái thực tế của máy",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    DiagnosticStatusRow(
                        title = "1. Dịch vụ Google Play (GMS)",
                        detail = if (gmsOk) {
                            "Đã bật và sẵn sàng nhận thông báo đẩy."
                        } else {
                            "Chưa bật Google Basic Services hoặc thiếu GMS."
                        },
                        statusLabel = if (gmsOk) "Hoạt động" else "Chưa bật",
                        isGood = gmsOk,
                        isNeutral = false
                    )
                    HorizontalDivider(color = palette.border)
                    DiagnosticStatusRow(
                        title = "2. Chống đóng băng nền (MILLET)",
                        detail = if (milletOk) {
                            "Đã miễn trừ ${milletPackages.size} ứng dụng (gồm Google & Cầu nối)."
                        } else {
                            "Google hoặc Cầu nối chưa có trong danh sách miễn trừ."
                        },
                        statusLabel = if (milletOk) "Đã bảo vệ" else "Chưa Fix",
                        isGood = milletOk,
                        isNeutral = false
                    )
                    HorizontalDivider(color = palette.border)
                    DiagnosticStatusRow(
                        title = "3. An toàn Ngân hàng / VNeID",
                        detail = if (stealthSafe) {
                            "Đã tắt hoàn toàn Gỡ lỗi USB & Tùy chọn nhà phát triển."
                        } else {
                            "Chế độ Debug vẫn đang bật (cần tắt sau khi Fix)."
                        },
                        statusLabel = if (stealthSafe) "An toàn" else "Đang bật Debug",
                        isGood = stealthSafe,
                        isNeutral = false
                    )
                    HorizontalDivider(color = palette.border)
                    DiagnosticStatusRow(
                        title = "4. Cầu nối 24/7 & Tự phục hồi",
                        detail = if (bridgeOk) {
                            "Dịch vụ nền đang chạy và đã có quyền tự khôi phục sau Reboot."
                        } else {
                            "Cần cấp quyền chạy nền hoặc nhấn 'Bắt đầu thực hiện'."
                        },
                        statusLabel = if (bridgeOk) "Sẵn sàng" else "Chưa đủ",
                        isGood = bridgeOk,
                        isNeutral = false
                    )
                    HorizontalDivider(color = palette.border)
                    DiagnosticStatusRow(
                        title = "5. Kết nối máy chủ Google FCM",
                        detail = when (diag.fcmServerReachable) {
                            true -> "Thông suốt qua ${diag.networkTypeLabel} (độ trễ ${diag.fcmLatencyMs} ms)."
                            false -> "Không chạm được máy chủ FCM cổng 5228 qua ${diag.networkTypeLabel}."
                            null -> "Nhấn 'Chạy chẩn đoán ngay trong app' để đo tốc độ kết nối."
                        },
                        statusLabel = when (diag.fcmServerReachable) {
                            true -> "${diag.fcmLatencyMs} ms"
                            false -> "Mất kết nối"
                            null -> "Chưa đo"
                        },
                        isGood = diag.fcmServerReachable == true,
                        isNeutral = diag.fcmServerReachable == null
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = palette.border)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showRawDetails = !showRawDetails }
                        .padding(top = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Xem thông số kỹ thuật (Dành cho nâng cao)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.brand
                    )
                    Icon(
                        imageVector = if (showRawDetails) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        contentDescription = null,
                        tint = palette.brand
                    )
                }

                AnimatedVisibility(visible = showRawDetails) {
                    Surface(
                        color = palette.surfaceMuted,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                    ) {
                        Text(
                            text = buildString {
                                appendLine("OS: ${state.environment.hyperOsVersion ?: state.environment.miuiVersion ?: "Android ${android.os.Build.VERSION.RELEASE}"} | Region: ${state.environment.miuiRegion ?: "Standard"}")
                                appendLine("Debug Flags: dev=${stealth?.devOptionsEnabled}, adb=${stealth?.adbEnabled}, wifi=${stealth?.adbWifiEnabled}")
                                appendLine("Permissions: WRITE_SECURE=${stealth?.hasWriteSecureSettings}, DUMP=${stealth?.hasDumpPermission}, TLS_KEY=${stealth?.isTlsKeyStored}")
                                appendLine("GMS PID: ${audit?.gmsPid ?: "(chỉ đọc khi Local ADB đang mở)"} | Bucket: ${audit?.gmsStandbyBucket ?: "-"}")
                                append("MILLET_NO_RESTRICT_APP: ${audit?.rawMilletValue ?: "<trống>"}")
                            },
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            color = palette.textSecondary,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
        }

        // 3. Export & Share Log Card
        item {
            SwissCard {
                Text(
                    text = "Xuất báo cáo & Nhật ký hoạt động",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Lưu thành tệp .txt hoặc gửi qua Zalo/Telegram để đối chiếu khi test trên thiết bị thật.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
                Spacer(modifier = Modifier.height(12.dp))
                GradientPillButton(
                    text = "Xuất file Log (.txt)",
                    leadingIcon = Icons.Default.Share,
                    gradientColors = listOf(Color(0xFF4F46E5), Color(0xFF7C3AED)),
                    onClick = {
                        viewModel.exportDiagnosticsLogFile { uri ->
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_STREAM, uri)
                                putExtra(Intent.EXTRA_SUBJECT, "FixXimi Tool Diagnostics Log")
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(
                                Intent.createChooser(shareIntent, "Xuất hoặc chia sẻ file Log")
                            )
                        }
                    }
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { viewModel.copyDiagnosticsReportToClipboard() },
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp)
                    ) {
                        Text(
                            text = "Sao chép nhanh",
                            maxLines = 2,
                            textAlign = TextAlign.Center,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = { viewModel.clearLogs() },
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier.heightIn(min = 44.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Xóa log",
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // 4. Activity Log Timeline Header
        item {
            Text(
                text = "Lịch sử hoạt động (${state.logs.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary
            )
        }

        items(state.logs, key = { it.id }) { log ->
            FriendlyLogCard(log = log, formatter = formatter)
        }
    }
}

@Composable
private fun DiagnosticStatusRow(
    title: String,
    detail: String,
    statusLabel: String,
    isGood: Boolean,
    isNeutral: Boolean
) {
    val palette = LocalFixXimiPalette.current
    val icon = when {
        isNeutral -> Icons.Default.Info
        isGood -> Icons.Default.CheckCircle
        else -> Icons.Default.Warning
    }
    val iconColor = when {
        isNeutral -> palette.brand
        isGood -> palette.success
        else -> palette.warning
    }
    val pillBg = when {
        isNeutral -> palette.brandContainer
        isGood -> palette.successContainer
        else -> palette.warningContainer
    }
    val pillFg = when {
        isNeutral -> palette.onBrandContainer
        isGood -> palette.onSuccessContainer
        else -> palette.onWarningContainer
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconColor,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        SwissStatusPill(
            text = statusLabel,
            containerColor = pillBg,
            contentColor = pillFg
        )
    }
}

@Composable
private fun FriendlyLogCard(
    log: AuditLogEntry,
    formatter: SimpleDateFormat
) {
    val palette = LocalFixXimiPalette.current
    val friendlyTitle = when (log.ruleId) {
        "ADB_PAIR" -> "Ghép đôi Wireless ADB"
        "RULE_SELF_BOOTSTRAP" -> "Cấp quyền hệ thống cho Cầu nối"
        "RULE_MILLET_WHITELIST" -> "Cập nhật danh sách chống đóng băng (MILLET)"
        "RULE_MILLET_FAST_PATH" -> "Tự phục hồi nhanh MILLET"
        "RULE_DOZE_BUCKET_APPOPS" -> "Mở khóa chạy nền: ${log.targetPackage}"
        "RULE_STEALTH_HIDE_DEBUG" -> "Bật An toàn Ngân hàng / VNeID"
        "FCM_SOCKET_PROBE" -> "Kiểm tra kết nối máy chủ Google FCM"
        "ROLLBACK_SNAPSHOT" -> "Khôi phục cấu hình gốc (Rollback)"
        else -> log.ruleId
    }
    val (statusLabel, pillBg, pillFg) = when (log.status) {
        "SUCCESS" -> Triple("Thành công", palette.successContainer, palette.onSuccessContainer)
        "DRIFT_REPAIRED" -> Triple("Đã tự sửa", palette.brandContainer, palette.onBrandContainer)
        "PARTIAL" -> Triple("Một phần", palette.warningContainer, palette.onWarningContainer)
        "PENDING", "SKIPPED" -> Triple("Đang chờ", palette.surfaceMuted, palette.textSecondary)
        else -> Triple("Lỗi", palette.dangerContainer, palette.onDangerContainer)
    }

    SwissCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = formatter.format(Date(log.timestampMillis)),
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary
            )
            SwissStatusPill(
                text = statusLabel,
                containerColor = pillBg,
                contentColor = pillFg
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = friendlyTitle,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            color = palette.textPrimary
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = log.message,
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary
        )
    }
}
