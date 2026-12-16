package com.example.chess

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

enum class EngineProfile(val displayName: String) {
    CLASSICAL("Classical Engine"),
    AGGRESSIVE("Aggressive Engine")
}

data class SearchOutput(
    val bestMove: String?,
    val candidates: List<HumanLikeEngine.EngineCandidate>,
    val depthReached: Int,
    val nodesSearched: Long,
    val engineLabel: String
)

/**
 * Pure Kotlin MultiPV alpha-beta chess engine with iterative deepening, quiescence search,
 * MVV-LVA move ordering, and dual evaluation profiles:
 * - CLASSICAL: balanced positional + tactical play
 * - AGGRESSIVE: Patricia-inspired king-attack, open-file, forward pressure & check bonus
 */
class SearchEngine {
    companion object {
        private const val INF = 100_000
        private const val MATE_THRESHOLD = 28_000

        private fun pieceValue(ch: Char): Int = when (ch.lowercaseChar()) {
            'p' -> 100
            'n' -> 320
            'b' -> 335
            'r' -> 500
            'q' -> 900
            'k' -> 20000
            else -> 0
        }

        // Piece-Square Tables (from White's perspective, index 0 = a8 ... 63 = h1)
        private val PAWN_PST = intArrayOf(
            0, 0, 0, 0, 0, 0, 0, 0,
            50, 50, 50, 50, 50, 50, 50, 50,
            12, 12, 22, 32, 32, 22, 12, 12,
            5, 5, 12, 26, 26, 12, 5, 5,
            0, 0, 4, 24, 24, 4, 0, 0,
            5, -4, -8, 2, 2, -8, -4, 5,
            5, 10, 10, -20, -20, 10, 10, 5,
            0, 0, 0, 0, 0, 0, 0, 0
        )

        private val KNIGHT_PST = intArrayOf(
            -50, -40, -30, -30, -30, -30, -40, -50,
            -40, -20, 0, 5, 5, 0, -20, -40,
            -30, 5, 14, 18, 18, 14, 5, -30,
            -30, 6, 18, 24, 24, 18, 6, -30,
            -30, 4, 16, 22, 22, 16, 4, -30,
            -30, 5, 12, 15, 15, 12, 5, -30,
            -40, -20, 0, 5, 5, 0, -20, -40,
            -50, -40, -30, -30, -30, -30, -40, -50
        )

        private val BISHOP_PST = intArrayOf(
            -20, -10, -10, -10, -10, -10, -10, -20,
            -10, 4, 0, 0, 0, 0, 4, -10,
            -10, 8, 10, 12, 12, 10, 8, -10,
            -10, 4, 12, 16, 16, 12, 4, -10,
            -10, 8, 10, 16, 16, 10, 8, -10,
            -10, 10, 12, 12, 12, 12, 10, -10,
            -10, 6, 0, 0, 0, 0, 6, -10,
            -20, -10, -10, -10, -10, -10, -10, -20
        )

        private val ROOK_PST = intArrayOf(
            0, 0, 2, 6, 6, 2, 0, 0,
            8, 14, 14, 14, 14, 14, 14, 8,
            -5, 0, 0, 0, 0, 0, 0, -5,
            -5, 0, 0, 0, 0, 0, 0, -5,
            -5, 0, 0, 0, 0, 0, 0, -5,
            -5, 0, 0, 0, 0, 0, 0, -5,
            -5, 0, 0, 0, 0, 0, 0, -5,
            0, 0, 2, 8, 8, 2, 0, 0
        )

        private val QUEEN_PST = intArrayOf(
            -20, -10, -10, -5, -5, -10, -10, -20,
            -10, 0, 0, 0, 0, 0, 0, -10,
            -10, 0, 6, 6, 6, 6, 0, -10,
            -5, 0, 6, 8, 8, 6, 0, -5,
            0, 0, 6, 8, 8, 6, 0, -5,
            -10, 4, 6, 6, 6, 6, 0, -10,
            -10, 0, 4, 0, 0, 0, 0, -10,
            -20, -10, -10, -5, -5, -10, -10, -20
        )

        private val KING_MID_PST = intArrayOf(
            -30, -40, -40, -50, -50, -40, -40, -30,
            -30, -40, -40, -50, -50, -40, -40, -30,
            -30, -40, -40, -50, -50, -40, -40, -30,
            -30, -40, -40, -50, -50, -40, -40, -30,
            -20, -30, -30, -40, -40, -30, -30, -20,
            -10, -20, -20, -20, -20, -20, -20, -10,
            20, 20, 0, 0, 0, 0, 20, 20,
            20, 32, 10, 0, 0, 10, 32, 20
        )

        private val KING_END_PST = intArrayOf(
            -40, -30, -20, -15, -15, -20, -30, -40,
            -25, -10, 0, 5, 5, 0, -10, -25,
            -20, 0, 15, 22, 22, 15, 0, -20,
            -15, 5, 22, 30, 30, 22, 5, -15,
            -15, 5, 22, 30, 30, 22, 5, -15,
            -20, 0, 15, 22, 22, 15, 0, -20,
            -25, -10, 0, 5, 5, 0, -10, -25,
            -40, -25, -20, -15, -15, -20, -25, -40
        )
    }

    private var nodes: Long = 0L
    private var deadlineMs: Long = 0L
    private var aborted: Boolean = false

    suspend fun analyze(
        pos: ChessCore.ChessPosition,
        movetimeMs: Long,
        multiPv: Int,
        profile: EngineProfile = EngineProfile.CLASSICAL
    ): SearchOutput = withContext(Dispatchers.Default) {
        val legal = ChessCore.generateLegalMoves(pos)
        if (legal.isEmpty()) {
            return@withContext SearchOutput(null, emptyList(), 0, 0L, profile.displayName)
        }

        nodes = 0L
        aborted = false
        val budget = movetimeMs.coerceIn(150L, 4500L)
        deadlineMs = System.currentTimeMillis() + budget

        val wantPv = multiPv.coerceIn(1, legal.size)
        val orderedRoot = orderMoves(pos, legal).toMutableList()

        // Keep score per root move across iterative deepening depths
        val scores = HashMap<String, Int>(orderedRoot.size * 2)
        val pvLines = HashMap<String, List<String>>(orderedRoot.size * 2)
        var completedDepth = 0

        val maxDepth = if (budget >= 3000L) 6 else if (budget >= 1000L) 5 else 4
        val aggressive = profile == EngineProfile.AGGRESSIVE

        for (depth in 1..maxDepth) {
            coroutineContext.ensureActive()
            if (depth > 1 && System.currentTimeMillis() >= deadlineMs) break

            val depthScores = HashMap<String, Int>(orderedRoot.size * 2)
            val depthPvs = HashMap<String, List<String>>(orderedRoot.size * 2)
            var finishedAllRoot = true

            // Sort root moves by previous iteration's score
            if (scores.isNotEmpty()) {
                orderedRoot.sortByDescending { scores[it.toUci()] ?: -INF }
            }

            for (mv in orderedRoot) {
                if (depth > 1 && System.currentTimeMillis() >= deadlineMs) {
                    finishedAllRoot = false
                    break
                }
                val uci = mv.toUci()
                val next = ChessCore.applyMove(pos, mv)
                val pvChild = ArrayList<String>(depth)
                val rawScore = -negamax(next, depth - 1, -INF, INF, 1, aggressive, pvChild)
                if (aborted && depth > 1) {
                    finishedAllRoot = false
                    break
                }
                var adjusted = rawScore
                // In Aggressive mode, give tactical initiative bonus to checks & forward attacks
                if (aggressive && abs(rawScore) < MATE_THRESHOLD) {
                    if (ChessCore.kingAttacked(next.board, next.turn)) adjusted += 28
                    if (pos.board[mv.to] != '.') adjusted += 12
                }
                depthScores[uci] = adjusted
                depthPvs[uci] = buildList {
                    add(uci)
                    addAll(pvChild)
                }
            }

            if (finishedAllRoot || depth == 1) {
                scores.putAll(depthScores)
                pvLines.putAll(depthPvs)
                completedDepth = depth
                // Stop early if we found a forced mate in 1 or 2 at full depth
                val topScore = scores.values.maxOrNull() ?: 0
                if (topScore >= HumanLikeEngine.MATE_SCORE - 4 && wantPv == 1) break
            } else {
                // Keep partial improvements only if we didn't finish nothing
                if (completedDepth == 0) {
                    scores.putAll(depthScores)
                    pvLines.putAll(depthPvs)
                    completedDepth = 1
                }
                break
            }
        }

        val sorted = orderedRoot
            .map { mv ->
                val uci = mv.toUci()
                val sc = scores[uci] ?: 0
                val pv = pvLines[uci] ?: listOf(uci)
                toCandidate(uci, sc, pv, completedDepth)
            }
            .sortedByDescending { HumanLikeEngine.lineScore(it) }
            .take(wantPv)

        SearchOutput(
            bestMove = sorted.firstOrNull()?.move,
            candidates = sorted,
            depthReached = completedDepth,
            nodesSearched = nodes,
            engineLabel = profile.displayName
        )
    }

    private fun toCandidate(
        uci: String,
        score: Int,
        pv: List<String>,
        depth: Int
    ): HumanLikeEngine.EngineCandidate {
        return if (abs(score) >= MATE_THRESHOLD) {
            val plies = (HumanLikeEngine.MATE_SCORE - abs(score)).coerceAtLeast(1)
            val mateMoves = ((plies + 1) / 2).coerceAtLeast(1)
            HumanLikeEngine.EngineCandidate(
                move = uci,
                cp = null,
                mate = if (score > 0) mateMoves else -mateMoves,
                pv = pv,
                depth = depth
            )
        } else {
            HumanLikeEngine.EngineCandidate(
                move = uci,
                cp = score,
                mate = null,
                pv = pv,
                depth = depth
            )
        }
    }

    private fun negamax(
        pos: ChessCore.ChessPosition,
        depth: Int,
        alphaIn: Int,
        beta: Int,
        ply: Int,
        aggressive: Boolean,
        pvOut: MutableList<String>?
    ): Int {
        nodes++
        if ((nodes and 1023L) == 0L && System.currentTimeMillis() >= deadlineMs) {
            aborted = true
            return 0
        }

        val legal = ChessCore.generateLegalMoves(pos)
        if (legal.isEmpty()) {
            return if (ChessCore.kingAttacked(pos.board, pos.turn)) {
                -(HumanLikeEngine.MATE_SCORE - ply)
            } else {
                0
            }
        }

        if (depth <= 0) {
            return quiescence(pos, alphaIn, beta, 0, aggressive)
        }

        val ordered = orderMoves(pos, legal)
        var alpha = alphaIn
        var bestScore = -INF
        val childPv = if (pvOut != null) ArrayList<String>(depth) else null

        for (mv in ordered) {
            childPv?.clear()
            val next = ChessCore.applyMove(pos, mv)
            val score = -negamax(next, depth - 1, -beta, -alpha, ply + 1, aggressive, childPv)
            if (aborted) return 0
            if (score > bestScore) {
                bestScore = score
                if (score > alpha) {
                    alpha = score
                    if (pvOut != null) {
                        pvOut.clear()
                        pvOut.add(mv.toUci())
                        if (childPv != null) pvOut.addAll(childPv)
                    }
                    if (alpha >= beta) break
                }
            }
        }
        return bestScore
    }

    private fun quiescence(
        pos: ChessCore.ChessPosition,
        alphaIn: Int,
        beta: Int,
        qDepth: Int,
        aggressive: Boolean
    ): Int {
        nodes++
        if ((nodes and 1023L) == 0L && System.currentTimeMillis() >= deadlineMs) {
            aborted = true
            return 0
        }

        val standPat = evaluate(pos, aggressive)
        if (standPat >= beta) return beta
        var alpha = max(alphaIn, standPat)
        if (qDepth >= 4) return alpha

        val tactical = ChessCore.generateLegalMoves(pos).filter { mv ->
            pos.board[mv.to] != '.' || mv.promo != '\u0000'
        }
        if (tactical.isEmpty()) return alpha

        val ordered = orderMoves(pos, tactical)
        for (mv in ordered) {
            val next = ChessCore.applyMove(pos, mv)
            val score = -quiescence(next, -beta, -alpha, qDepth + 1, aggressive)
            if (aborted) return 0
            if (score >= beta) return beta
            if (score > alpha) alpha = score
        }
        return alpha
    }

    private fun orderMoves(pos: ChessCore.ChessPosition, moves: List<ChessCore.UciMove>): List<ChessCore.UciMove> {
        val board = pos.board
        return moves.sortedByDescending { mv ->
            var score = 0
            val victim = board[mv.to]
            val attacker = board[mv.from]
            if (victim != '.') {
                score += 10 * pieceValue(victim) - pieceValue(attacker)
            }
            if (mv.promo != '\u0000') {
                score += pieceValue(mv.promo) * 8
            }
            if ((attacker == 'K' || attacker == 'k') && abs(ChessCore.fileOf(mv.to) - ChessCore.fileOf(mv.from)) == 2) {
                score += 180
            }
            score
        }
    }

    private fun evaluate(pos: ChessCore.ChessPosition, aggressive: Boolean): Int {
        val board = pos.board
        var score = 0
        var whiteNonPawn = 0
        var blackNonPawn = 0
        var whiteBishops = 0
        var blackBishops = 0
        var wkIdx = -1
        var bkIdx = -1

        for (i in 0 until 64) {
            val pc = board[i]
            if (pc == '.') continue
            when (pc) {
                'K' -> wkIdx = i
                'k' -> bkIdx = i
                'B' -> { whiteBishops++; whiteNonPawn += 335 }
                'b' -> { blackBishops++; blackNonPawn += 335 }
                'N' -> whiteNonPawn += 320
                'n' -> blackNonPawn += 320
                'R' -> whiteNonPawn += 500
                'r' -> blackNonPawn += 500
                'Q' -> whiteNonPawn += 900
                'q' -> blackNonPawn += 900
            }
        }
        val endgame = (whiteNonPawn + blackNonPawn) < 2600
        val wkFile = if (wkIdx >= 0) ChessCore.fileOf(wkIdx) else 4
        val wkRank = if (wkIdx >= 0) ChessCore.rankOf(wkIdx) else 0
        val bkFile = if (bkIdx >= 0) ChessCore.fileOf(bkIdx) else 4
        val bkRank = if (bkIdx >= 0) ChessCore.rankOf(bkIdx) else 7

        for (i in 0 until 64) {
            val pc = board[i]
            if (pc == '.') continue
            val isWhite = pc.isUpperCase()
            val pstIdx = if (isWhite) i else (7 - (i / 8)) * 8 + (i % 8)
            val base = pieceValue(pc)
            val pst = when (pc.lowercaseChar()) {
                'p' -> PAWN_PST[pstIdx]
                'n' -> KNIGHT_PST[pstIdx]
                'b' -> BISHOP_PST[pstIdx]
                'r' -> ROOK_PST[pstIdx]
                'q' -> QUEEN_PST[pstIdx]
                'k' -> if (endgame) KING_END_PST[pstIdx] else KING_MID_PST[pstIdx]
                else -> 0
            }
            var total = base + pst

            if (aggressive && pc.lowercaseChar() != 'k') {
                val f = ChessCore.fileOf(i)
                val r = ChessCore.rankOf(i)
                // Reward pushing pieces toward the opponent's king and forward ranks
                val enemyKf = if (isWhite) bkFile else wkFile
                val enemyKr = if (isWhite) bkRank else wkRank
                val dist = abs(f - enemyKf) + abs(r - enemyKr)
                val tropism = max(0, 8 - dist) * when (pc.lowercaseChar()) {
                    'q' -> 8
                    'r' -> 5
                    'n', 'b' -> 6
                    else -> 2
                }
                val advance = if (isWhite) r * 3 else (7 - r) * 3
                total += tropism + advance
            }

            if (isWhite) score += total else score -= total
        }

        if (whiteBishops >= 2) score += 32
        if (blackBishops >= 2) score -= 32

        // Slight tempo bonus for side to move
        val perspective = if (pos.turn == 'w') score else -score
        return perspective + if (aggressive) 14 else 8
    }
}
