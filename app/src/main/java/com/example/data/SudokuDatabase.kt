package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        SavedGameEntity::class,
        GameRecordEntity::class,
        StatsAggregateEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class SudokuDatabase : RoomDatabase() {
    abstract fun sudokuDao(): SudokuDao

    companion object {
        @Volatile
        private var INSTANCE: SudokuDatabase? = null

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `stats_aggregates` (
                        `mode` TEXT NOT NULL,
                        `difficulty` TEXT NOT NULL,
                        `gamesPlayed` INTEGER NOT NULL,
                        `gamesWon` INTEGER NOT NULL,
                        `totalWinDurationSeconds` INTEGER NOT NULL,
                        `bestTimeSeconds` INTEGER,
                        `bestGameHintsUsed` INTEGER,
                        `bestGameMistakes` INTEGER,
                        `bestGameCompletedAtEpochMs` INTEGER,
                        `flawlessWins` INTEGER NOT NULL,
                        PRIMARY KEY(`mode`, `difficulty`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT OR REPLACE INTO stats_aggregates (
                        mode,
                        difficulty,
                        gamesPlayed,
                        gamesWon,
                        totalWinDurationSeconds,
                        bestTimeSeconds,
                        bestGameHintsUsed,
                        bestGameMistakes,
                        bestGameCompletedAtEpochMs,
                        flawlessWins
                    )
                    SELECT
                        r.mode,
                        r.difficulty,
                        COUNT(*),
                        SUM(CASE WHEN r.won = 1 THEN 1 ELSE 0 END),
                        SUM(CASE WHEN r.won = 1 THEN r.durationSeconds ELSE 0 END),
                        MIN(CASE WHEN r.won = 1 THEN r.durationSeconds ELSE NULL END),
                        (SELECT g.hintsUsed FROM game_records g
                         WHERE g.mode = r.mode AND g.difficulty = r.difficulty AND g.won = 1
                         ORDER BY g.durationSeconds ASC, g.completedAtEpochMs DESC LIMIT 1),
                        (SELECT g.mistakes FROM game_records g
                         WHERE g.mode = r.mode AND g.difficulty = r.difficulty AND g.won = 1
                         ORDER BY g.durationSeconds ASC, g.completedAtEpochMs DESC LIMIT 1),
                        (SELECT g.completedAtEpochMs FROM game_records g
                         WHERE g.mode = r.mode AND g.difficulty = r.difficulty AND g.won = 1
                         ORDER BY g.durationSeconds ASC, g.completedAtEpochMs DESC LIMIT 1),
                        SUM(CASE WHEN r.won = 1 AND r.mistakes = 0 THEN 1 ELSE 0 END)
                    FROM game_records r
                    GROUP BY r.mode, r.difficulty
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): SudokuDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SudokuDatabase::class.java,
                    "pure_sudoku.db"
                )
                    .addMigrations(MIGRATION_3_4)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
