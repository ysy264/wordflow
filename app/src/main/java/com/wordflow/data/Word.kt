package com.wordflow.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "words",
    indices = [Index(value = ["word"], unique = true)]
)
data class Word(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val word: String,
    val phonetic: String = "",
    val definition: String = "",
    val sourceApp: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val exported: Boolean = false,
    val synced: Boolean = false
)
