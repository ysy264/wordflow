package com.wordflow.ui

import android.content.Context
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.FlashOn
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.QueryStats
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.wordflow.data.SyncManager
import com.wordflow.data.WordDatabase
import com.wordflow.ui.theme.ThemeMode
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    wordCount: Int,
    currentTheme: ThemeMode,
    onThemeChange: (ThemeMode) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            // 用户信息
            Text(
                text = "未登录",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(bottom = 20.dp)
            )

            // 导出设置
            SettingsItem(
                icon = Icons.Outlined.FileUpload,
                title = "导出设置",
                subtitle = "默认格式：txt"
            ) { /* TODO: 导出设置子页面 */ }

            // 悬浮条模式
            val context = LocalContext.current
            val prefs = remember {
                context.getSharedPreferences("wordflow_settings", Context.MODE_PRIVATE)
            }
            var stripMode by remember {
                mutableStateOf(prefs.getString("strip_mode", "quick") ?: "quick")
            }
            val modeLabel = when (stripMode) {
                "quick" -> "快速收录 · 点击直接存入词池"
                "staging" -> "暂存模式 · 点击暂存，拉出批量存入"
                "translate" -> "翻译模式 · 点击弹出释义并存入"
                else -> ""
            }
            SettingsItem(
                icon = Icons.Outlined.FlashOn,
                title = "悬浮条模式",
                subtitle = modeLabel
            ) {
                // 循环切换
                stripMode = when (stripMode) {
                    "quick" -> "translate"
                    "translate" -> "staging"
                    "staging" -> "quick"
                    else -> "quick"
                }
                prefs.edit().putString("strip_mode", stripMode).apply()
            }

            // 主题外观
            SettingsItem(
                icon = Icons.Outlined.DarkMode,
                title = "主题外观",
                subtitle = when (currentTheme) {
                    ThemeMode.LIGHT -> "明亮"
                    ThemeMode.DARK -> "深邃"
                    ThemeMode.MIDNIGHT -> "极夜"
                }
            ) {
                val next = when (currentTheme) {
                    ThemeMode.LIGHT -> ThemeMode.DARK
                    ThemeMode.DARK -> ThemeMode.MIDNIGHT
                    ThemeMode.MIDNIGHT -> ThemeMode.LIGHT
                }
                onThemeChange(next)
            }

            // 云同步（坚果云 WebDAV）
            val syncManager = remember { SyncManager(context) }
            var showSyncConfig by remember { mutableStateOf(false) }

            SettingsItem(
                icon = Icons.Outlined.Cloud,
                title = "☁️ 坚果云同步",
                subtitle = if (syncManager.isConfigured()) "已配置 · 点击管理" else "点击配置"
            ) { showSyncConfig = !showSyncConfig }

            if (showSyncConfig) {
                WebDAVConfigSection(syncManager)
            }

            // 采集统计
            SettingsItem(
                icon = Icons.Outlined.QueryStats,
                title = "采集统计",
                subtitle = "累计 $wordCount 词"
            ) { }

            // 关于
            SettingsItem(
                icon = Icons.Outlined.Info,
                title = "关于",
                subtitle = "v1.0.0"
            ) { /* TODO: 关于页 */ }

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

@Composable
private fun SettingsToggleItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(24.dp),
            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.primary,
                checkedTrackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)
            )
        )
    }
}

@Composable
private fun SettingsItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(24.dp),
            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
            )
        }
    }
}

@Composable
private fun WebDAVConfigSection(syncManager: SyncManager) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var user by remember { mutableStateOf(syncManager.getUser()) }
    var pass by remember { mutableStateOf(syncManager.getPass()) }
    var status by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var statusIsError by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 40.dp, top = 4.dp, bottom = 12.dp)
    ) {
        OutlinedTextField(
            value = user,
            onValueChange = { user = it },
            label = { Text("坚果云账号（邮箱）", style = MaterialTheme.typography.bodySmall) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            modifier = Modifier.fillMaxWidth(),
            textStyle = MaterialTheme.typography.bodyMedium
        )

        Spacer(modifier = Modifier.height(6.dp))

        OutlinedTextField(
            value = pass,
            onValueChange = { pass = it },
            label = { Text("应用密码（非登录密码）", style = MaterialTheme.typography.bodySmall) },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier.fillMaxWidth(),
            textStyle = MaterialTheme.typography.bodyMedium
        )

        Spacer(modifier = Modifier.height(8.dp))

        Row(modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = {
                    if (user.isBlank() || pass.isBlank()) {
                        status = "请填写账号和应用密码"
                        statusIsError = true
                        return@OutlinedButton
                    }
                    syncManager.saveConfig(user.trim(), pass.trim())
                    isLoading = true
                    status = "正在测试连接..."
                    statusIsError = false
                    scope.launch {
                        val ok = syncManager.testConnection()
                        isLoading = false
                        if (ok) {
                            status = "连接成功！"
                            statusIsError = false
                        } else {
                            status = "连接失败，请检查账号和应用密码"
                            statusIsError = true
                        }
                    }
                },
                enabled = !isLoading,
                modifier = Modifier.weight(1f)
            ) {
                Text("测试连接", style = MaterialTheme.typography.bodySmall)
            }

            Spacer(modifier = Modifier.width(8.dp))

            Button(
                onClick = {
                    if (user.isBlank() || pass.isBlank()) {
                        status = "请先配置账号"
                        statusIsError = true
                        return@Button
                    }
                    syncManager.saveConfig(user.trim(), pass.trim())
                    isLoading = true
                    status = "正在同步..."
                    statusIsError = false
                    scope.launch {
                        val db = WordDatabase.getInstance(context)
                        val result = syncManager.sync(db.wordDao())
                        isLoading = false
                        if (result.ok) {
                            status = "同步成功！词池 ${result.wordCount} 词 · ${result.sentenceCount} 句"
                            statusIsError = false
                        } else {
                            status = "同步失败: ${result.error}"
                            statusIsError = true
                        }
                    }
                },
                enabled = !isLoading,
                modifier = Modifier.weight(1f)
            ) {
                Text("立即同步", style = MaterialTheme.typography.bodySmall)
            }
        }

        if (status.isNotEmpty()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = status,
                style = MaterialTheme.typography.bodySmall,
                color = if (statusIsError)
                    MaterialTheme.colorScheme.error
                else
                    MaterialTheme.colorScheme.primary
            )
        }

        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "应用密码在坚果云网页版 → 账户信息 → 安全选项 → 第三方应用管理 中生成",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
        )
    }
}
