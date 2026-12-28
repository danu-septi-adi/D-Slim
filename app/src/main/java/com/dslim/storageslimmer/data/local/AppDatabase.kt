package com.dslim.storageslimmer.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "compression_history")
data class CompressionHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val originalUri: String,
    val displayName: String,
    val mediaType: String,
    val mimeType: String,
    val originalSizeBytes: Long,
    val compressedSizeBytes: Long,
    val stagingFilePath: String?,
    val compressedMediaStoreUri: String?,
    val status: String,
    val isMediaStoreItem: Boolean,
    val errorMessage: String?,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Dao
interface CompressionHistoryDao {

    @Query("SELECT * FROM compression_history ORDER BY createdAtMillis DESC")
    fun observeAll(): Flow<List<CompressionHistoryEntity>>

    @Query("SELECT * FROM compression_history WHERE status = 'READY_FOR_REVIEW' ORDER BY createdAtMillis DESC")
    fun observePendingReview(): Flow<List<CompressionHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: CompressionHistoryEntity): Long

    @Query("UPDATE compression_history SET status = :status, compressedMediaStoreUri = :publishedUri WHERE id = :id")
    suspend fun updateStatus(id: Long, status: String, publishedUri: String? = null)

    @Query("DELETE FROM compression_history WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Database(
    entities = [CompressionHistoryEntity::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun historyDao(): CompressionHistoryDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "storage_slimmer.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
