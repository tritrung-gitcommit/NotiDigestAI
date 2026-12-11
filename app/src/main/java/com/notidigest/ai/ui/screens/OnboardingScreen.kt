package com.notidigest.ai.ui.screens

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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.notidigest.ai.ui.viewmodel.PermissionStatus

@Composable
fun OnboardingScreen(
    permissionStatus: PermissionStatus,
    onOpenAppInfo: () -> Unit,
    onOpenNotificationAccess: () -> Unit,
    onRequestPostNotifications: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onFinish: () -> Unit,
    onTryWithDemoData: () -> Unit
) {
    Scaffold { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Chào mừng đến với NotiDigest AI",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Đọc toàn bộ thông báo Zalo, Telegram, Messenger kèm mốc giờ chính xác, chấm điểm Highlight ngay trên máy và giữ dữ liệu riêng tư tuyệt đối.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OnboardingStepCard(
                stepNumber = "Bước 1",
                title = "Bật cài đặt bị hạn chế (Android 13/14/15+)",
                description = "Với file APK cài trực tiếp, Android sẽ khóa quyền đọc thông báo. Hãy mở Thông tin ứng dụng → bấm nút 3 chấm (⋮) góc trên phải → chọn \"Cho phép cài đặt bị hạn chế\".",
                icon = Icons.Rounded.Security,
                isCompleted = permissionStatus.notificationAccessGranted,
                primaryActionLabel = "Mở Thông tin ứng dụng",
                onPrimaryAction = onOpenAppInfo
            )

            OnboardingStepCard(
                stepNumber = "Bước 2",
                title = "Cấp quyền đọc & gửi thông báo",
                description = "Bật \"NotiDigest AI\" trong danh sách Quyền truy cập thông báo để ghi nhận tin nhắn theo thời gian thực, và cấp quyền gửi thông báo để nhận bản tin định kỳ.",
                icon = Icons.Rounded.Notifications,
                isCompleted = permissionStatus.notificationAccessGranted && permissionStatus.postNotificationsGranted,
                primaryActionLabel = if (permissionStatus.notificationAccessGranted) {
                    "Đã bật Quyền đọc thông báo"
                } else {
                    "Mở Quyền truy cập thông báo"
                },
                onPrimaryAction = onOpenNotificationAccess,
                secondaryActionLabel = if (!permissionStatus.postNotificationsGranted) {
                    "Cấp quyền gửi thông báo"
                } else null,
                onSecondaryAction = if (!permissionStatus.postNotificationsGranted) {
                    onRequestPostNotifications
                } else null
            )

            OnboardingStepCard(
                stepNumber = "Bước 3",
                title = "Tắt tối ưu pin để chạy nền bền bỉ",
                description = "Chọn chế độ pin \"Không hạn chế (Unrestricted)\" để Samsung, Xiaomi, Oppo không tự động dừng dịch vụ đọc thông báo khi tắt màn hình.",
                icon = Icons.Rounded.BatteryChargingFull,
                isCompleted = permissionStatus.ignoringBatteryOptimizations,
                primaryActionLabel = if (permissionStatus.ignoringBatteryOptimizations) {
                    "Đã bật Không hạn chế pin"
                } else {
                    "Cài đặt pin Không hạn chế"
                },
                onPrimaryAction = onOpenBatterySettings
            )

            Spacer(modifier = Modifier.height(4.dp))

            Button(
                onClick = onFinish,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Text(
                    text = if (permissionStatus.notificationAccessGranted) {
                        "Hoàn tất & Vào ứng dụng"
                    } else {
                        "Vào ứng dụng (cấp quyền sau)"
                    },
                    fontWeight = FontWeight.SemiBold
                )
            }

            TextButton(
                onClick = onTryWithDemoData,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("🧪 Dùng thử ngay với 10 thông báo mẫu tiếng Việt")
            }
        }
    }
}

@Composable
private fun OnboardingStepCard(
    stepNumber: String,
    title: String,
    description: String,
    icon: ImageVector,
    isCompleted: Boolean,
    primaryActionLabel: String,
    onPrimaryAction: () -> Unit,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "$stepNumber · $title",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                if (isCompleted) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Đã hoàn tất",
                        tint = Color(0xFF10B981),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedButton(
                onClick = onPrimaryAction,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(primaryActionLabel)
            }

            if (secondaryActionLabel != null && onSecondaryAction != null) {
                OutlinedButton(
                    onClick = onSecondaryAction,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(secondaryActionLabel)
                }
            }
        }
    }
}
