package com.wordflow.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader

/**
 * 查询ECDICT离线词典。
 * 首次启动时从 assets/stardict.csv 导入数据到 SQLite。
 */
class DictionaryHelper(private val context: Context) {

    private var db: SQLiteDatabase? = null

    data class DictEntry(
        val word: String,
        val phonetic: String,
        val translation: String
    )

    fun open() {
        val dbFile = File(context.filesDir, "stardict.db")
        if (!dbFile.exists()) {
            buildDbFromCsv(dbFile)
        }
        db = SQLiteDatabase.openDatabase(dbFile.absolutePath, null, SQLiteDatabase.OPEN_READONLY)
    }

    fun lookup(word: String): DictEntry? {
        val database = db ?: return null
        val cursor = database.rawQuery(
            "SELECT word, phonetic, translation FROM stardict WHERE word = ? COLLATE NOCASE LIMIT 1",
            arrayOf(word.trim().lowercase())
        )
        return cursor.use {
            if (it.moveToFirst()) {
                DictEntry(
                    word = it.getString(0) ?: word,
                    phonetic = it.getString(1) ?: "",
                    translation = it.getString(2) ?: ""
                )
            } else {
                null
            }
        }
    }

    fun close() {
        db?.close()
        db = null
    }

    /**
     * 从 CSV 构建 SQLite 数据库。
     * CSV格式: word,phonetic,definition,translation,pos,...
     * 我们只取 word(0), phonetic(1), translation(3)
     */
    private fun buildDbFromCsv(dbFile: File) {
        val database = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        database.execSQL("CREATE TABLE stardict (word TEXT PRIMARY KEY, phonetic TEXT, translation TEXT)")
        database.execSQL("CREATE INDEX idx_word ON stardict(word COLLATE NOCASE)")

        val reader = BufferedReader(InputStreamReader(context.assets.open("stardict.csv"), "UTF-8"))
        database.beginTransaction()
        try {
            var lineCount = 0
            reader.useLines { lines ->
                lines.drop(1).forEach { line ->
                    val cols = parseCsvLine(line)
                    if (cols.size >= 4 && cols[0].isNotBlank()) {
                        database.execSQL(
                            "INSERT OR IGNORE INTO stardict(word, phonetic, translation) VALUES(?, ?, ?)",
                            arrayOf(cols[0], cols[1], cols[3])
                        )
                        lineCount++
                        if (lineCount % 10000 == 0) {
                            database.setTransactionSuccessful()
                            database.endTransaction()
                            database.beginTransaction()
                        }
                    }
                }
            }
            database.setTransactionSuccessful()
        } finally {
            database.endTransaction()
            database.close()
        }
    }

    /**
     * 简单的CSV行解析，处理引号内的逗号。
     */
    private fun parseCsvLine(line: String): List<String> {
        val result = mutableListOf<String>()
        var current = StringBuilder()
        var inQuotes = false
        for (ch in line) {
            when {
                ch == '"' -> inQuotes = !inQuotes
                ch == ',' && !inQuotes -> {
                    result.add(current.toString())
                    current = StringBuilder()
                }
                else -> current.append(ch)
            }
        }
        result.add(current.toString())
        return result
    }
}
