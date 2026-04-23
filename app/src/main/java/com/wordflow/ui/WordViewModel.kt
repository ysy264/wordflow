package com.wordflow.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.wordflow.data.DictionaryHelper
import com.wordflow.data.Word
import com.wordflow.data.WordDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class SortMode { TIME, ALPHA }

class WordViewModel(app: Application) : AndroidViewModel(app) {

    private val dao = WordDatabase.getInstance(app).wordDao()
    private val dict = DictionaryHelper(app)

    private val _sortMode = MutableStateFlow(SortMode.TIME)
    val sortMode: StateFlow<SortMode> = _sortMode.asStateFlow()

    val wordsByTime = dao.getAllByTime()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val wordsByAlpha = dao.getAllByAlpha()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val wordCount = dao.getCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    init {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                dict.open()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun toggleSort() {
        _sortMode.value = when (_sortMode.value) {
            SortMode.TIME -> SortMode.ALPHA
            SortMode.ALPHA -> SortMode.TIME
        }
    }

    fun lookupWord(word: String): DictionaryHelper.DictEntry? {
        return dict.lookup(word)
    }

    suspend fun addWord(text: String, sourceApp: String = ""): AddResult {
        val trimmed = text.trim().lowercase()
        if (trimmed.isBlank()) return AddResult.INVALID

        val existing = dao.findByWord(trimmed)
        if (existing != null) return AddResult.DUPLICATE

        val entry = withContext(Dispatchers.IO) { dict.lookup(trimmed) }
        val word = Word(
            word = entry?.word ?: trimmed,
            phonetic = entry?.phonetic ?: "",
            definition = entry?.translation ?: "",
            sourceApp = sourceApp
        )
        dao.insert(word)
        return AddResult.SUCCESS
    }

    fun deleteWord(id: Long) {
        viewModelScope.launch { dao.deleteById(id) }
    }

    fun deleteWords(ids: List<Long>) {
        viewModelScope.launch { dao.deleteByIds(ids) }
    }

    fun markExported(ids: List<Long>) {
        viewModelScope.launch { dao.markExported(ids) }
    }

    override fun onCleared() {
        super.onCleared()
        dict.close()
    }

    enum class AddResult { SUCCESS, DUPLICATE, INVALID }
}
