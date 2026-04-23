package com.wordflow.ui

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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class ExportTarget(
    val icon: String,
    val label: String,
    val subtitle: String,
    val minWords: Int = 0,
    val guide: String = "",
    val guideUrl: String = ""
) {
    BUBEI(
        "📗", "不背单词",
        "每行一词，上传至 bbdc.cn 自定义词书",
        minWords = 20,
        guide = "1. 打开浏览器访问 bbdc.cn\n2. 登录不背单词账号\n3. 点击「导入词书」\n4. 上传刚才导出的文件",
        guideUrl = "https://bbdc.cn"
    ),
    MOMO(
        "📘", "墨墨背单词",
        "导出含释义词表（单词##释义），在墨墨中导入",
        guide = "1. 打开墨墨背单词\n2. 我的 → 自定义词书 → 导入\n3. 选择刚才导出的文件"
    ),
    ANKI(
        "📙", "Anki",
        "Tab 分隔，含音标和释义，可直接导入",
        guide = "1. 打开 Anki（桌面版或手机版）\n2. 文件 → 导入\n3. 选择文件，分隔符选 Tab\n4. 字段对应：正面=单词，背面=释义"
    ),
    QUIZLET(
        "📕", "Quizlet",
        "Tab 分隔词表，粘贴或导入到学习集",
        guide = "1. 打开 quizlet.com 或 Quizlet App\n2. 创建学习集 → 导入\n3. 粘贴文件内容或上传文件\n4. 分隔符选 Tab",
        guideUrl = "https://quizlet.com/create-set"
    ),
    EUDIC(
        "📓", "欧路词典",
        "导入到欧路生词本",
        guide = "1. 打开欧路词典\n2. 生词本 → 导入\n3. 选择刚才导出的文件"
    ),
    SHANBAY(
        "📒", "扇贝单词",
        "每行一词，在 shanbay.com 导入自定义词书",
        guide = "1. 打开浏览器访问 shanbay.com\n2. 登录 → 词库 → 自定义词书\n3. 上传文件",
        guideUrl = "https://www.shanbay.com"
    ),
    TXT(
        "📄", "通用 TXT",
        "每行一个单词，兼容大多数应用",
        guide = "文件已保存，可在文件管理器中找到"
    ),
    CSV(
        "📊", "通用 CSV",
        "含音标和释义，可用 Excel 打开",
        guide = "文件已保存，可用 Excel 或 WPS 打开"
    )
}

// ====== 选择导出目标的面板 ======

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportSheet(
    wordCount: Int,
    onSelect: (ExportTarget) -> Unit,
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
            Text(
                text = "导出到…",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(bottom = 4.dp)
            )
            Text(
                text = "当前 $wordCount 个词",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                modifier = Modifier.padding(bottom = 16.dp)
            )

            ExportTarget.entries.forEach { target ->
                val enabled = wordCount >= target.minWords
                ExportItem(
                    target = target,
                    enabled = enabled,
                    wordCount = wordCount,
                    onClick = { if (enabled) onSelect(target) }
                )
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ExportItem(
    target: ExportTarget,
    enabled: Boolean,
    wordCount: Int,
    onClick: () -> Unit
) {
    val alpha = if (enabled) 1f else 0.4f

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = target.icon,
            fontSize = 24.sp,
            modifier = Modifier.size(32.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = target.label,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha)
            )
            if (!enabled && target.minWords > 0) {
                Text(
                    text = "至少需要 ${target.minWords} 个词，还差 ${target.minWords - wordCount} 个",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.8f)
                )
            } else {
                Text(
                    text = target.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                )
            }
        }
    }
}

// ====== 导出成功后的引导面板 ======

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportGuideSheet(
    target: ExportTarget,
    filePath: String,
    onOpenUrl: (String) -> Unit,
    onShareFile: () -> Unit,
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
            // 成功提示
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text = target.icon, fontSize = 28.sp)
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "✅ 已导出",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = target.label,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // 文件路径
            Text(
                text = "📁 $filePath",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                modifier = Modifier.padding(vertical = 4.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))

            // 导入步骤
            Text(
                text = "接下来：",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = target.guide,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
                lineHeight = 24.sp
            )

            Spacer(modifier = Modifier.height(20.dp))

            // 操作按钮
            // 第一行：分享文件 + 打开网页（如有）
            Row(modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = onShareFile,
                    modifier = Modifier.weight(1f).height(44.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary
                    )
                ) {
                    Text("分享文件")
                }
                if (target.guideUrl.isNotBlank()) {
                    Spacer(modifier = Modifier.width(12.dp))
                    OutlinedButton(
                        onClick = { onOpenUrl(target.guideUrl) },
                        modifier = Modifier.weight(1f).height(44.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("打开网页")
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            // 第二行：知道了
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth().height(44.dp),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("知道了")
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
