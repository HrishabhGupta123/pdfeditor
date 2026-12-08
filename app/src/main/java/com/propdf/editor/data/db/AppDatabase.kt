package com.propdf.editor.data.db

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Dao
interface AppDao {
    @Query("SELECT * FROM recent_files ORDER BY lastOpenedAt DESC")
    fun observeRecentFiles(): Flow<List<RecentFileEntity>>

    @Query("SELECT * FROM recent_files WHERE isStarred = 1 ORDER BY lastOpenedAt DESC")
    fun observeStarredFiles(): Flow<List<RecentFileEntity>>

    @Query("SELECT * FROM recent_files WHERE filePath = :path LIMIT 1")
    suspend fun getRecentFile(path: String): RecentFileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecentFile(file: RecentFileEntity)

    @Query("UPDATE recent_files SET isStarred = :starred WHERE filePath = :path")
    suspend fun setStarred(path: String, starred: Boolean)

    @Query("UPDATE recent_files SET lastPageIndex = :pageIndex, lastOpenedAt = :timestamp WHERE filePath = :path")
    suspend fun updateProgress(path: String, pageIndex: Int, timestamp: Long = System.currentTimeMillis())

    @Query("DELETE FROM recent_files WHERE filePath = :path")
    suspend fun deleteRecentFile(path: String)

    @Query("SELECT * FROM saved_signatures ORDER BY createdAt DESC")
    fun observeSignatures(): Flow<List<SignatureEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSignature(signature: SignatureEntity): Long

    @Query("DELETE FROM saved_signatures WHERE id = :id")
    suspend fun deleteSignature(id: Long)
}

@Database(
    entities = [RecentFileEntity::class, SignatureEntity::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun appDao(): AppDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "pro_pdf_editor.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
