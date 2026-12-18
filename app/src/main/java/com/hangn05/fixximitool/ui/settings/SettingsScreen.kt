package com.hangn05.fixximitool.ui.settings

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hangn05.fixximitool.data.hyperos.HyperOsIntentHelper
import com.hangn05.fixximitool.ui.MainUiState
import com.hangn05.fixximitool.ui.MainViewModel
import com.hangn05.fixximitool.ui.theme.GlowingIconBadge
import com.hangn05.fixximitool.ui.theme.LocalFixXimiPalette
import com.hangn05.fixximitool.ui.theme.SwissCard

@Composable
fun SettingsScreen(
    state: MainUiState,
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = LocalFixXimiPalette.current
    val config = state.guardConfig
    var confirmRollback by remember { mutableStateOf(false) }
    var confirmResetKeys by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SwissCard(borderColor = palette.brand.copy(alpha = 0.3f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                GlowingIconBadge(
                    icon = Icons.Default.Settings,
                    gradientColors = listOf(Color(0xFF4F46E5), Color(0xFF7C3AED))
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "Cấu hình Watchdog & Cầu nối 24/7",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            SettingSwitchRow(
                title = "Giữ Foreground Bridge Service 24/7",
                subtitle = "Tự động hồi sinh nếu bị vuốt tắt khỏi đa nhiệm mà không cần khóa ổ khóa.",
                checked = config.foregroundBridgeEnabled,
                onCheckedChange = { viewModel.toggleBridgeService(it) }
            )
            Spacer(modifier = Modifier.height(10.dp))
            SettingSwitchRow(
                title = "Kiểm tra định kỳ (WorkManager)",
                subtitle = "Tự động kiểm tra lại Doze, Bucket và MILLET theo chu kỳ.",
                checked = config.autoWatchdogEnabled,
                onCheckedChange = { enabled ->
                    viewModel.updateGuardConfig { it.copy(autoWatchdogEnabled = enabled) }
                }
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(15, 30, 60).forEach { mins ->
                    FilterChip(
                        selected = config.checkIntervalMinutes == mins,
                        onClick = {
                            viewModel.updateGuardConfig { it.copy(checkIntervalMinutes = mins) }
                        },
                        label = { Text("$mins phút") }
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            SettingSwitchRow(
                title = "Tự phục hồi sau Reboot (Stealth Burst)",
                subtitle = "Khi khởi động lại máy, tự bật tạm Wireless ADB 3-5s trên Wi-Fi để fix lại rồi tắt sạch Debug.",
                checked = config.autoStealthBurstOnReboot,
                onCheckedChange = { enabled ->
                    viewModel.updateGuardConfig { it.copy(autoStealthBurstOnReboot = enabled) }
                }
            )
            Spacer(modifier = Modifier.height(10.dp))
            SettingSwitchRow(
                title = "Banking Foreground Guard",
                subtitle = "Không bao giờ chạy Stealth Burst khi bạn đang mở app Ngân hàng / VNeID.",
                checked = config.bankingForegroundGuardEnabled,
                onCheckedChange = { enabled ->
                    viewModel.updateGuardConfig { it.copy(bankingForegroundGuardEnabled = enabled) }
                }
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = { HyperOsIntentHelper.openUsageAccessSettings(context) },
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 46.dp)
            ) {
                Text(
                    text = "Cấp Usage Access (Banking Guard)",
                    maxLines = 2,
                    textAlign = TextAlign.Center,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        SwissCard(borderColor = palette.success.copy(alpha = 0.3f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                GlowingIconBadge(
                    icon = Icons.Default.Lock,
                    gradientColors = listOf(Color(0xFF059669), Color(0xFF06B6D4))
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "An toàn, Snapshot & Ghép đôi",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = if (state.snapshot != null) {
                    "Đã lưu Snapshot cấu hình gốc. Có thể khôi phục nguyên trạng bất cứ lúc nào."
                } else {
                    "Chưa có Snapshot (sẽ tự chụp ngay khi bạn nhấn 'Bắt đầu thực hiện')."
                },
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = { confirmRollback = true },
                enabled = state.snapshot != null && !state.isBusy,
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 46.dp)
            ) {
                Text(
                    text = "Khôi phục trạng thái gốc (Rollback)",
                    maxLines = 2,
                    textAlign = TextAlign.Center,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = { confirmResetKeys = true },
                enabled = state.liveAudit?.stealthStatus?.isTlsKeyStored == true && !state.isBusy,
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 46.dp)
            ) {
                Text(
                    text = "Xóa chứng chỉ ghép đôi Wireless ADB",
                    maxLines = 2,
                    textAlign = TextAlign.Center,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        SwissCard {
            Text(
                text = "Lưu ý quan trọng trên HyperOS CN ROM",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "• Không nhấn nút 'Tối ưu hóa / Optimize' trong app Bảo mật (Security) của Xiaomi vì nó sẽ tự tắt Developer Options và reset quyền nền.\n" +
                    "• Đừng tắt quyền Tự khởi chạy hoặc Pin 'Không hạn chế' của FixXimi Tool.\n" +
                    "• Nếu bật Stealth Mode trong khi app Ngân hàng/VNeID đang mở sẵn trước đó, hãy vuốt tắt app ngân hàng rồi mở lại.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
        }
    }

    if (confirmRollback) {
        AlertDialog(
            onDismissRequest = { confirmRollback = false },
            title = { Text("Khôi phục cấu hình gốc?") },
            text = { Text("Khôi phục MILLET_NO_RESTRICT_APP và Doze whitelist về đúng thời điểm trước khi chạy FixXimi Tool.") },
            confirmButton = {
                Button(onClick = {
                    confirmRollback = false
                    viewModel.rollbackFromSnapshot()
                }) { Text("Khôi phục") }
            },
            dismissButton = {
                TextButton(onClick = { confirmRollback = false }) { Text("Hủy") }
            }
        )
    }

    if (confirmResetKeys) {
        AlertDialog(
            onDismissRequest = { confirmResetKeys = false },
            title = { Text("Xóa chứng chỉ ghép đôi?") },
            text = { Text("Sau khi xóa, bạn sẽ cần ghép đôi lại mã 6 số nếu muốn dùng ADB.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = palette.danger),
                    onClick = {
                        confirmResetKeys = false
                        viewModel.resetAdbKeys()
                    }
                ) { Text("Xóa") }
            },
            dismissButton = {
                TextButton(onClick = { confirmResetKeys = false }) { Text("Hủy") }
            }
        )
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = LocalFixXimiPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = palette.textPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
