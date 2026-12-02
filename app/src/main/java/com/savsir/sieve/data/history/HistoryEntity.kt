package com.savsir.sieve.data.history

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.savsir.sieve.core.model.DecisionKind
import com.savsir.sieve.core.model.Level
import com.savsir.sieve.core.model.NotificationSnapshot

@Entity(
    tableName = "history",
    indices = [Index("postedAt"), Index("packageName")],
)
data class HistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val key: String,
    val packageName: String,
    val appLabel: String,
    val title: String,
    val text: String,
    val sender: String?,
    val postedAt: Long,
    val isSms: Boolean,
    val isRedacted: Boolean,
    val decision: DecisionKind,
    val level: Level?,
    /** Unused since levels stopped being score-based; kept so the schema needs no migration. */
    val score: Int = 0,
    /** Comma-joined rule ids. */
    val matchedRuleIds: String,
    val feedback: Boolean?,
)

data class HistoryRecord(
    val id: Long,
    val snapshot: NotificationSnapshot,
    val decision: DecisionKind,
    val level: Level?,
    val matchedRuleIds: List<Long>,
    val feedback: Boolean?,
)

fun HistoryEntity.toRecord(): HistoryRecord = HistoryRecord(
    id = id,
    snapshot = NotificationSnapshot(
        key = key,
        packageName = packageName,
        appLabel = appLabel,
        title = title,
        text = text,
        sender = sender,
        postedAt = postedAt,
        isSms = isSms,
        isRedacted = isRedacted,
    ),
    decision = decision,
    level = level,
    matchedRuleIds = if (matchedRuleIds.isEmpty()) emptyList() else matchedRuleIds.split(",").map { it.toLong() },
    feedback = feedback,
)
