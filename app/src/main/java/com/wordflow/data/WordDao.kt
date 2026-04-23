package com.wordflow.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface WordDao {

    @Query("SELECT * FROM words ORDER BY createdAt DESC")
    fun getAllByTime(): Flow<List<Word>>

    @Query("SELECT * FROM words ORDER BY word ASC")
    fun getAllByAlpha(): Flow<List<Word>>

    @Query("SELECT * FROM words WHERE word = :word LIMIT 1")
    suspend fun findByWord(word: String): Word?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(word: Word): Long

    @Query("DELETE FROM words WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM words WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Query("UPDATE words SET exported = 1 WHERE id IN (:ids)")
    suspend fun markExported(ids: List<Long>)

    @Query("SELECT COUNT(*) FROM words")
    fun getCount(): Flow<Int>

    @Query("SELECT * FROM words ORDER BY createdAt DESC")
    suspend fun getAllWordsOnce(): List<Word>
}
