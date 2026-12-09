package com.hangn05.fixximitool.ui.utilities

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hangn05.fixximitool.ui.theme.AuroraGradientCard
import com.hangn05.fixximitool.ui.theme.GlowingIconBadge
import com.hangn05.fixximitool.ui.theme.LocalFixXimiPalette
import com.hangn05.fixximitool.ui.theme.SwissCard
import com.hangn05.fixximitool.ui.theme.SwissStatusPill

private enum class UtilityPreviewDetail {
    THEME_VIET_HOA,
    SETEDIT_VI_VN,
    ARABIC_FIX
}

@Composable
fun UtilitiesScreen(modifier: Modifier = Modifier) {
    val palette = LocalFixXimiPalette.current
    var detailDialog by remember { mutableStateOf<UtilityPreviewDetail?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        AuroraGradientCard(
            gradientColors = listOf(Color(0xFF7C3AED), Color(0xFFEC4899), Color(0xFFF59E0B))
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Build,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(26.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "Tiện ích HyperOS CN ROM (Đang phát triển)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Khu vực UI được chừa sẵn cho các công cụ bổ sung sau khi test ổn định phần Fix Thông báo.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.9f)
                    )
                }
            }
        }

        // 1. Reserved Card: Cài Theme Việt hóa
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
                    Text(
                        text = "Cài Theme Việt hóa",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                }
                SwissStatusPill(
                    text = "Sắp ra mắt",
                    containerColor = palette.warningContainer,
                    contentColor = palette.onWarningContainer
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Hỗ trợ chọn tệp theme Việt hóa (.mtz) và áp dụng lên HyperOS nội địa mà không cần tài khoản Designer hay Root.",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )

            Spacer(modifier = Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {},
                    enabled = false,
                    shape = CircleShape,
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Chọn file .mtz")
                }
                Button(
                    onClick = {},
                    enabled = false,
                    shape = CircleShape,
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                ) {
                    Text("Áp dụng Theme")
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            TextButton(
                onClick = { detailDialog = UtilityPreviewDetail.THEME_VIET_HOA },
                modifier = Modifier.align(Alignment.End)
            ) {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Xem thiết kế dự kiến")
            }
        }

        // 2. Reserved Card: SetEdit vi-VN (Việt hóa ứng dụng)
        SwissCard(borderColor = palette.brand.copy(alpha = 0.35f)) {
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
                            text = "Việt hóa app (SetEdit vi-VN)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "Settings.System.system_locales -> vi-VN",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.brand
                        )
                    }
                }
                SwissStatusPill(
                    text = "Sắp ra mắt",
                    containerColor = palette.warningContainer,
                    contentColor = palette.onWarningContainer
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Đặt biến hệ thống system_locales thành vi-VN để các ứng dụng (Zalo, Google, app ngân hàng...) tự hiển thị tiếng Việt trên ROM nội địa. Lưu ý: thao tác này cũng là nguyên nhân làm app Thời tiết & Thư viện CN bị nhảy sang tiếng Ả Rập (sẽ sửa ở mục bên dưới).",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )

            Spacer(modifier = Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {},
                    enabled = false,
                    shape = CircleShape,
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                ) {
                    Text("Kiểm tra locale")
                }
                Button(
                    onClick = {},
                    enabled = false,
                    shape = CircleShape,
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                ) {
                    Text("Áp dụng vi-VN")
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            TextButton(
                onClick = { detailDialog = UtilityPreviewDetail.SETEDIT_VI_VN },
                modifier = Modifier.align(Alignment.End)
            ) {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Xem thiết kế dự kiến")
            }
        }

        // 3. Reserved Card: Fix lỗi app bị tiếng Ả Rập (Thời tiết & Thư viện)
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
                    Text(
                        text = "Fix lỗi app bị tiếng Ả Rập",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                }
                SwissStatusPill(
                    text = "Sắp ra mắt",
                    containerColor = palette.warningContainer,
                    contentColor = palette.onWarningContainer
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Sau khi SetEdit chuyển system_locales sang vi-VN, app Thời tiết & Thư viện bản nội địa (dùng thư viện Rust/ICU thiếu tiếng Việt) sẽ bị rơi về tiếng Ả Rập. Công cụ sẽ tự gỡ bản CN lỗi và cài lại bản Global tương thích.",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = palette.border)
            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Thời tiết (Weather)",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "com.miui.weather2 • Gỡ CN & Cài Global",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
                FilledTonalButton(onClick = {}, enabled = false, shape = CircleShape) {
                    Text("Chờ cập nhật")
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Thư viện (Gallery)",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "com.miui.gallery • Gỡ CN & Cài Global",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
                FilledTonalButton(onClick = {}, enabled = false, shape = CircleShape) {
                    Text("Chờ cập nhật")
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            TextButton(
                onClick = { detailDialog = UtilityPreviewDetail.ARABIC_FIX },
                modifier = Modifier.align(Alignment.End)
            ) {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Xem lộ trình xử lý")
            }
        }
    }

    detailDialog?.let { detail ->
        AlertDialog(
            onDismissRequest = { detailDialog = null },
            title = {
                Text(
                    when (detail) {
                        UtilityPreviewDetail.THEME_VIET_HOA -> "Cài Theme Việt hóa (Dự kiến)"
                        UtilityPreviewDetail.SETEDIT_VI_VN -> "Việt hóa app bằng SetEdit vi-VN (Dự kiến)"
                        UtilityPreviewDetail.ARABIC_FIX -> "Fix tiếng Ả Rập Thời tiết & Thư viện (Dự kiến)"
                    }
                )
            },
            text = {
                Text(
                    when (detail) {
                        UtilityPreviewDetail.THEME_VIET_HOA ->
                            "Tính năng này sẽ được phát triển ở bản cập nhật sau:\n\n" +
                                "• Đọc tệp .mtz từ bộ nhớ máy.\n" +
                                "• Dùng Embedded Wireless ADB hỗ trợ import và áp dụng theme Việt hóa lên HyperOS CN ROM.\n" +
                                "• Tự động giữ ổn định khi hệ thống reset theme mặc định."
                        UtilityPreviewDetail.SETEDIT_VI_VN ->
                            "Tính năng này sẽ được phát triển ở bản cập nhật sau:\n\n" +
                                "• Đọc giá trị hiện tại của Settings.System.system_locales.\n" +
                                "• Ghi system_locales = vi-VN trực tiếp qua Local ADB mà không cần cài thêm app SetEdit.\n" +
                                "• Giúp toàn bộ app người dùng hỗ trợ tiếng Việt hiển thị ngôn ngữ Việt chuẩn xác."
                        UtilityPreviewDetail.ARABIC_FIX ->
                            "Tính năng này sẽ được phát triển ở bản cập nhật sau:\n\n" +
                                "• Xử lý lỗi do việc set system_locales = vi-VN khiến Thời tiết (com.miui.weather2) và Thư viện (com.miui.gallery) dùng Rust/ICU bị hiển thị tiếng Ả Rập.\n" +
                                "• Gỡ bản CN lỗi qua Local ADB an toàn (pm uninstall -k --user 0 hoặc gỡ bản cập nhật).\n" +
                                "• Cài đặt APK bản Global tương thích có sẵn gói ngôn ngữ tiếng Việt."
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = { detailDialog = null }) {
                    Text("Đóng")
                }
            }
        )
    }
}
