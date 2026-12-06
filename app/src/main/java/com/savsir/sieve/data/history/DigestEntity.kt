package com.savsir.sieve.data.history

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

/** Queued notification waiting to be included in the next scheduled digest summary. */
@Entity(tableName = "digest_queue")
data class DigestEntity(
    @PrimaryKey val key: String,
    val packageName: String,
    val appLabel: String,
    val title: String,
    val text: String,
    val postedAt: Long,
    val queuedAt: Long,
)

@Dao
interface DigestDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: DigestEntity)

    @Query("SELECT * FROM digest_queue ORDER BY postedAt ASC")
    suspend fun getAll(): List<DigestEntity>

    @Query("SELECT COUNT(*) FROM digest_queue")
    fun observeCount(): Flow<Int>

    @Query("DELETE FROM digest_queue WHERE `key` IN (:keys)")
    suspend fun deleteByKeys(keys: List<String>)

    @Query("DELETE FROM digest_queue WHERE `key` = :key AND queuedAt <= :queuedAt")
    suspend fun deleteIfNotNewer(key: String, queuedAt: Long)

    @Transaction
    suspend fun deleteDelivered(items: List<DigestEntity>) {
        for (item in items) {
            deleteIfNotNewer(item.key, item.queuedAt)
        }
    }

    @Query("DELETE FROM digest_queue")
    suspend fun deleteAll()
}

class DigestRepository(private val dao: DigestDao) {
    suspend fun upsert(entity: DigestEntity) = dao.upsert(entity)

    suspend fun getAll(): List<DigestEntity> = dao.getAll()

    fun observeCount(): Flow<Int> = dao.observeCount()

    suspend fun deleteByKeys(keys: List<String>) {
        if (keys.isNotEmpty()) dao.deleteByKeys(keys)
    }

    suspend fun deleteDelivered(items: List<DigestEntity>) {
        if (items.isNotEmpty()) dao.deleteDelivered(items)
    }

    suspend fun deleteAll() = dao.deleteAll()
}
