package com.propdf.editor.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "recent_files")
data class RecentFileEntity(
    @PrimaryKey val filePath: String,
    val displayName: String,
    val pageCount: Int = 0,
    val fileSizeBytes: Long = 0L,
    val lastOpenedAt: Long = System.currentTimeMillis(),
    val lastPageIndex: Int = 0,
    val isStarred: Boolean = false
)

@Entity(tableName = "saved_signatures")
data class SignatureEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val imagePath: String,
    val createdAt: Long = System.currentTimeMillis()
)
