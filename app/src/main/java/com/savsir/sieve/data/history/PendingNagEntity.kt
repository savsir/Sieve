package com.savsir.sieve.data.history

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query

/** Pending repeat reminder for a critical prioritized notification until acknowledged or exhausted. */
@Entity(tableName = "pending_nags")
data class PendingNagEntity(
    @PrimaryKey val originalKey: String,
    val packageName: String,
    val appLabel: String,
    val title: String,
    val text: String,
    val reasonRuleName: String,
    val reasonPresetId: String?,
    val postedAt: Long,
    val remainingRepeats: Int,
    val nextFireAt: Long,
)

@Dao
interface NagDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: PendingNagEntity)

    @Query("SELECT * FROM pending_nags WHERE originalKey = :key")
    suspend fun getByKey(key: String): PendingNagEntity?

    @Query("SELECT * FROM pending_nags")
    suspend fun getAll(): List<PendingNagEntity>

    @Query("DELETE FROM pending_nags WHERE originalKey = :key")
    suspend fun deleteByKey(key: String)

    @Query("DELETE FROM pending_nags")
    suspend fun deleteAll()
}

class NagRepository(private val dao: NagDao) {
    suspend fun upsert(entity: PendingNagEntity) = dao.upsert(entity)

    suspend fun getByKey(key: String): PendingNagEntity? = dao.getByKey(key)

    suspend fun getAll(): List<PendingNagEntity> = dao.getAll()

    suspend fun deleteByKey(key: String) = dao.deleteByKey(key)

    suspend fun deleteAll() = dao.deleteAll()
}
