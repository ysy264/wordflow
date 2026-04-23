package com.wordflow

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.wordflow.data.SyncManager
import com.wordflow.data.Word
import com.wordflow.data.WordDatabase
import com.wordflow.export.ExportManager
import com.wordflow.ui.ExportGuideSheet
import com.wordflow.ui.ExportSheet
import com.wordflow.ui.ExportTarget
import com.wordflow.ui.SettingsSheet
import com.wordflow.ui.WordPoolScreen
import com.wordflow.ui.WordViewModel
import com.wordflow.ui.theme.ThemeMode
import com.wordflow.ui.theme.WordFlowTheme
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {

    private lateinit var exportManager: ExportManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        exportManager = ExportManager(this)

        setContent {
            val wordViewModel: WordViewModel = viewModel()
            var showSettings by remember { mutableStateOf(false) }
            var showExport by remember { mutableStateOf(false) }
            var pendingExportWords by remember { mutableStateOf<List<Word>>(emptyList()) }
            var themeMode by remember { mutableStateOf(ThemeMode.LIGHT) }
            val wordCount by wordViewModel.wordCount.collectAsState()

            // 导出引导面板状态
            var showGuide by remember { mutableStateOf(false) }
            var guideTarget by remember { mutableStateOf<ExportTarget?>(null) }
            var guideFilePath by remember { mutableStateOf("") }

            // 自动同步状态
            var syncBannerText by remember { mutableStateOf<String?>(null) }
            var syncBannerType by remember { mutableStateOf("loading") } // loading, success, error, warn
            val syncManager = remember { SyncManager(this@MainActivity) }

            // 打开 App 时自动同步
            LaunchedEffect(Unit) {
                if (!syncManager.isConfigured()) {
                    syncBannerText = "☁️ 未配置云同步，数据仅保存在本地 →"
                    syncBannerType = "warn"
                } else {
                    syncBannerText = "☁️ 正在同步..."
                    syncBannerType = "loading"
                    val db = WordDatabase.getInstance(this@MainActivity)
                    val result = syncManager.sync(db.wordDao())
                    if (result.ok) {
                        syncBannerText = "☁️ 已同步 · ${result.wordCount} 词 · ${result.sentenceCount} 句"
                        syncBannerType = "success"
                        delay(3000)
                        syncBannerText = null
                    } else {
                        syncBannerText = "☁️ 同步失败: ${result.error}"
                        syncBannerType = "error"
                    }
                }
            }

            WordFlowTheme(themeMode = themeMode) {
                Box {
                    WordPoolScreen(
                        viewModel = wordViewModel,
                        onAvatarClick = { showSettings = true },
                        onExport = { words ->
                            pendingExportWords = words
                            showExport = true
                        },
                        onSpeak = { word -> speak(word) }
                    )

                    // 同步提醒条
                    AnimatedVisibility(
                        visible = syncBannerText != null,
                        enter = slideInVertically() + fadeIn(),
                        exit = slideOutVertically() + fadeOut(),
                        modifier = Modifier.align(Alignment.TopCenter)
                    ) {
                        val bgColor = when (syncBannerType) {
                            "success" -> Color(0xFFE8F8EF)
                            "error" -> Color(0xFFFEF0F0)
                            "warn" -> Color(0xFFFEF8E8)
                            else -> Color(0xFFF0F4FF)
                        }
                        val textColor = when (syncBannerType) {
                            "success" -> Color(0xFF27AE60)
                            "error" -> Color(0xFFE74C3C)
                            "warn" -> Color(0xFFE67E22)
                            else -> Color(0xFF4A90D9)
                        }
                        Text(
                            text = syncBannerText ?: "",
                            fontSize = 13.sp,
                            color = textColor,
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(bgColor)
                                .let { mod ->
                                    if (syncBannerType == "warn") {
                                        mod.clickable {
                                            showSettings = true
                                            syncBannerText = null
                                        }
                                    } else mod
                                }
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                }

                if (showSettings) {
                    SettingsSheet(
                        wordCount = wordCount,
                        currentTheme = themeMode,
                        onThemeChange = { themeMode = it },
                        onDismiss = { showSettings = false }
                    )
                }

                if (showExport) {
                    ExportSheet(
                        wordCount = pendingExportWords.size,
                        onSelect = { target ->
                            showExport = false
                            val path = doExport(target, pendingExportWords, wordViewModel)
                            if (path != null) {
                                guideTarget = target
                                guideFilePath = path
                                showGuide = true
                            }
                        },
                        onDismiss = { showExport = false }
                    )
                }

                if (showGuide && guideTarget != null) {
                    ExportGuideSheet(
                        target = guideTarget!!,
                        filePath = guideFilePath,
                        onOpenUrl = { url ->
                            showGuide = false
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                            startActivity(intent)
                        },
                        onShareFile = {
                            shareFile(guideFilePath)
                        },
                        onDismiss = { showGuide = false }
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        startFloatingService()
    }

    private fun startFloatingService() {
        if (!Settings.canDrawOverlays(this)) {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            startActivity(intent)
            return
        }
        val intent = Intent(this, FloatingService::class.java)
        startForegroundService(intent)
    }

    private fun doExport(target: ExportTarget, words: List<Word>, viewModel: WordViewModel): String? {
        if (words.isEmpty()) return null

        // 检查存储权限（Android 9 及以下需要）
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE)
                != PackageManager.PERMISSION_GRANTED
            ) {
                ActivityCompat.requestPermissions(
                    this,
                    arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE),
                    100
                )
                Toast.makeText(this, "请授予存储权限后重试", Toast.LENGTH_SHORT).show()
                return null
            }
        }

        val path = try {
            when (target) {
                ExportTarget.BUBEI -> exportManager.exportBuBei(words)
                ExportTarget.MOMO -> exportManager.exportMomo(words)
                ExportTarget.ANKI -> exportManager.exportAnki(words)
                ExportTarget.QUIZLET -> exportManager.exportQuizlet(words)
                ExportTarget.EUDIC -> exportManager.exportEudic(words)
                ExportTarget.SHANBAY -> exportManager.exportShanbay(words)
                ExportTarget.TXT -> exportManager.exportTxt(words)
                ExportTarget.CSV -> exportManager.exportCsv(words)
            }
        } catch (e: Exception) {
            Toast.makeText(this, "导出失败: ${e.message}", Toast.LENGTH_SHORT).show()
            return null
        }

        viewModel.markExported(words.map { it.id })
        return path
    }

    private fun shareFile(filePath: String) {
        val file = java.io.File(filePath)
        if (!file.exists()) return
        val uri = androidx.core.content.FileProvider.getUriForFile(
            this, "${packageName}.fileprovider", file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = if (filePath.endsWith(".csv")) "text/csv" else "text/plain"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(Intent.createChooser(intent, "分享文件"))
    }

    private fun speak(word: String) {
        AudioPlayer.speak(word)
    }

    override fun onDestroy() {
        AudioPlayer.release()
        super.onDestroy()
    }
}
