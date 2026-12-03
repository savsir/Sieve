package com.savsir.sieve.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.savsir.sieve.core.model.DecisionKind
import com.savsir.sieve.core.model.Level
import com.savsir.sieve.core.model.Rule
import com.savsir.sieve.core.model.RuleAction
import com.savsir.sieve.data.history.HistoryDatabase
import com.savsir.sieve.data.history.HistoryRepository
import com.savsir.sieve.data.rules.RulesDatabase
import com.savsir.sieve.data.rules.toEntity
import com.savsir.sieve.data.rules.toModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Opens databases written with older schemas; Room itself checks that the migrated schema is right. */
@RunWith(AndroidJUnit4::class)
class MigrationTest {
    private val ctx: Context = ApplicationProvider.getApplicationContext()

    @Before
    @After
    fun deleteDatabase() {
        ctx.deleteDatabase(DB_NAME)
    }

    private fun createOld(version: Int, vararg statements: String) {
        ctx.openOrCreateDatabase(DB_NAME, Context.MODE_PRIVATE, null).use { db: SQLiteDatabase ->
            statements.forEach(db::execSQL)
            db.version = version
        }
    }

    private fun checkRules(expectedMinAmount: Long?) = runBlocking {
        val db = Room.databaseBuilder(ctx, RulesDatabase::class.java, DB_NAME)
            .addMigrations(RulesDatabase.MIGRATION_1_2, RulesDatabase.MIGRATION_2_3)
            .build()
        try {
            val rule = db.ruleDao().getAll().single().toModel()
            assertEquals(3L, rule.id)
            assertEquals("Bank", rule.name)
            assertEquals(RuleAction.PRIORITIZE, rule.action)
            assertEquals(Level.HIGH, rule.level)
            assertEquals(setOf("com.bank"), rule.packages)
            assertEquals(7L, rule.hitCount)
            assertEquals(expectedMinAmount, rule.minAmount)
            // Rule 9 was deleted before the migration; its id must not be given out again.
            assertEquals(10L, db.ruleDao().upsert(Rule(name = "New", action = RuleAction.BLOCK).toEntity()))
        } finally {
            db.close()
        }
    }

    @Test
    fun rulesFromVersion1() {
        createOld(1, rulesTable(minAmount = ""), INSERT_RULE, INSERT_DELETED_RULE, DELETE_RULE)
        checkRules(expectedMinAmount = null)
    }

    @Test
    fun rulesFromVersion2() {
        createOld(
            2,
            rulesTable(minAmount = "`minAmount` INTEGER, "),
            INSERT_RULE,
            "UPDATE rules SET minAmount = 500",
            INSERT_DELETED_RULE,
            DELETE_RULE,
        )
        checkRules(expectedMinAmount = 500L)
    }

    @Test
    fun historyFromVersion1() = runBlocking {
        createOld(
            1,
            "CREATE TABLE `history` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `key` TEXT NOT NULL, " +
                "`packageName` TEXT NOT NULL, `appLabel` TEXT NOT NULL, `title` TEXT NOT NULL, `text` TEXT NOT NULL, " +
                "`sender` TEXT, `postedAt` INTEGER NOT NULL, `isSms` INTEGER NOT NULL, `isRedacted` INTEGER NOT NULL, " +
                "`decision` TEXT NOT NULL, `level` TEXT, `score` INTEGER NOT NULL, `matchedRuleIds` TEXT NOT NULL, " +
                "`feedback` INTEGER)",
            "CREATE INDEX `index_history_postedAt` ON `history` (`postedAt`)",
            "CREATE INDEX `index_history_packageName` ON `history` (`packageName`)",
            "CREATE TABLE `feedback_weights` (`key` TEXT NOT NULL, `adjustment` INTEGER NOT NULL, PRIMARY KEY(`key`))",
            "INSERT INTO history VALUES (1, 'k1', 'a', 'A', 't1', 'x1', NULL, 100, 0, 0, 'PASSED_LOW_SCORE', NULL, 20, '', NULL)",
            "INSERT INTO history VALUES (2, 'k2', 'b', 'B', 't2', 'x2', 's', 200, 1, 0, 'PRIORITIZED', 'HIGH', 80, '3,4', 1)",
        )
        val db = Room.databaseBuilder(ctx, HistoryDatabase::class.java, DB_NAME)
            .addMigrations(HistoryDatabase.MIGRATION_1_2)
            .build()
        try {
            val (newer, older) = HistoryRepository(db.historyDao()).observe(null, null).first()
            assertEquals(DecisionKind.PASSED, older.decision)
            assertEquals("x1", older.snapshot.text)
            assertEquals(DecisionKind.PRIORITIZED, newer.decision)
            assertEquals(Level.HIGH, newer.level)
            assertEquals("s", newer.snapshot.sender)
            assertEquals(listOf(3L, 4L), newer.matchedRuleIds)
            assertEquals(true, newer.feedback)
        } finally {
            db.close()
        }
    }

    private companion object {
        const val DB_NAME = "migration_test.db"

        fun rulesTable(minAmount: String) =
            "CREATE TABLE `rules` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, " +
                "`enabled` INTEGER NOT NULL, `action` TEXT NOT NULL, `level` TEXT, `weight` INTEGER NOT NULL, " +
                "`pinnedCritical` INTEGER NOT NULL, `throttleWindowMs` INTEGER, `source` TEXT NOT NULL, " +
                "`presetId` TEXT, `hitCount` INTEGER NOT NULL, `lastHitAt` INTEGER, " +
                "`requiresAmount` INTEGER NOT NULL, $minAmount`requiresRedacted` INTEGER NOT NULL, " +
                "`packages` TEXT NOT NULL, `title` TEXT, `text` TEXT, `sender` TEXT, `timeWindow` TEXT)"

        const val RULE_COLUMNS = "id, name, enabled, `action`, level, weight, pinnedCritical, source, hitCount, " +
            "requiresAmount, requiresRedacted, packages"
        const val INSERT_RULE = "INSERT INTO rules ($RULE_COLUMNS) " +
            "VALUES (3, 'Bank', 1, 'PRIORITIZE', 'HIGH', 0, 0, 'USER', 7, 1, 0, '[\"com.bank\"]')"
        const val INSERT_DELETED_RULE = "INSERT INTO rules ($RULE_COLUMNS) " +
            "VALUES (9, 'Gone', 1, 'BLOCK', NULL, 0, 0, 'USER', 0, 0, 0, '[]')"
        const val DELETE_RULE = "DELETE FROM rules WHERE id = 9"
    }
}
