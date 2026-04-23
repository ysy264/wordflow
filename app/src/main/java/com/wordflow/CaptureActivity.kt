package com.wordflow

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wordflow.data.DictionaryHelper
import com.wordflow.data.Word
import com.wordflow.data.WordDatabase
import com.wordflow.ui.WordViewModel
import com.wordflow.ui.theme.DisabledButton
import com.wordflow.ui.theme.WordFlowTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class CaptureActivity : ComponentActivity() {

    private var dict: DictionaryHelper? = null
    private val captureMode get() = intent.getStringExtra("mode") ?: "process_text"
    private var onClipboardReady: ((String) -> Unit)? = null

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && (captureMode == "clipboard" || captureMode == "silent")) {
            val clip = (getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager).primaryClip
            val text = clip?.getItemAt(0)?.text?.toString()?.trim() ?: ""
            onClipboardReady?.invoke(text)
            onClipboardReady = null
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 静默收录模式
        if (captureMode == "silent") {
            val prefs = getSharedPreferences("wordflow_settings", MODE_PRIVATE)
            // capture_mode: "quick"=快速收录, "staging"=暂存, "translate"=翻译收录
            val stripMode = prefs.getString("strip_mode", "quick") ?: "quick"

            onClipboardReady = { text ->
                if (text.isNotBlank()) {
                    when (stripMode) {
                        "quick" -> {
                            silentSaveToPool(text)
                            finish()
                        }
                        "staging" -> {
                            val broadcast = Intent("com.wordflow.SILENT_CAPTURE")
                            broadcast.setPackage(packageName)
                            broadcast.putExtra("captured_word", text)
                            sendBroadcast(broadcast)
                            finish()
                        }
                        "translate" -> {
                            // 存入词池 + 弹出释义卡片
                            silentSaveToPool(text)
                            showTranslateCard(text)
                            // 不finish，等用户点击关闭
                        }
                        else -> finish()
                    }
                } else {
                    finish()
                }
            }
            setContent { }
            return
        }

        // 暂存列表展开模式
        if (captureMode == "staging") {
            val words = intent.getStringArrayListExtra("words") ?: arrayListOf()
            dict = DictionaryHelper(applicationContext).also { it.open() }
            showStagingUI(words)
            return
        }

        dict = DictionaryHelper(applicationContext).also { it.open() }

        // PROCESS_TEXT模式可以直接读
        val intentText = if (captureMode == "process_text") {
            intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()?.trim() ?: ""
        } else ""

        setContent {
            WordFlowTheme {
                var word by remember { mutableStateOf(intentText) }
                var entry by remember { mutableStateOf<DictionaryHelper.DictEntry?>(null) }
                var isDuplicate by remember { mutableStateOf(false) }
                var isSaved by remember { mutableStateOf(false) }
                val scope = rememberCoroutineScope()
                val dao = remember { WordDatabase.getInstance(applicationContext).wordDao() }

                // 剪贴板模式：等窗口获得焦点后再读取
                if (captureMode == "clipboard" && word.isEmpty()) {
                    onClipboardReady = { clipText ->
                        word = clipText
                    }
                }

                LaunchedEffect(word) {
                    withContext(Dispatchers.IO) {
                        entry = dict?.lookup(word)
                        isDuplicate = dao.findByWord(word.lowercase()) != null
                    }
                }

                // 半透明遮罩
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.4f))
                        .clickable { finish() },
                    contentAlignment = Alignment.Center
                ) {
                    // 浮层卡片
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 32.dp)
                            .clickable(enabled = false) { },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 8.dp
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp)
                        ) {
                            // 单词 + 发音
                            Row(
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = entry?.word ?: word,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "🔊",
                                    fontSize = 18.sp,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable { AudioPlayer.speak(entry?.word ?: word) }
                                        .padding(4.dp)
                                )
                            }

                            // 音标
                            val phonetic = entry?.phonetic ?: ""
                            if (phonetic.isNotBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "/$phonetic/",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                                )
                            }

                            // 释义
                            Spacer(modifier = Modifier.height(12.dp))
                            val translation = entry?.translation ?: "未找到释义"
                            Text(
                                text = translation,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
                            )

                            // 按钮
                            Spacer(modifier = Modifier.height(20.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                OutlinedButton(
                                    onClick = { finish() },
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("取消")
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Button(
                                    onClick = {
                                        scope.launch {
                                            val newWord = Word(
                                                word = (entry?.word ?: word).lowercase(),
                                                phonetic = entry?.phonetic ?: "",
                                                definition = entry?.translation ?: ""
                                            )
                                            withContext(Dispatchers.IO) {
                                                dao.insert(newWord)
                                            }
                                            vibrate()
                                            finish()
                                        }
                                    },
                                    enabled = !isDuplicate,
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        disabledContainerColor = DisabledButton
                                    )
                                ) {
                                    Text(
                                        if (isDuplicate) "已在词池中" else "存入词池"
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun showStagingUI(words: List<String>) {
        setContent {
            WordFlowTheme {
                data class StagingItem(
                    val text: String,
                    val entry: DictionaryHelper.DictEntry? = null
                )

                val stagingList = remember { mutableStateListOf<StagingItem>() }
                val scope = rememberCoroutineScope()
                val dao = remember { WordDatabase.getInstance(applicationContext).wordDao() }

                // 查词典
                LaunchedEffect(Unit) {
                    withContext(Dispatchers.IO) {
                        words.forEach { w ->
                            val e = dict?.lookup(w)
                            stagingList.add(StagingItem(w, e))
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.4f))
                        .clickable { finish() },
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp)
                            .clickable(enabled = false) { },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 8.dp
                    ) {
                        Column(modifier = Modifier.padding(20.dp)) {
                            // 标题
                            Text(
                                text = "暂存词 (${stagingList.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            // 词列表
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(300.dp)
                            ) {
                                items(stagingList.toList()) { item ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = item.entry?.word ?: item.text,
                                                style = MaterialTheme.typography.bodyLarge,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            val def = item.entry?.translation ?: ""
                                            if (def.isNotBlank()) {
                                                Text(
                                                    text = def,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        // 发音按钮
                                        Text(
                                            text = "🔊",
                                            fontSize = 16.sp,
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .clickable { AudioPlayer.speak(item.entry?.word ?: item.text) }
                                                .padding(6.dp)
                                        )
                                        // 删除按钮
                                        Text(
                                            text = "✕",
                                            fontSize = 16.sp,
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .clickable {
                                                    stagingList.remove(item)
                                                    // 同步通知Service删除
                                                    val broadcast = Intent("com.wordflow.REMOVE_STAGING")
                                                    broadcast.setPackage(packageName)
                                                    broadcast.putExtra("remove_word", item.text)
                                                    sendBroadcast(broadcast)
                                                }
                                                .padding(8.dp)
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            // 按钮
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                OutlinedButton(
                                    onClick = { finish() },
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("取消")
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Button(
                                    onClick = {
                                        scope.launch {
                                            withContext(Dispatchers.IO) {
                                                stagingList.forEach { item ->
                                                    val existing = dao.findByWord(
                                                        (item.entry?.word ?: item.text).lowercase()
                                                    )
                                                    if (existing == null) {
                                                        dao.insert(
                                                            Word(
                                                                word = (item.entry?.word ?: item.text).lowercase(),
                                                                phonetic = item.entry?.phonetic ?: "",
                                                                definition = item.entry?.translation ?: ""
                                                            )
                                                        )
                                                    }
                                                }
                                            }
                                            // 通知Service清空暂存
                                            val broadcast = Intent("com.wordflow.CLEAR_STAGING")
                                            broadcast.setPackage(packageName)
                                            sendBroadcast(broadcast)
                                            vibrate()
                                            finish()
                                        }
                                    },
                                    enabled = stagingList.isNotEmpty(),
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        disabledContainerColor = DisabledButton
                                    )
                                ) {
                                    Text("全部存入词池")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun showTranslateCard(text: String) {
        dict = DictionaryHelper(applicationContext).also { it.open() }
        val entry = dict?.lookup(text)

        setContent {
            WordFlowTheme {
                // 半透明遮罩 + 释义卡片
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.4f))
                        .clickable { finish() },
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 32.dp)
                            .clickable(enabled = false) { },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 8.dp
                    ) {
                        Column(modifier = Modifier.padding(24.dp)) {
                            // 单词
                            Text(
                                text = entry?.word ?: text,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            // 音标
                            val phonetic = entry?.phonetic ?: ""
                            if (phonetic.isNotBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "/$phonetic/",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                                )
                            }

                            // 释义
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = entry?.translation ?: "未找到释义",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
                            )

                            // 发音 + 已存入提示
                            Spacer(modifier = Modifier.height(16.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "✓ 已存入词池",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f)
                                )
                                Text(
                                    text = "🔊",
                                    fontSize = 20.sp,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable { AudioPlayer.speak(entry?.word ?: text) }
                                        .padding(8.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    private fun silentSaveToPool(text: String) {
        // 简单校验：只处理纯英文单词（字母、连字符、撇号）
        val cleaned = text.trim()
        if (!cleaned.matches(Regex("^[a-zA-Z][a-zA-Z'\\-]*$"))) return

        val dictHelper = DictionaryHelper(applicationContext)
        dictHelper.open()
        val entry = dictHelper.lookup(cleaned)
        dictHelper.close()

        val dao = WordDatabase.getInstance(applicationContext).wordDao()
        val word = Word(
            word = (entry?.word ?: cleaned).lowercase(),
            phonetic = entry?.phonetic ?: "",
            definition = entry?.translation ?: ""
        )
        kotlinx.coroutines.runBlocking(Dispatchers.IO) {
            val existing = dao.findByWord(word.word)
            if (existing == null) {
                dao.insert(word)
            }
        }

        // 通知条做动画（通过广播）
        val broadcast = Intent("com.wordflow.SAVE_SUCCESS")
        broadcast.setPackage(packageName)
        sendBroadcast(broadcast)
    }

    private fun vibrate() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = getSystemService(VibratorManager::class.java)
            manager.defaultVibrator.vibrate(
                VibrationEffect.createOneShot(30, VibrationEffect.DEFAULT_AMPLITUDE)
            )
        } else {
            @Suppress("DEPRECATION")
            val vibrator = getSystemService(Vibrator::class.java)
            vibrator?.vibrate(
                VibrationEffect.createOneShot(30, VibrationEffect.DEFAULT_AMPLITUDE)
            )
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        dict?.close()
    }
}
