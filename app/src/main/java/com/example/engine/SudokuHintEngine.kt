package com.example.engine

object SudokuHintEngine {

    fun computeCandidates(
        board: IntArray,
        mode: GameMode,
        cages: List<KillerCage>,
        inequalities: List<InequalityEdge>
    ): Array<Set<Int>> {
        val cageByCell = HashMap<Int, KillerCage>(81)
        for (cage in cages) {
            for (c in cage.cells) cageByCell[c] = cage
        }

        val edgesByCell = HashMap<Int, MutableList<InequalityEdge>>()
        for (edge in inequalities) {
            edgesByCell.getOrPut(edge.cellA) { mutableListOf() }.add(edge)
            edgesByCell.getOrPut(edge.cellB) { mutableListOf() }.add(edge)
        }

        return Array(81) { idx ->
            if (board[idx] != 0) {
                emptySet()
            } else {
                val used = BooleanArray(10)
                for (peer in BoardUtils.peersOf(idx)) {
                    val v = board[peer]
                    if (v in 1..9) used[v] = true
                }

                // Killer cage duplicate & sum constraints
                var minAllowed = 1
                var maxAllowed = 9
                if (mode == GameMode.KILLER) {
                    val cage = cageByCell[idx]
                    if (cage != null) {
                        var filledSum = 0
                        var emptyCount = 0
                        for (c in cage.cells) {
                            val v = board[c]
                            if (v in 1..9) {
                                used[v] = true
                                filledSum += v
                            } else {
                                emptyCount++
                            }
                        }
                        val remaining = cage.sum - filledSum
                        if (emptyCount == 1) {
                            minAllowed = remaining
                            maxAllowed = remaining
                        } else if (emptyCount > 1) {
                            val minOther = (emptyCount - 1) * emptyCount / 2
                            val maxOther = (emptyCount - 1) * (19 - emptyCount) / 2
                            minAllowed = maxOf(minAllowed, remaining - maxOther)
                            maxAllowed = minOf(maxAllowed, remaining - minOther)
                        }
                    }
                }

                // Greater-than adjacent filled cell constraints
                if (mode == GameMode.GREATER_THAN) {
                    val edges = edgesByCell[idx].orEmpty()
                    for (edge in edges) {
                        if (edge.cellA == idx) {
                            val other = board[edge.cellB]
                            if (other != 0) {
                                if (edge.aGreaterThanB) {
                                    minAllowed = maxOf(minAllowed, other + 1)
                                } else {
                                    maxAllowed = minOf(maxAllowed, other - 1)
                                }
                            } else {
                                // Even if empty, a > b means a >= 2; a < b means a <= 8
                                if (edge.aGreaterThanB) {
                                    minAllowed = maxOf(minAllowed, 2)
                                } else {
                                    maxAllowed = minOf(maxAllowed, 8)
                                }
                            }
                        } else {
                            val other = board[edge.cellA]
                            if (other != 0) {
                                if (edge.aGreaterThanB) {
                                    maxAllowed = minOf(maxAllowed, other - 1)
                                } else {
                                    minAllowed = maxOf(minAllowed, other + 1)
                                }
                            } else {
                                if (edge.aGreaterThanB) {
                                    maxAllowed = minOf(maxAllowed, 8)
                                } else {
                                    minAllowed = maxOf(minAllowed, 2)
                                }
                            }
                        }
                    }
                }

                buildSet {
                    for (d in 1..9) {
                        if (!used[d] && d in minAllowed..maxAllowed) add(d)
                    }
                }
            }
        }
    }

    fun findNextHint(
        board: IntArray,
        solution: IntArray,
        notes: List<Set<Int>>,
        mode: GameMode,
        cages: List<KillerCage>,
        inequalities: List<InequalityEdge>
    ): SudokuHint? {
        // 1. Check for wrong user entries first
        for (i in 0 until 81) {
            if (board[i] != 0 && board[i] != solution[i]) {
                val conflictingPeers = BoardUtils.peersOf(i).filter { board[it] == board[i] }.toSet()
                return SudokuHint(
                    techniqueName = "Conflict Check",
                    stepOneTitle = "Check ${BoardUtils.cellLabel(i)}",
                    stepOneExplanation = "The digit ${board[i]} in ${BoardUtils.cellLabel(i)} does not fit the valid solution and blocks future deductions.",
                    stepTwoExplanation = "Replace ${board[i]} in ${BoardUtils.cellLabel(i)} with ${solution[i]} to get back on track.",
                    targetCell = i,
                    suggestedDigit = solution[i],
                    focusCells = conflictingPeers,
                    isErrorFix = true
                )
            }
        }

        val candidates = computeCandidates(board, mode, cages, inequalities)

        // 2. Killer Cage Last Empty Cell Deduction
        if (mode == GameMode.KILLER) {
            for (cage in cages) {
                val emptyCells = cage.cells.filter { board[it] == 0 }
                if (emptyCells.size == 1) {
                    val target = emptyCells.first()
                    val currentSum = cage.cells.sumOf { board[it] }
                    val needed = cage.sum - currentSum
                    if (needed in 1..9) {
                        val filledPeers = cage.cells.filter { it != target }.toSet()
                        return SudokuHint(
                            techniqueName = "Killer Cage Sum",
                            stepOneTitle = "Inspect Cage (${cage.sum})",
                            stepOneExplanation = "This cage totals ${cage.sum} and already adds up to $currentSum across its filled cells, leaving only ${BoardUtils.cellLabel(target)} empty.",
                            stepTwoExplanation = "Subtracting $currentSum from ${cage.sum} leaves $needed. Place $needed in ${BoardUtils.cellLabel(target)}.",
                            targetCell = target,
                            suggestedDigit = needed,
                            focusCells = filledPeers
                        )
                    }
                }
            }
        }

        // 3. Greater-Than Direct Squeeze Deduction
        if (mode == GameMode.GREATER_THAN) {
            for (i in 0 until 81) {
                if (board[i] != 0) continue
                val cands = candidates[i]
                if (cands.size == 1) {
                    val digit = cands.first()
                    val classicUsed = BoardUtils.peersOf(i).map { board[it] }.filter { it != 0 }.toSet()
                    if ((1..9).count { it !in classicUsed } > 1) {
                        val adjEdges = inequalities.filter { it.cellA == i || it.cellB == i }
                        val neighborCells = adjEdges.map { if (it.cellA == i) it.cellB else it.cellA }.toSet()
                        return SudokuHint(
                            techniqueName = "Inequality Squeeze",
                            stepOneTitle = "Follow Signs at ${BoardUtils.cellLabel(i)}",
                            stepOneExplanation = "Look at the inequality signs touching ${BoardUtils.cellLabel(i)} together with its row, column, and box digits. Only one number satisfies every sign.",
                            stepTwoExplanation = "Every other candidate violates either an inequality sign or a peer digit, forcing $digit into ${BoardUtils.cellLabel(i)}.",
                            targetCell = i,
                            suggestedDigit = digit,
                            focusCells = neighborCells
                        )
                    }
                }
            }
        }

        // 4. Naked Single
        for (i in 0 until 81) {
            if (board[i] == 0 && candidates[i].size == 1) {
                val digit = candidates[i].first()
                val eliminators = BoardUtils.peersOf(i).filter { board[it] != 0 }.toSet()
                val proof = explainBlockedDigits(board, i, digit)
                return SudokuHint(
                    techniqueName = "Naked Single",
                    stepOneTitle = "Focus on ${BoardUtils.cellLabel(i)}",
                    stepOneExplanation = "Check every digit already placed in Row ${BoardUtils.rowOf(i) + 1}, Column ${BoardUtils.colOf(i) + 1}, and Box ${BoardUtils.boxOf(i) + 1}. Eight digits are already eliminated for ${BoardUtils.cellLabel(i)}.",
                    stepTwoExplanation = "$proof Only $digit remains, so place $digit in ${BoardUtils.cellLabel(i)}.",
                    targetCell = i,
                    suggestedDigit = digit,
                    focusCells = eliminators
                )
            }
        }

        // 5. Hidden Single (Box, Row, Column)
        findHiddenSingle(board, candidates)?.let { return it }

        // 6. Pointing Pair / Box-Line Reduction (if it eliminates user notes or simplifies)
        findPointingPair(board, candidates, notes)?.let { return it }

        // 7. Naked Pair (if it eliminates user notes)
        findNakedPair(board, candidates, notes)?.let { return it }

        // 8. Forcing Chain (prove why wrong candidates lead to a direct contradiction)
        findForcingChainHint(board, solution, candidates, mode, cages, inequalities)?.let { return it }

        // 9. Guided deduction fallback (most constrained empty cell with explicit peer summary)
        val bestEmpty = (0 until 81)
            .filter { board[it] == 0 }
            .minByOrNull { candidates[it].size.takeIf { s -> s > 0 } ?: 10 }
            ?: return null

        val digit = solution[bestEmpty]
        val contextPeers = BoardUtils.peersOf(bestEmpty).filter { board[it] != 0 }.toSet()
        val candsText = candidates[bestEmpty].sorted().joinToString(", ")
        val wrongCands = candidates[bestEmpty].filter { it != digit }.sorted()
        val wrongText = if (wrongCands.isNotEmpty()) wrongCands.joinToString(", ") else "other digits"
        val peerSummary = explainBlockedDigits(board, bestEmpty, digit)
        return SudokuHint(
            techniqueName = "Guided Deduction",
            stepOneTitle = "Narrow Down ${BoardUtils.cellLabel(bestEmpty)}",
            stepOneExplanation = "Cell ${BoardUtils.cellLabel(bestEmpty)} is one of the tightest spots on the board with candidates {$candsText}. Trace how each candidate interacts with its peers.",
            stepTwoExplanation = "$peerSummary Testing {$wrongText} in ${BoardUtils.cellLabel(bestEmpty)} forces a contradiction in a later step, so place $digit in ${BoardUtils.cellLabel(bestEmpty)}.",
            targetCell = bestEmpty,
            suggestedDigit = digit,
            focusCells = contextPeers
        )
    }

    private fun explainBlockedDigits(board: IntArray, targetCell: Int, keepDigit: Int): String {
        val blockers = mutableListOf<String>()
        val seenDigits = HashSet<Int>()
        for (d in 1..9) {
            if (d == keepDigit) continue
            val peer = BoardUtils.peersOf(targetCell).firstOrNull { board[it] == d }
            if (peer != null && seenDigits.add(d)) {
                blockers.add("$d (${BoardUtils.cellLabel(peer)})")
            }
        }
        return if (blockers.isNotEmpty()) {
            "Peers already eliminate ${blockers.joinToString(", ")}."
        } else {
            "Its row, column, and box eliminate all other digits."
        }
    }

    private fun explainHiddenSingleBlockers(
        board: IntArray,
        unitCells: List<Int>,
        targetCell: Int,
        digit: Int
    ): String {
        val reasons = mutableListOf<String>()
        val otherEmpty = unitCells.filter { it != targetCell && board[it] == 0 }
        for (cell in otherEmpty) {
            val blocker = BoardUtils.peersOf(cell).firstOrNull { board[it] == digit }
            if (blocker != null) {
                reasons.add("${BoardUtils.cellLabel(cell)} by $digit at ${BoardUtils.cellLabel(blocker)}")
            }
            if (reasons.size >= 3) break
        }
        if (reasons.isEmpty()) return ""
        val extra = if (otherEmpty.size > reasons.size) ", and the remaining squares are also blocked" else ""
        return "Blocked: ${reasons.joinToString("; ")}$extra. "
    }

    private data class ChainProof(
        val wrongDigit: Int,
        val steps: List<Pair<Int, Int>>, // (cell, digit)
        val contradiction: String,
        val involvedCells: Set<Int>
    )

    private fun findForcingChainHint(
        board: IntArray,
        solution: IntArray,
        candidates: Array<Set<Int>>,
        mode: GameMode,
        cages: List<KillerCage>,
        inequalities: List<InequalityEdge>
    ): SudokuHint? {
        if (mode != GameMode.CLASSIC) return null
        val emptyCells = (0 until 81)
            .filter { board[it] == 0 && candidates[it].size >= 2 }
            .sortedBy { candidates[it].size }
            .take(10)

        var bestCell = -1
        var bestProofs: List<ChainProof> = emptyList()
        var bestScore = Int.MAX_VALUE

        for (cell in emptyCells) {
            val correctDigit = solution[cell]
            val wrongDigits = candidates[cell].filter { it != correctDigit }.sorted()
            if (wrongDigits.isEmpty()) continue

            val proofs = mutableListOf<ChainProof>()
            var allProven = true
            for (wrong in wrongDigits) {
                val proof = propagateContradiction(board, cell, wrong, mode, cages, inequalities)
                if (proof == null) {
                    allProven = false
                    break
                }
                proofs.add(proof)
            }
            if (allProven) {
                val totalSteps = proofs.sumOf { it.steps.size }
                val score = wrongDigits.size * 10 + totalSteps
                if (score < bestScore) {
                    bestScore = score
                    bestCell = cell
                    bestProofs = proofs
                }
            }
        }

        if (bestCell == -1 || bestProofs.isEmpty()) return null
        val correctDigit = solution[bestCell]
        val candsText = candidates[bestCell].sorted().joinToString(", ")
        val targetLabel = BoardUtils.cellLabel(bestCell)

        val focusCells = buildSet {
            addAll(BoardUtils.peersOf(bestCell).filter { board[it] != 0 })
            bestProofs.forEach { addAll(it.involvedCells) }
        }

        val proofText = bestProofs.joinToString(" ") { proof ->
            val chainSummary = if (proof.steps.isNotEmpty()) {
                val shown = proof.steps.take(4).joinToString(" → ") { (c, d) ->
                    "${BoardUtils.cellLabel(c)}=$d"
                }
                val more = if (proof.steps.size > 4) " → ..." else ""
                "If $targetLabel=${proof.wrongDigit}, forced moves give $shown$more, which leaves ${proof.contradiction}."
            } else {
                "If $targetLabel=${proof.wrongDigit}, ${proof.contradiction}."
            }
            chainSummary
        }

        return SudokuHint(
            techniqueName = "Forcing Chain",
            stepOneTitle = "Test Candidates in $targetLabel",
            stepOneExplanation = "Cell $targetLabel has candidates {$candsText}. Try assuming each digit other than $correctDigit and follow the forced placements to see if a conflict appears.",
            stepTwoExplanation = "$proofText Therefore $targetLabel must be $correctDigit.",
            targetCell = bestCell,
            suggestedDigit = correctDigit,
            focusCells = focusCells
        )
    }

    private fun propagateContradiction(
        originalBoard: IntArray,
        testCell: Int,
        testDigit: Int,
        mode: GameMode,
        cages: List<KillerCage>,
        inequalities: List<InequalityEdge>
    ): ChainProof? {
        val sim = originalBoard.copyOf()
        sim[testCell] = testDigit
        val steps = mutableListOf<Pair<Int, Int>>()
        val involved = mutableSetOf(testCell)

        repeat(16) {
            val cands = computeCandidates(sim, mode, cages, inequalities)

            // Check empty cell with zero candidates
            for (i in 0 until 81) {
                if (sim[i] == 0 && cands[i].isEmpty()) {
                    involved.add(i)
                    return ChainProof(
                        wrongDigit = testDigit,
                        steps = steps,
                        contradiction = "${BoardUtils.cellLabel(i)} with no valid candidates",
                        involvedCells = involved
                    )
                }
            }

            // Check unit with no spot for a missing digit
            for (unitIdx in 0 until 9) {
                val units = listOf(
                    "Row ${unitIdx + 1}" to BoardUtils.rowCells(unitIdx),
                    "Column ${unitIdx + 1}" to BoardUtils.colCells(unitIdx),
                    "Box ${unitIdx + 1}" to BoardUtils.boxCells(unitIdx)
                )
                for ((unitName, cells) in units) {
                    for (d in 1..9) {
                        if (cells.any { sim[it] == d }) continue
                        if (cells.none { sim[it] == 0 && d in cands[it] }) {
                            return ChainProof(
                                wrongDigit = testDigit,
                                steps = steps,
                                contradiction = "no valid spot for $d in $unitName",
                                involvedCells = involved
                            )
                        }
                    }
                }
            }

            // Propagate one Naked Single
            val nakedIdx = (0 until 81).firstOrNull { sim[it] == 0 && cands[it].size == 1 }
            if (nakedIdx != null) {
                val d = cands[nakedIdx].first()
                sim[nakedIdx] = d
                steps.add(nakedIdx to d)
                involved.add(nakedIdx)
                return@repeat
            }

            // Propagate one Hidden Single (box, row, col)
            var foundHidden = false
            outer@ for (unitIdx in 0 until 9) {
                val unitCellLists = listOf(
                    BoardUtils.boxCells(unitIdx),
                    BoardUtils.rowCells(unitIdx),
                    BoardUtils.colCells(unitIdx)
                )
                for (cells in unitCellLists) {
                    for (d in 1..9) {
                        if (cells.any { sim[it] == d }) continue
                        val spots = cells.filter { sim[it] == 0 && d in cands[it] }
                        if (spots.size == 1) {
                            val target = spots.first()
                            sim[target] = d
                            steps.add(target to d)
                            involved.add(target)
                            foundHidden = true
                            break@outer
                        }
                    }
                }
            }

            if (!foundHidden) return null
        }

        return null
    }

    private fun findHiddenSingle(
        board: IntArray,
        candidates: Array<Set<Int>>
    ): SudokuHint? {
        // Boxes first (most intuitive for humans)
        for (box in 0 until 9) {
            val cells = BoardUtils.boxCells(box)
            for (d in 1..9) {
                val spots = cells.filter { board[it] == 0 && d in candidates[it] }
                if (spots.size == 1) {
                    val target = spots.first()
                    val blockers = cells.flatMap { c ->
                        if (c == target || board[c] != 0) emptyList()
                        else BoardUtils.peersOf(c).filter { board[it] == d }
                    }.toSet()
                    val proof = explainHiddenSingleBlockers(board, cells, target, d)
                    return SudokuHint(
                        techniqueName = "Hidden Single (Box)",
                        stepOneTitle = "Scan Box ${box + 1} for $d",
                        stepOneExplanation = "Look at every empty square inside Box ${box + 1}. Existing ${d}s in neighboring rows and columns block all other squares.",
                        stepTwoExplanation = "${proof}${BoardUtils.cellLabel(target)} is the only square in Box ${box + 1} that can hold $d.",
                        targetCell = target,
                        suggestedDigit = d,
                        focusCells = blockers + cells.filter { it != target && board[it] == 0 }
                    )
                }
            }
        }

        // Rows
        for (row in 0 until 9) {
            val cells = BoardUtils.rowCells(row)
            for (d in 1..9) {
                val spots = cells.filter { board[it] == 0 && d in candidates[it] }
                if (spots.size == 1) {
                    val target = spots.first()
                    val blockers = cells.flatMap { c ->
                        if (c == target || board[c] != 0) emptyList()
                        else BoardUtils.peersOf(c).filter { board[it] == d }
                    }.toSet()
                    val proof = explainHiddenSingleBlockers(board, cells, target, d)
                    return SudokuHint(
                        techniqueName = "Hidden Single (Row)",
                        stepOneTitle = "Scan Row ${row + 1} for $d",
                        stepOneExplanation = "Trace where the digit $d can legally sit across Row ${row + 1}. Columns and boxes rule out every square except one.",
                        stepTwoExplanation = "${proof}Only ${BoardUtils.cellLabel(target)} can contain $d in Row ${row + 1}.",
                        targetCell = target,
                        suggestedDigit = d,
                        focusCells = blockers
                    )
                }
            }
        }

        // Columns
        for (col in 0 until 9) {
            val cells = BoardUtils.colCells(col)
            for (d in 1..9) {
                val spots = cells.filter { board[it] == 0 && d in candidates[it] }
                if (spots.size == 1) {
                    val target = spots.first()
                    val blockers = cells.flatMap { c ->
                        if (c == target || board[c] != 0) emptyList()
                        else BoardUtils.peersOf(c).filter { board[it] == d }
                    }.toSet()
                    val proof = explainHiddenSingleBlockers(board, cells, target, d)
                    return SudokuHint(
                        techniqueName = "Hidden Single (Column)",
                        stepOneTitle = "Scan Column ${col + 1} for $d",
                        stepOneExplanation = "Check every empty square down Column ${col + 1} for digit $d. Rows and boxes eliminate all but one spot.",
                        stepTwoExplanation = "${proof}${BoardUtils.cellLabel(target)} is the only valid square for $d in Column ${col + 1}.",
                        targetCell = target,
                        suggestedDigit = d,
                        focusCells = blockers
                    )
                }
            }
        }

        return null
    }

    private fun findPointingPair(
        board: IntArray,
        candidates: Array<Set<Int>>,
        notes: List<Set<Int>>
    ): SudokuHint? {
        for (box in 0 until 9) {
            val boxCells = BoardUtils.boxCells(box)
            for (d in 1..9) {
                val spots = boxCells.filter { board[it] == 0 && d in candidates[it] }
                if (spots.size !in 2..3) continue

                val rows = spots.map { BoardUtils.rowOf(it) }.distinct()
                if (rows.size == 1) {
                    val r = rows.first()
                    val affected = BoardUtils.rowCells(r)
                        .filter { it !in spots && board[it] == 0 && d in notes[it] }
                    if (affected.isNotEmpty()) {
                        return SudokuHint(
                            techniqueName = "Pointing Pair",
                            stepOneTitle = "Locked $d in Box ${box + 1}",
                            stepOneExplanation = "Inside Box ${box + 1}, digit $d can only appear in Row ${r + 1}. That locks $d out of the rest of Row ${r + 1}.",
                            stepTwoExplanation = "Remove note $d from ${affected.joinToString { BoardUtils.cellLabel(it) }}.",
                            targetCell = affected.first(),
                            suggestedDigit = 0,
                            eliminateCandidates = affected.associateWith { setOf(d) },
                            focusCells = spots.toSet()
                        )
                    }
                }

                val cols = spots.map { BoardUtils.colOf(it) }.distinct()
                if (cols.size == 1) {
                    val c = cols.first()
                    val affected = BoardUtils.colCells(c)
                        .filter { it !in spots && board[it] == 0 && d in notes[it] }
                    if (affected.isNotEmpty()) {
                        return SudokuHint(
                            techniqueName = "Pointing Pair",
                            stepOneTitle = "Locked $d in Box ${box + 1}",
                            stepOneExplanation = "Inside Box ${box + 1}, digit $d is restricted to Column ${c + 1}, eliminating $d from the rest of Column ${c + 1}.",
                            stepTwoExplanation = "Remove note $d from ${affected.joinToString { BoardUtils.cellLabel(it) }}.",
                            targetCell = affected.first(),
                            suggestedDigit = 0,
                            eliminateCandidates = affected.associateWith { setOf(d) },
                            focusCells = spots.toSet()
                        )
                    }
                }
            }
        }
        return null
    }

    private fun findNakedPair(
        board: IntArray,
        candidates: Array<Set<Int>>,
        notes: List<Set<Int>>
    ): SudokuHint? {
        val units = buildList {
            for (i in 0 until 9) {
                add("Row ${i + 1}" to BoardUtils.rowCells(i))
                add("Column ${i + 1}" to BoardUtils.colCells(i))
                add("Box ${i + 1}" to BoardUtils.boxCells(i))
            }
        }

        for ((unitName, unitCells) in units) {
            val pairCells = unitCells.filter { board[it] == 0 && candidates[it].size == 2 }
            for (a in 0 until pairCells.size) {
                for (b in a + 1 until pairCells.size) {
                    val c1 = pairCells[a]
                    val c2 = pairCells[b]
                    if (candidates[c1] == candidates[c2]) {
                        val pair = candidates[c1]
                        val affected = unitCells.filter { cell ->
                            cell != c1 && cell != c2 && board[cell] == 0 && notes[cell].any { it in pair }
                        }
                        if (affected.isNotEmpty()) {
                            val pairText = pair.sorted().joinToString(" & ")
                            return SudokuHint(
                                techniqueName = "Naked Pair",
                                stepOneTitle = "Pair {$pairText} in $unitName",
                                stepOneExplanation = "${BoardUtils.cellLabel(c1)} and ${BoardUtils.cellLabel(c2)} can only hold $pairText, so no other square in $unitName can take either digit.",
                                stepTwoExplanation = "Eliminate $pairText from the notes of ${affected.joinToString { BoardUtils.cellLabel(it) }}.",
                                targetCell = affected.first(),
                                suggestedDigit = 0,
                                eliminateCandidates = affected.associateWith { pair },
                                focusCells = setOf(c1, c2)
                            )
                        }
                    }
                }
            }
        }
        return null
    }
}
