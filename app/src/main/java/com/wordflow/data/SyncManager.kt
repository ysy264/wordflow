package com.wordflow.data

import android.content.Context
import android.content.SharedPreferences
import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

/**
 * WebDAV 云同步（坚果云）
 * 与 Chrome 插件共用同一个 JSON 文件：/WordFlow/wordflow_sync.json
 */
class SyncManager(private val context: Context) {

    companion object {
        private const val WEBDAV_BASE = "https://dav.jianguoyun.com/dav/"
        private const val SYNC_FOLDER = "WordFlow"
        private const val SYNC_FILE = "wordflow_sync.json"
        private const val SYNC_PATH = "${WEBDAV_BASE}${SYNC_FOLDER}/${SYNC_FILE}"
        private const val FOLDER_PATH = "${WEBDAV_BASE}${SYNC_FOLDER}/"
        private const val PREF_NAME = "wordflow_webdav"
    }

    private val gson = Gson()
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    private val prefs: SharedPreferences
        get() = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    // ========== 配置管理 ==========

    fun getUser(): String = prefs.getString("user", "") ?: ""
    fun getPass(): String = prefs.getString("pass", "") ?: ""

    fun saveConfig(user: String, pass: String) {
        prefs.edit().putString("user", user).putString("pass", pass).apply()
    }

    fun isConfigured(): Boolean {
        return getUser().isNotBlank() && getPass().isNotBlank()
    }

    private fun getDeletedIds(): Set<String> {
        return prefs.getStringSet("deleted_ids", emptySet()) ?: emptySet()
    }

    private fun saveDeletedIds(ids: Set<String>) {
        // 只保留最近 500 条
        val trimmed = if (ids.size > 500) ids.toList().takeLast(500).toSet() else ids
        prefs.edit().putStringSet("deleted_ids", trimmed).apply()
    }

    fun recordDeletion(id: String) {
        val ids = getDeletedIds().toMutableSet()
        ids.add(id)
        saveDeletedIds(ids)
    }

    // ========== 测试连接 ==========

    suspend fun testConnection(): Boolean = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url(WEBDAV_BASE)
                .method("PROPFIND", null)
                .header("Authorization", Credentials.basic(getUser(), getPass()))
                .header("Depth", "0")
                .build()
            val response = client.newCall(request).execute()
            response.code == 207
        } catch (e: Exception) {
            false
        }
    }

    // ========== 核心同步 ==========

    data class SyncData(
        val version: Int = 1,
        val lastModified: Long = System.currentTimeMillis(),
        val platform: String = "android",
        val words: List<SyncWord> = emptyList(),
        val sentences: List<SyncSentence> = emptyList(),
        val deletedIds: List<String> = emptyList()
    )

    data class SyncWord(
        val id: String,
        val word: String,
        val phonetic: String = "",
        val definition: String = "",
        val createdAt: Long = 0,
        val exported: Boolean = false
    )

    data class SyncSentence(
        val id: String,
        val text: String,
        val translation: String = "",
        val source: String = "",
        val createdAt: Long = 0,
        val exported: Boolean = false
    )

    data class SyncResult(
        val ok: Boolean,
        val wordCount: Int = 0,
        val sentenceCount: Int = 0,
        val error: String? = null
    )

    /**
     * 执行同步：拉取 → 合并 → 推送 → 写回本地
     */
    suspend fun sync(dao: WordDao): SyncResult = withContext(Dispatchers.IO) {
        try {
            if (!isConfigured()) {
                return@withContext SyncResult(false, error = "未配置坚果云账号")
            }

            // 1. 读取本地所有单词
            val localWords = dao.getAllWordsOnce()
            val localDeletedIds = getDeletedIds()

            // 2. 拉取远端
            val remote = pullRemote() ?: SyncData()

            // 3. 合并
            val allDeletedIds = localDeletedIds.toMutableSet()
            allDeletedIds.addAll(remote.deletedIds)

            // 合并单词
            val mergedWords = mergeWordLists(
                localWords.map { it.toSyncWord() },
                remote.words,
                allDeletedIds
            )

            // 合并句子（Android 端暂无句池，但要保留远端的句子数据）
            val mergedSentences = remote.sentences.filter { !allDeletedIds.contains(it.id) }

            // 4. 推送
            val syncData = SyncData(
                version = 1,
                lastModified = System.currentTimeMillis(),
                platform = "android",
                words = mergedWords,
                sentences = mergedSentences,
                deletedIds = allDeletedIds.toList().takeLast(500)
            )
            pushRemote(syncData)

            // 5. 写回本地数据库（新增远端有、本地没有的词）
            val localWordSet = localWords.map { it.word }.toSet()
            for (sw in mergedWords) {
                if (!localWordSet.contains(sw.word)) {
                    dao.insert(Word(
                        word = sw.word,
                        phonetic = sw.phonetic,
                        definition = sw.definition,
                        createdAt = sw.createdAt,
                        exported = sw.exported,
                        synced = true
                    ))
                }
            }

            // 6. 删除本地存在但远端已删除的词
            for (word in localWords) {
                if (allDeletedIds.contains(word.id.toString())) {
                    dao.deleteById(word.id)
                }
            }

            // 更新 deletedIds
            saveDeletedIds(allDeletedIds)

            SyncResult(true, mergedWords.size, mergedSentences.size)
        } catch (e: Exception) {
            SyncResult(false, error = e.message ?: "未知错误")
        }
    }

    // ========== WebDAV 操作 ==========

    private fun pullRemote(): SyncData? {
        val request = Request.Builder()
            .url(SYNC_PATH)
            .get()
            .header("Authorization", Credentials.basic(getUser(), getPass()))
            .build()

        val response = client.newCall(request).execute()
        if (response.code == 404 || response.code == 409) return null
        if (!response.isSuccessful) throw Exception("拉取失败: ${response.code}")

        val body = response.body?.string() ?: return null
        return gson.fromJson(body, SyncData::class.java)
    }

    private fun pushRemote(data: SyncData) {
        // 确保文件夹存在
        ensureFolder()

        val json = gson.toJson(data)
        val request = Request.Builder()
            .url(SYNC_PATH)
            .put(json.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .header("Authorization", Credentials.basic(getUser(), getPass()))
            .build()

        val response = client.newCall(request).execute()
        if (!response.isSuccessful) {
            throw Exception("推送失败: ${response.code}")
        }
    }

    private fun ensureFolder() {
        val request = Request.Builder()
            .url(FOLDER_PATH)
            .method("MKCOL", null)
            .header("Authorization", Credentials.basic(getUser(), getPass()))
            .build()

        val response = client.newCall(request).execute()
        // 201 = 创建成功, 405 = 已存在, 都算正常
    }

    // ========== 合并逻辑 ==========

    private fun mergeWordLists(
        local: List<SyncWord>,
        remote: List<SyncWord>,
        deletedIds: Set<String>
    ): List<SyncWord> {
        val map = mutableMapOf<String, SyncWord>()

        // 先放远端
        for (w in remote) {
            if (!deletedIds.contains(w.id)) {
                map[w.id] = w
            }
        }

        // 再放本地，同 ID 取更新的
        for (w in local) {
            if (deletedIds.contains(w.id)) continue
            val existing = map[w.id]
            if (existing == null || w.createdAt >= existing.createdAt) {
                map[w.id] = w
            }
        }

        // 按单词去重（不同 ID 但同一个单词，保留更新的）
        val wordMap = mutableMapOf<String, SyncWord>()
        for (w in map.values) {
            val existing = wordMap[w.word]
            if (existing == null || w.createdAt >= existing.createdAt) {
                wordMap[w.word] = w
            }
        }

        return wordMap.values.sortedByDescending { it.createdAt }
    }

    // ========== 扩展函数 ==========

    private fun Word.toSyncWord() = SyncWord(
        id = id.toString(),
        word = word,
        phonetic = phonetic,
        definition = definition,
        createdAt = createdAt,
        exported = exported
    )
}
