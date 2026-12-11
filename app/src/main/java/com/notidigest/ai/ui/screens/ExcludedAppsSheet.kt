package com.notidigest.ai.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.notidigest.ai.data.apps.InstalledAppInfo
import com.notidigest.ai.data.prefs.SettingsStore
import java.util.Locale

@Composable
fun ExcludedAppsScreen(
    installedApps: List<InstalledAppInfo>,
    initialExcludedPackages: Set<String>,
    loadAppIcon: suspend (String) -> ImageBitmap?,
    onBack: () -> Unit,
    onSave: (Set<String>) -> Unit
) {
    val viLocale = remember { Locale.forLanguageTag("vi-VN") }

    var searchQuery by remember { mutableStateOf("") }
    var selectedExcluded by remember(initialExcludedPackages) {
        mutableStateOf(initialExcludedPackages)
    }

    BackHandler(onBack = onBack)

    val filteredApps = remember(installedApps, searchQuery) {
        val q = searchQuery.trim().lowercase(viLocale)
        if (q.isEmpty()) installedApps
        else installedApps.filter {
            it.appName.lowercase(viLocale).contains(q) ||
                it.packageName.lowercase(Locale.ROOT).contains(q)
        }
    }

    val userExcludedCount = (selectedExcluded - SettingsStore.REQUIRED_EXCLUDED_PACKAGES).size

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Quay lại"
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            Column {
                Text(
                    text = "Danh sách ứng dụng bỏ qua",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Đang bỏ qua $userExcludedCount/${installedApps.size} ứng dụng trên điện thoại",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            placeholder = { Text("Tìm Shopee, TikTok, Game...") },
            leadingIcon = {
                Icon(imageVector = Icons.Rounded.Search, contentDescription = null)
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(imageVector = Icons.Rounded.Close, contentDescription = "Xóa")
                    }
                }
            }
        )

        Spacer(modifier = Modifier.height(8.dp))

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(
                items = filteredApps,
                key = { it.packageName }
            ) { app ->
                val checked = app.packageName in selectedExcluded
                SelectableAppRow(
                    app = app,
                    checked = checked,
                    loadAppIcon = loadAppIcon,
                    onToggle = {
                        selectedExcluded = if (checked) {
                            selectedExcluded - app.packageName
                        } else {
                            selectedExcluded + app.packageName
                        }
                    }
                )
            }
        }

        HorizontalDivider()
        Spacer(modifier = Modifier.height(10.dp))

        Button(
            onClick = { onSave(selectedExcluded) },
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
        ) {
            Text("Lưu danh sách bỏ qua ($userExcludedCount app)", fontWeight = FontWeight.SemiBold)
        }
    }
}
