package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SudokuDao {
    @Query("SELECT * FROM saved_games ORDER BY updatedAtEpochMs DESC")
    fun observeAllSavedGames(): Flow<List<SavedGameEntity>>

    @Query("SELECT * FROM saved_games WHERE id = :id LIMIT 1")
    suspend fun getSavedGameById(id: Long): SavedGameEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSavedGame(game: SavedGameEntity): Long

    @Query("DELETE FROM saved_games WHERE id = :id")
    suspend fun deleteSavedGameById(id: Long)

    @Query("SELECT * FROM game_records ORDER BY completedAtEpochMs DESC")
    fun observeAllRecords(): Flow<List<GameRecordEntity>>

    @Query("SELECT * FROM game_records WHERE mode = :mode AND difficulty = :difficulty ORDER BY completedAtEpochMs DESC")
    suspend fun getRecordsFor(mode: String, difficulty: String): List<GameRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecord(record: GameRecordEntity)

    @Query("DELETE FROM game_records WHERE id = :id")
    suspend fun deleteRecordById(id: Long)

    @Query("DELETE FROM game_records WHERE mode = :mode")
    suspend fun deleteRecordsByMode(mode: String)

    @Query("DELETE FROM game_records WHERE mode = :mode AND difficulty = :difficulty")
    suspend fun deleteRecordsByDifficulty(mode: String, difficulty: String)

    @Query("DELETE FROM game_records")
    suspend fun deleteAllRecords()

    @Query(
        """
        DELETE FROM game_records
        WHERE id NOT IN (
            SELECT id FROM game_records
            ORDER BY completedAtEpochMs DESC
            LIMIT :keepCount
        )
        AND id NOT IN (
            SELECT g.id FROM game_records g
            INNER JOIN stats_aggregates a
                ON g.mode = a.mode
                AND g.difficulty = a.difficulty
                AND g.won = 1
                AND g.durationSeconds = a.bestTimeSeconds
                AND g.completedAtEpochMs = a.bestGameCompletedAtEpochMs
        )
        """
    )
    suspend fun pruneOldRecordsKeepingBest(keepCount: Int)

    @Query("SELECT * FROM stats_aggregates")
    fun observeAllAggregates(): Flow<List<StatsAggregateEntity>>

    @Query("SELECT * FROM stats_aggregates WHERE mode = :mode AND difficulty = :difficulty LIMIT 1")
    suspend fun getAggregate(mode: String, difficulty: String): StatsAggregateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAggregate(aggregate: StatsAggregateEntity)

    @Query("DELETE FROM stats_aggregates WHERE mode = :mode")
    suspend fun deleteAggregatesByMode(mode: String)

    @Query("DELETE FROM stats_aggregates WHERE mode = :mode AND difficulty = :difficulty")
    suspend fun deleteAggregatesByDifficulty(mode: String, difficulty: String)

    @Query("DELETE FROM stats_aggregates")
    suspend fun deleteAllAggregates()
}
