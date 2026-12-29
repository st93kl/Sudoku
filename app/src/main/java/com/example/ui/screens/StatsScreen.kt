package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DifficultyStats
import com.example.data.GameRecordEntity
import com.example.data.StatsAggregateEntity
import com.example.data.SudokuRepository
import com.example.engine.Difficulty
import com.example.engine.GameMode
import com.example.ui.theme.LocalSudokuBoardColors
import com.example.ui.theme.MonoFontFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val HISTORY_PAGE_SIZE = 20

private sealed interface ClearHistoryTarget {
    data class Mode(val mode: GameMode) : ClearHistoryTarget
    data class DifficultyTarget(val mode: GameMode, val difficulty: Difficulty) : ClearHistoryTarget
}

@Composable
fun StatsScreen(
    records: List<GameRecordEntity>,
    modifier: Modifier = Modifier,
    initialExpandedDifficulty: String? = null,
    aggregates: List<StatsAggregateEntity> = emptyList(),
    onDeleteRecord: (GameRecordEntity) -> Unit = {},
    onClearMode: (GameMode) -> Unit = {},
    onClearDifficulty: (GameMode, Difficulty) -> Unit = { _, _ -> }
) {
    var selectedMode by rememberSaveable { mutableStateOf(GameMode.CLASSIC) }
    var expandedDifficulty by rememberSaveable { mutableStateOf(initialExpandedDifficulty) }
    var visibleHistoryCount by rememberSaveable { mutableIntStateOf(HISTORY_PAGE_SIZE) }
    var pendingClearTarget by remember { mutableStateOf<ClearHistoryTarget?>(null) }

    LaunchedEffect(selectedMode, expandedDifficulty) {
        visibleHistoryCount = HISTORY_PAGE_SIZE
    }

    val filteredRecords = remember(records, selectedMode) {
        records.filter { it.mode == selectedMode.name }
    }
    val filteredAggregates = remember(aggregates, selectedMode) {
        aggregates.filter { it.mode == selectedMode.name }
    }
    val hasAggregates = filteredAggregates.isNotEmpty()

    val recordsByDifficulty = remember(filteredRecords) {
        Difficulty.entries.associateWith { diff ->
            filteredRecords
                .filter { it.difficulty == diff.name }
                .sortedByDescending { it.completedAtEpochMs }
        }
    }

    val breakdown = remember(recordsByDifficulty, filteredAggregates, hasAggregates) {
        val aggByDiff = filteredAggregates.associateBy { it.difficulty }
        Difficulty.entries.map { diff ->
            val agg = aggByDiff[diff.name]
            if (hasAggregates && agg != null) {
                DifficultyStats(
                    difficulty = diff,
                    gamesPlayed = agg.gamesPlayed,
                    gamesWon = agg.gamesWon,
                    bestTimeSeconds = agg.bestTimeSeconds,
                    avgTimeSeconds = if (agg.gamesWon > 0) (agg.totalWinDurationSeconds / agg.gamesWon).toInt() else null,
                    flawlessWins = agg.flawlessWins
                )
            } else if (hasAggregates) {
                DifficultyStats(
                    difficulty = diff,
                    gamesPlayed = 0,
                    gamesWon = 0,
                    bestTimeSeconds = null,
                    avgTimeSeconds = null,
                    flawlessWins = 0
                )
            } else {
                val diffRecords = recordsByDifficulty[diff].orEmpty()
                val diffWins = diffRecords.filter { it.won }
                DifficultyStats(
                    difficulty = diff,
                    gamesPlayed = diffRecords.size,
                    gamesWon = diffWins.size,
                    bestTimeSeconds = diffWins.minOfOrNull { it.durationSeconds },
                    avgTimeSeconds = if (diffWins.isEmpty()) null else diffWins.sumOf { it.durationSeconds } / diffWins.size,
                    flawlessWins = diffWins.count { it.mistakes == 0 }
                )
            }
        }
    }

    val totalPlayed = remember(breakdown) { breakdown.sumOf { it.gamesPlayed } }
    val totalWon = remember(breakdown) { breakdown.sumOf { it.gamesWon } }
    val winRate = if (totalPlayed == 0) 0 else (totalWon * 100) / totalPlayed
    val bestTime = remember(breakdown) { breakdown.mapNotNull { it.bestTimeSeconds }.minOrNull() }
    val flawlessCount = remember(breakdown) { breakdown.sumOf { it.flawlessWins } }
    val hasAnyStats = totalPlayed > 0 || filteredRecords.isNotEmpty()
    val dateFormatter = remember { SimpleDateFormat("MMM d, yyyy", Locale.getDefault()) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "header") {
                Text(
                    text = stringResource(R.string.stats_title),
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            // Mode filter chips
            item(key = "mode_chips") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GameMode.entries.forEach { mode ->
                        FilterChip(
                            selected = selectedMode == mode,
                            onClick = {
                                selectedMode = mode
                                expandedDifficulty = null
                            },
                            label = { Text(mode.shortName) },
                            modifier = Modifier.testTag("stats_mode_${mode.name.lowercase()}")
                        )
                    }
                }
            }

            if (!hasAnyStats) {
                item(key = "empty") {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.BarChart,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(44.dp)
                            )
                            Text(
                                text = stringResource(R.string.stats_empty_title),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = stringResource(R.string.stats_empty_subtitle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                // Summary KPI Row
                item(key = "kpis") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatsKpiCard(
                            label = stringResource(R.string.stats_games_won),
                            value = totalWon.toString(),
                            modifier = Modifier.weight(1f)
                        )
                        StatsKpiCard(
                            label = stringResource(R.string.stats_win_rate),
                            value = "$winRate%",
                            modifier = Modifier.weight(1f)
                        )
                        StatsKpiCard(
                            label = stringResource(R.string.stats_best_time),
                            value = bestTime?.let { SudokuRepository.formatDuration(it) } ?: "--:--",
                            modifier = Modifier.weight(1f)
                        )
                        StatsKpiCard(
                            label = stringResource(R.string.stats_perfect),
                            value = flawlessCount.toString(),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Per-Difficulty Breakdown Header + Clear Mode action
                item(key = "breakdown_header") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "By Difficulty",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        TextButton(
                            onClick = { pendingClearTarget = ClearHistoryTarget.Mode(selectedMode) },
                            modifier = Modifier.testTag("stats_clear_mode_button")
                        ) {
                            Text(
                                text = "${stringResource(R.string.stats_clear_mode)} ${selectedMode.shortName}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }

                breakdown.forEach { stat ->
                    val diffKey = stat.difficulty.name
                    val diffRecords = recordsByDifficulty[stat.difficulty].orEmpty()
                    val isExpanded = expandedDifficulty == diffKey

                    item(key = "diff_$diffKey") {
                        DifficultyStatCard(
                            stat = stat,
                            records = diffRecords,
                            visibleHistoryCount = if (isExpanded) visibleHistoryCount else HISTORY_PAGE_SIZE,
                            dateFormatter = dateFormatter,
                            expanded = isExpanded,
                            onToggle = {
                                expandedDifficulty = if (isExpanded) null else diffKey
                            },
                            onShowMore = {
                                visibleHistoryCount += HISTORY_PAGE_SIZE
                            },
                            onDeleteRecord = onDeleteRecord,
                            onClearDifficulty = {
                                pendingClearTarget = ClearHistoryTarget.DifficultyTarget(selectedMode, stat.difficulty)
                            }
                        )
                    }
                }
            }

            item(key = "bottom_spacer") { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }

    pendingClearTarget?.let { target ->
        val (title, body) = when (target) {
            is ClearHistoryTarget.Mode -> {
                "Clear ${target.mode.shortName} history?" to
                    "This permanently deletes all ${target.mode.shortName} records, statistics, and best times. You cannot undo this action."
            }
            is ClearHistoryTarget.DifficultyTarget -> {
                "Clear ${target.difficulty.displayName} history?" to
                    "This permanently deletes all ${target.mode.shortName} ${target.difficulty.displayName} records, statistics, and best times. You cannot undo this action."
            }
        }
        AlertDialog(
            onDismissRequest = { pendingClearTarget = null },
            title = { Text(title) },
            text = {
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            dismissButton = {
                TextButton(onClick = { pendingClearTarget = null }) {
                    Text(stringResource(R.string.stats_clear_cancel_action))
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        when (target) {
                            is ClearHistoryTarget.Mode -> {
                                onClearMode(target.mode)
                                expandedDifficulty = null
                            }
                            is ClearHistoryTarget.DifficultyTarget -> {
                                onClearDifficulty(target.mode, target.difficulty)
                                if (expandedDifficulty == target.difficulty.name) {
                                    expandedDifficulty = null
                                }
                            }
                        }
                        pendingClearTarget = null
                    },
                    modifier = Modifier.testTag("stats_clear_confirm_button")
                ) {
                    Text(
                        text = stringResource(R.string.stats_clear_confirm_action),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        )
    }
}

@Composable
private fun StatsKpiCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 14.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFontFamily),
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun DifficultyStatCard(
    stat: DifficultyStats,
    records: List<GameRecordEntity>,
    visibleHistoryCount: Int,
    dateFormatter: SimpleDateFormat,
    expanded: Boolean,
    onToggle: () -> Unit,
    onShowMore: () -> Unit,
    onDeleteRecord: (GameRecordEntity) -> Unit,
    onClearDifficulty: () -> Unit
) {
    val boardColors = LocalSudokuBoardColors.current
    val hasRecords = records.isNotEmpty()
    val diffKey = stat.difficulty.name

    Surface(
        onClick = { if (hasRecords) onToggle() },
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("stats_difficulty_${diffKey.lowercase()}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stat.difficulty.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (stat.flawlessWins > 0) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Flawless wins",
                            tint = boardColors.successAccent,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(
                        text = "${stat.gamesWon}/${stat.gamesPlayed} won",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (hasRecords || stat.gamesPlayed > 0) {
                        TextButton(
                            onClick = onClearDifficulty,
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                            modifier = Modifier.testTag("stats_clear_diff_${diffKey.lowercase()}")
                        ) {
                            Text(
                                text = stringResource(R.string.stats_clear_difficulty),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Best: ${stat.bestTimeSeconds?.let { SudokuRepository.formatDuration(it) } ?: "--:--"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Avg: ${stat.avgTimeSeconds?.let { SudokuRepository.formatDuration(it) } ?: "--:--"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Flawless: ${stat.flawlessWins}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (expanded && hasRecords) {
                val visibleRecords = records.take(visibleHistoryCount)
                val remainingCount = (records.size - visibleRecords.size).coerceAtLeast(0)

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    HistoryTableHeader()
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 280.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(
                            items = visibleRecords,
                            key = { record ->
                                if (record.id != 0L) "rec_${record.id}"
                                else "rec_${diffKey}_${record.completedAtEpochMs}_${record.durationSeconds}_${record.hintsUsed}_${record.mistakes}"
                            }
                        ) { record ->
                            val isBestTime = record.won &&
                                stat.bestTimeSeconds != null &&
                                record.durationSeconds == stat.bestTimeSeconds
                            SwipeableHistoryRecordRow(
                                record = record,
                                isBestTime = isBestTime,
                                dateFormatter = dateFormatter,
                                onDelete = { onDeleteRecord(record) }
                            )
                        }
                        if (remainingCount > 0) {
                            item(key = "show_more_$diffKey") {
                                Box(
                                    modifier = Modifier.fillMaxWidth(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    TextButton(
                                        onClick = onShowMore,
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                        modifier = Modifier.testTag("stats_show_more_${diffKey.lowercase()}")
                                    ) {
                                        Text(
                                            text = stringResource(
                                                R.string.stats_show_more,
                                                remainingCount
                                            ),
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryTableHeader() {
    val headerColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
    val headerStyle = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Date",
            style = headerStyle,
            color = headerColor,
            modifier = Modifier.weight(1.5f)
        )
        Text(
            text = "Time",
            style = headerStyle,
            color = headerColor,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = "Hints",
            style = headerStyle,
            color = headerColor,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(0.75f)
        )
        Text(
            text = "Errors",
            style = headerStyle,
            color = headerColor,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(0.75f)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeableHistoryRecordRow(
    record: GameRecordEntity,
    isBestTime: Boolean,
    dateFormatter: SimpleDateFormat,
    onDelete: () -> Unit
) {
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) {
                onDelete()
                true
            } else {
                false
            }
        }
    )

    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = false,
        enableDismissFromEndToStart = true,
        backgroundContent = {
            val isSwiping = dismissState.dismissDirection == SwipeToDismissBoxValue.EndToStart
            if (isSwiping) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(8.dp)
                        )
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = stringResource(R.string.stats_delete_record),
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(18.dp)
                    )
                }
            } else {
                Spacer(modifier = Modifier.fillMaxSize())
            }
        },
        modifier = Modifier
            .fillMaxWidth()
            .testTag("stats_record_row_${record.id}")
    ) {
        val rowModifier = if (isBestTime) {
            Modifier
                .fillMaxWidth()
                .background(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(6.dp)
                )
                .padding(horizontal = 6.dp, vertical = 4.dp)
        } else {
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp)
        }
        val rowTextColor = if (isBestTime) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        }
        Row(
            modifier = rowModifier,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = dateFormatter.format(Date(record.completedAtEpochMs)),
                style = MaterialTheme.typography.labelSmall,
                color = rowTextColor,
                modifier = Modifier.weight(1.5f)
            )
            Text(
                text = SudokuRepository.formatDuration(record.durationSeconds),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = MonoFontFamily,
                    fontWeight = if (isBestTime) FontWeight.SemiBold else FontWeight.Normal
                ),
                color = rowTextColor,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = record.hintsUsed.toString(),
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                color = rowTextColor,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(0.75f)
            )
            Text(
                text = record.mistakes.toString(),
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                color = rowTextColor,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(0.75f)
            )
        }
    }
}
