package com.wordflow.export

import android.content.Context
import android.os.Environment
import com.wordflow.data.Word
import java.io.File

class ExportManager(private val context: Context) {

    /** 导出目录：下载/WordFlow/ */
    private fun exportDir(): File {
        val dir = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            "WordFlow"
        )
        dir.mkdirs()
        return dir
    }

    /** 不背单词：每行一词 */
    fun exportBuBei(words: List<Word>): String {
        val content = words.joinToString("\n") { it.word }
        return writeAndReturnPath(content, "wordflow_bubei.txt")
    }

    /** 墨墨背单词：单词##释义 */
    fun exportMomo(words: List<Word>): String {
        val content = words.joinToString("\n") { word ->
            val def = word.definition.ifBlank { "" }
            if (def.isNotBlank()) "${word.word}##$def" else word.word
        }
        return writeAndReturnPath(content, "wordflow_momo.txt")
    }

    /** Anki：Tab 分隔（单词\t音标\t释义） */
    fun exportAnki(words: List<Word>): String {
        val content = words.joinToString("\n") { word ->
            "${word.word}\t${word.phonetic}\t${word.definition}"
        }
        return writeAndReturnPath(content, "wordflow_anki.txt")
    }

    /** Quizlet：Tab 分隔（单词\t释义） */
    fun exportQuizlet(words: List<Word>): String {
        val content = words.joinToString("\n") { word ->
            "${word.word}\t${word.definition}"
        }
        return writeAndReturnPath(content, "wordflow_quizlet.txt")
    }

    /** 欧路词典：每行一词 */
    fun exportEudic(words: List<Word>): String {
        val content = words.joinToString("\n") { it.word }
        return writeAndReturnPath(content, "wordflow_eudic.txt")
    }

    /** 扇贝单词：每行一词 */
    fun exportShanbay(words: List<Word>): String {
        val content = words.joinToString("\n") { it.word }
        return writeAndReturnPath(content, "wordflow_shanbay.txt")
    }

    /** 通用 TXT：每行一词 */
    fun exportTxt(words: List<Word>): String {
        val content = words.joinToString("\n") { it.word }
        return writeAndReturnPath(content, "wordflow_export.txt")
    }

    /** 通用 CSV */
    fun exportCsv(words: List<Word>): String {
        val header = "word,phonetic,definition"
        val rows = words.joinToString("\n") { word ->
            val def = word.definition.replace("\"", "\"\"")
            "\"${word.word}\",\"${word.phonetic}\",\"$def\""
        }
        val content = "\uFEFF$header\n$rows"
        return writeAndReturnPath(content, "wordflow_export.csv")
    }

    private fun writeAndReturnPath(content: String, fileName: String): String {
        val file = File(exportDir(), fileName)
        file.writeText(content, Charsets.UTF_8)
        return file.absolutePath
    }
}
