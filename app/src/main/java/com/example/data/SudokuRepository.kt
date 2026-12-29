package com.example.data

import com.example.engine.BoardUtils
import com.example.engine.Difficulty
import com.example.engine.GameMode
import com.example.engine.SudokuPuzzle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.util.Locale

data class ActiveGameSummary(
    val id: Long,
    val mode: GameMode,
    val difficulty: Difficulty,
    val filledCount: Int,
    val elapsedSeconds: Int,
    val mistakes: Int,
    val updatedAtEpochMs: Long
)

data class DifficultyStats(
    val difficulty: Difficulty,
    val gamesPlayed: Int,
    val gamesWon: Int,
    val bestTimeSeconds: Int?,
    val avgTimeSeconds: Int?,
    val flawlessWins: Int
)

class SudokuRepository(
    private val dao: SudokuDao,
    val preferences: UserPreferencesRepository
) {
    val savedGamesFlow: Flow<List<SavedGameEntity>> = dao.observeAllSavedGames()
    val allRecordsFlow: Flow<List<GameRecordEntity>> = dao.observeAllRecords()
    val allAggregatesFlow: Flow<List<StatsAggregateEntity>> = dao.observeAllAggregates()

    suspend fun getSavedGameById(id: Long): SavedGameEntity? = dao.getSavedGameById(id)

    suspend fun saveGameProgress(
        savedGameId: Long,
        puzzle: SudokuPuzzle,
        currentBoard: IntArray,
        effectiveNotes: List<Set<Int>>,
        userNotes: List<Set<Int>>,
        suppressedAutoNotes: List<Set<Int>>,
        isAutoNotesActive: Boolean,
        undoStackSerialized: String,
        redoStackSerialized: String,
        elapsedSeconds: Int,
        mistakes: Int,
        hintsUsed: Int
    ): Long {
        return dao.upsertSavedGame(
            SavedGameEntity(
                id = savedGameId,
                mode = puzzle.mode.name,
                difficulty = puzzle.difficulty.name,
                initialBoard = BoardUtils.serializeBoard(puzzle.initialBoard),
                currentBoard = BoardUtils.serializeBoard(currentBoard),
                solutionBoard = BoardUtils.serializeBoard(puzzle.solutionBoard),
                notesSerialized = BoardUtils.serializeNotes(effectiveNotes),
                userNotesSerialized = BoardUtils.serializeNotes(userNotes),
                suppressedAutoNotesSerialized = BoardUtils.serializeNotes(suppressedAutoNotes),
                isAutoNotesActive = isAutoNotesActive,
                undoStackSerialized = undoStackSerialized,
                redoStackSerialized = redoStackSerialized,
                cagesSerialized = BoardUtils.serializeCages(puzzle.cages),
                inequalitiesSerialized = BoardUtils.serializeInequalities(puzzle.inequalities),
                elapsedSeconds = elapsedSeconds,
                mistakes = mistakes,
                hintsUsed = hintsUsed,
                updatedAtEpochMs = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteSavedGame(id: Long) {
        if (id > 0L) {
            dao.deleteSavedGameById(id)
        }
    }

    suspend fun recordGameResult(
        mode: GameMode,
        difficulty: Difficulty,
        won: Boolean,
        durationSeconds: Int,
        mistakes: Int,
        hintsUsed: Int,
        savedGameId: Long = 0L
    ) {
        val now = System.currentTimeMillis()
        dao.insertRecord(
            GameRecordEntity(
                mode = mode.name,
                difficulty = difficulty.name,
                won = won,
                durationSeconds = durationSeconds,
                mistakes = mistakes,
                hintsUsed = hintsUsed,
                completedAtEpochMs = now
            )
        )
        val existing = dao.getAggregate(mode.name, difficulty.name)
        val updated = if (existing == null) {
            StatsAggregateEntity(
                mode = mode.name,
                difficulty = difficulty.name,
                gamesPlayed = 1,
                gamesWon = if (won) 1 else 0,
                totalWinDurationSeconds = if (won) durationSeconds.toLong() else 0L,
                bestTimeSeconds = if (won) durationSeconds else null,
                bestGameHintsUsed = if (won) hintsUsed else null,
                bestGameMistakes = if (won) mistakes else null,
                bestGameCompletedAtEpochMs = if (won) now else null,
                flawlessWins = if (won && mistakes == 0) 1 else 0
            )
        } else {
            val isNewBest = won && (existing.bestTimeSeconds == null || durationSeconds < existing.bestTimeSeconds)
            existing.copy(
                gamesPlayed = existing.gamesPlayed + 1,
                gamesWon = existing.gamesWon + if (won) 1 else 0,
                totalWinDurationSeconds = existing.totalWinDurationSeconds + if (won) durationSeconds.toLong() else 0L,
                bestTimeSeconds = if (isNewBest) durationSeconds else existing.bestTimeSeconds,
                bestGameHintsUsed = if (isNewBest) hintsUsed else existing.bestGameHintsUsed,
                bestGameMistakes = if (isNewBest) mistakes else existing.bestGameMistakes,
                bestGameCompletedAtEpochMs = if (isNewBest) now else existing.bestGameCompletedAtEpochMs,
                flawlessWins = existing.flawlessWins + if (won && mistakes == 0) 1 else 0
            )
        }
        dao.upsertAggregate(updated)

        val maxRecords = preferences.settingsFlow.first().maxHistoryRecords
        if (maxRecords > 0) {
            dao.pruneOldRecordsKeepingBest(maxRecords)
        }

        if (won && savedGameId > 0L) {
            dao.deleteSavedGameById(savedGameId)
        }
    }

    suspend fun deleteGameRecord(record: GameRecordEntity) {
        dao.deleteRecordById(record.id)
        val existing = dao.getAggregate(record.mode, record.difficulty) ?: return
        val newGamesPlayed = (existing.gamesPlayed - 1).coerceAtLeast(0)
        val newGamesWon = (existing.gamesWon - if (record.won) 1 else 0).coerceAtLeast(0)
        val newTotalWinDuration = (existing.totalWinDurationSeconds - if (record.won) record.durationSeconds.toLong() else 0L).coerceAtLeast(0L)
        val newFlawless = (existing.flawlessWins - if (record.won && record.mistakes == 0) 1 else 0).coerceAtLeast(0)

        if (newGamesPlayed == 0) {
            dao.deleteAggregatesByDifficulty(record.mode, record.difficulty)
            return
        }

        val deletedWasBest = record.won &&
            existing.bestTimeSeconds == record.durationSeconds &&
            existing.bestGameCompletedAtEpochMs == record.completedAtEpochMs
        if (deletedWasBest) {
            val remainingBest = dao.getRecordsFor(record.mode, record.difficulty)
                .filter { it.won }
                .minByOrNull { it.durationSeconds }
            dao.upsertAggregate(
                existing.copy(
                    gamesPlayed = newGamesPlayed,
                    gamesWon = newGamesWon,
                    totalWinDurationSeconds = newTotalWinDuration,
                    bestTimeSeconds = remainingBest?.durationSeconds,
                    bestGameHintsUsed = remainingBest?.hintsUsed,
                    bestGameMistakes = remainingBest?.mistakes,
                    bestGameCompletedAtEpochMs = remainingBest?.completedAtEpochMs,
                    flawlessWins = newFlawless
                )
            )
        } else {
            dao.upsertAggregate(
                existing.copy(
                    gamesPlayed = newGamesPlayed,
                    gamesWon = newGamesWon,
                    totalWinDurationSeconds = newTotalWinDuration,
                    flawlessWins = newFlawless
                )
            )
        }
    }

    suspend fun clearRecordsForMode(mode: GameMode) {
        dao.deleteRecordsByMode(mode.name)
        dao.deleteAggregatesByMode(mode.name)
    }

    suspend fun clearRecordsForDifficulty(mode: GameMode, difficulty: Difficulty) {
        dao.deleteRecordsByDifficulty(mode.name, difficulty.name)
        dao.deleteAggregatesByDifficulty(mode.name, difficulty.name)
    }

    suspend fun clearAllRecords() {
        dao.deleteAllRecords()
        dao.deleteAllAggregates()
    }

    suspend fun updateMaxHistoryRecords(limit: Int) {
        val cleanLimit = limit.coerceAtLeast(0)
        preferences.setMaxHistoryRecords(cleanLimit)
        if (cleanLimit > 0) {
            dao.pruneOldRecordsKeepingBest(cleanLimit)
        }
    }

    companion object {
        fun summarizeSavedGame(entity: SavedGameEntity): ActiveGameSummary {
            val board = BoardUtils.deserializeBoard(entity.currentBoard)
            return ActiveGameSummary(
                id = entity.id,
                mode = GameMode.fromName(entity.mode),
                difficulty = Difficulty.fromName(entity.difficulty),
                filledCount = board.count { it != 0 },
                elapsedSeconds = entity.elapsedSeconds,
                mistakes = entity.mistakes,
                updatedAtEpochMs = entity.updatedAtEpochMs
            )
        }

        fun formatDuration(totalSeconds: Int): String {
            val mins = totalSeconds / 60
            val secs = totalSeconds % 60
            return String.format(Locale.US, "%02d:%02d", mins, secs)
        }
    }
}
