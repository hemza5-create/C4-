package com.example.chess

import kotlin.math.roundToLong
import kotlin.random.Random

enum class ThinkSpeed(val index: Int, val label: String, val ms: Long) {
    FAST(0, "Fast", 500L),
    NORMAL(1, "Normal", 1200L),
    DEEP(2, "Deep", 3500L);

    fun next(): ThinkSpeed = when (this) {
        FAST -> NORMAL
        NORMAL -> DEEP
        DEEP -> FAST
    }

    companion object {
        fun fromIndex(i: Int): ThinkSpeed = entries.getOrElse(i.coerceIn(0, 2)) { NORMAL }
    }
}

enum class SideChoice(val code: String, val label: String) {
    AUTO("auto", "Auto"),
    WHITE("w", "White"),
    BLACK("b", "Black");

    fun next(): SideChoice = when (this) {
        AUTO -> WHITE
        WHITE -> BLACK
        BLACK -> AUTO
    }

    companion object {
        fun fromCode(c: String): SideChoice = entries.firstOrNull { it.code == c } ?: AUTO
    }
}

enum class BoardTheme(val id: String, val label: String) {
    SLATE("slate", "Slate"),
    EMERALD("emerald", "Tournament"),
    WALNUT("walnut", "Walnut");

    fun next(): BoardTheme = when (this) {
        SLATE -> EMERALD
        EMERALD -> WALNUT
        WALNUT -> SLATE
    }

    companion object {
        fun fromId(id: String): BoardTheme = entries.firstOrNull { it.id == id } ?: SLATE
    }
}

data class DecisionOptions(
    val thinkSpeed: ThinkSpeed = ThinkSpeed.NORMAL,
    val elo: Int = 0,
    val humanLike: Boolean = false,
    val aggressive: Boolean = false,
    val fastMate: Boolean = true,
    val avoidDraws: Boolean = false,
    val useCloudEval: Boolean = true
)

enum class MoveKind { BEST, ATTACK, MATE, HUMAN }

data class DecisionResult(
    val move: String,
    val kind: MoveKind,
    val note: String,
    val cp: Int?,
    val mate: Int?,
    val engineLabel: String,
    val accuracy: Double?,
    val depth: Int,
    val candidates: List<HumanLikeEngine.EngineCandidate>,
    val trail: List<String> = emptyList()
)

/**
 * Exact Kotlin port of decide(ctx) from the Chess Helper specification,
 * coordinating Aggressive mode, Fast Checkmate, Human-Like 70-85% accuracy steering,
 * Elo calibration, and Avoid Draws repetition checks.
 */
class MoveDecider(
    private val searchEngine: SearchEngine = SearchEngine(),
    private val cloudClient: LichessCloudEvalClient = LichessCloudEvalClient()
) {
    suspend fun decide(
        position: ChessCore.ChessPosition,
        seenPositions: Map<String, Int>,
        meter: HumanLikeEngine.AccuracyMeter,
        opts: DecisionOptions,
        rng: Random = Random
    ): DecisionResult? {
        val board = position.board
        val turn = position.turn
        val fen = position.toFen()
        val budget = opts.thinkSpeed.ms
        val elo = opts.elo
        val weakened = opts.humanLike || elo > 0
        val trail = mutableListOf<String>()

        fun makeResult(
            cand: HumanLikeEngine.EngineCandidate,
            kind: MoveKind,
            note: String,
            engineLabel: String,
            allLines: List<HumanLikeEngine.EngineCandidate>,
            depth: Int,
            accuracy: Double? = null
        ) = DecisionResult(
            move = cand.move,
            kind = kind,
            note = note,
            cp = cand.cp,
            mate = cand.mate,
            engineLabel = engineLabel,
            accuracy = accuracy,
            depth = depth,
            candidates = allLines,
            trail = trail.toList()
        )

        // 1. Aggressive mode (unweakened): Attacking engine move checked for safety against Classical engine
        if (opts.aggressive && !weakened) {
            val attOut = searchEngine.analyze(
                pos = position,
                movetimeMs = (budget * 0.55).roundToLong(),
                multiPv = 3,
                profile = EngineProfile.AGGRESSIVE
            )
            val attMate = attOut.candidates.filter { (it.mate ?: 0) > 0 }.minByOrNull { it.mate!! }
            if (attMate != null) {
                val m = attMate.mate!!
                return makeResult(
                    cand = attMate,
                    kind = MoveKind.MATE,
                    note = "Aggressive: forced mate in $m ${if (m == 1) "move!" else "moves!"}",
                    engineLabel = "Aggressive Engine",
                    allLines = attOut.candidates,
                    depth = attOut.depthReached
                )
            }

            val clsOut = analyzeNormalOrCloud(position, fen, turn, budget, 8, opts.useCloudEval, trail)
            val lines = clsOut.candidates
            if (lines.isEmpty()) return null
            val top = HumanLikeEngine.lineScore(lines[0])
            val clsMate = lines.filter { (it.mate ?: 0) > 0 }.minByOrNull { it.mate!! }
            if (clsMate != null) {
                val m = clsMate.mate!!
                return makeResult(
                    cand = clsMate,
                    kind = MoveKind.MATE,
                    note = "Forced mate in $m ${if (m == 1) "move!" else "moves!"}",
                    engineLabel = clsOut.engineLabel,
                    allLines = lines,
                    depth = clsOut.depthReached
                )
            }

            val tol = if (top >= 300) 60 else 100
            val attBest = attOut.bestMove
            if (attBest != null) {
                val hit = lines.indexOfFirst { it.move == attBest && HumanLikeEngine.lineScore(it) >= top - tol }
                if (hit >= 0) {
                    val same = hit == 0
                    val note = if (same) {
                        "Aggressive: attacking move, and Classical agrees it is best"
                    } else {
                        "Aggressive: attacking move rated safe within tolerance"
                    }
                    return makeResult(
                        cand = lines[hit],
                        kind = MoveKind.ATTACK,
                        note = note,
                        engineLabel = "Aggressive + ${clsOut.engineLabel}",
                        allLines = lines,
                        depth = clsOut.depthReached
                    )
                }
            }

            val healthyCheck = lines.firstOrNull {
                HumanLikeEngine.lineScore(it) >= top - tol && ChessCore.givesCheck(board, it.move)
            }
            if (healthyCheck != null) {
                return makeResult(
                    cand = healthyCheck,
                    kind = MoveKind.ATTACK,
                    note = "Aggressive: a check that keeps the position healthy",
                    engineLabel = clsOut.engineLabel,
                    allLines = lines,
                    depth = clsOut.depthReached
                )
            }

            return makeResult(
                cand = lines[0],
                kind = MoveKind.BEST,
                note = "Aggressive: nothing safe to attack with, playing the best move",
                engineLabel = clsOut.engineLabel,
                allLines = lines,
                depth = clsOut.depthReached
            )
        }

        // 2. Normal, Elo, or Human-Like path
        val weak = elo in 1..999
        val above = opts.humanLike && meter.count >= 3 && meter.mean() > HumanLikeEngine.ACC_HIGH - 4
        val multiPv = when {
            weakened && above -> 24
            weakened && weak -> 18
            weakened -> 14
            opts.avoidDraws -> 4
            else -> 3
        }

        var aggressiveIdea: String? = null
        if (opts.aggressive) {
            val attOut = searchEngine.analyze(
                pos = position,
                movetimeMs = (budget * 0.45).roundToLong(),
                multiPv = 3,
                profile = EngineProfile.AGGRESSIVE
            )
            val attMate = attOut.candidates.filter { (it.mate ?: 0) > 0 }.minByOrNull { it.mate!! }
            if (attMate != null) {
                val m = attMate.mate!!
                return makeResult(
                    cand = attMate,
                    kind = MoveKind.MATE,
                    note = "Aggressive: forced mate in $m ${if (m == 1) "move!" else "moves!"}",
                    engineLabel = "Aggressive Engine",
                    allLines = attOut.candidates,
                    depth = attOut.depthReached
                )
            }
            aggressiveIdea = attOut.bestMove
        }

        val searchBudget = if (weakened) (budget * if (above) 1.35 else 1.15).roundToLong() else budget
        val got = analyzeNormalOrCloud(
            position = position,
            fen = fen,
            turn = turn,
            movetimeMs = searchBudget,
            multiPv = multiPv,
            allowCloud = opts.useCloudEval && !weakened,
            trail = trail
        )
        val lines = got.candidates
        if (lines.isEmpty()) return null

        val mateCand = lines.filter { (it.mate ?: 0) > 0 }.minByOrNull { it.mate!! }
        if ((opts.fastMate || opts.aggressive) && mateCand != null) {
            val m = mateCand.mate!!
            return makeResult(
                cand = mateCand,
                kind = MoveKind.MATE,
                note = "Fast checkmate: forced mate in $m ${if (m == 1) "move!" else "moves!"}",
                engineLabel = got.engineLabel,
                allLines = lines,
                depth = got.depthReached
            )
        }

        if (opts.humanLike) {
            val boost: ((String) -> Double)? = if (opts.aggressive) {
                { move ->
                    (if (move == aggressiveIdea) 2.2 else 1.0) *
                        (if (ChessCore.givesCheck(board, move)) 1.3 else 1.0)
                }
            } else null

            val picked = HumanLikeEngine.humanPick(board, lines, elo, meter, rng, boost)
            val chosen = lines[picked.index]
            val labelPrefix = (if (opts.aggressive) "Aggressive + " else "") +
                "Human-Like" + (if (elo > 0) " (Elo $elo)" else "")
            val reason = if (picked.index == 0) "the best move this time" else "a move a person could play"
            val engineName = got.engineLabel + if (aggressiveIdea != null) " + Aggressive" else ""
            return makeResult(
                cand = chosen,
                kind = if (picked.index == 0) MoveKind.BEST else MoveKind.HUMAN,
                note = "$labelPrefix: $reason",
                engineLabel = engineName,
                allLines = lines,
                depth = got.depthReached,
                accuracy = picked.accuracy
            )
        }

        if (elo > 0) {
            var idxPick = HumanLikeEngine.strengthPick(lines, elo, rng)
            if (opts.aggressive && aggressiveIdea != null) {
                val attIdx = lines.indexOfFirst { it.move == aggressiveIdea }
                if (attIdx >= 0 && HumanLikeEngine.lineScore(lines[attIdx]) >= HumanLikeEngine.lineScore(lines[idxPick]) - 40) {
                    idxPick = attIdx
                }
            }
            val chosen = lines[idxPick]
            val prefix = (if (opts.aggressive) "Aggressive + " else "") + "Elo $elo"
            val reason = if (idxPick == 0) "the best move this time" else "a human-like slip at this Elo"
            val engineName = got.engineLabel + if (aggressiveIdea != null) " + Aggressive" else ""
            return makeResult(
                cand = chosen,
                kind = if (idxPick == 0) MoveKind.BEST else MoveKind.HUMAN,
                note = "$prefix: $reason",
                engineLabel = engineName,
                allLines = lines,
                depth = got.depthReached
            )
        }

        // Standard best move + Avoid Draws check
        var pickIdx = 0
        var note = "The best move"
        if (opts.avoidDraws && lines.size > 1) {
            fun nextKey(m: String): String =
                ChessCore.applyUci(board, m).concatToString() + ChessCore.other(turn)

            val top = HumanLikeEngine.lineScore(lines[0])
            if ((seenPositions[nextKey(lines[0].move)] ?: 0) >= 1 && top >= 80) {
                val alt = lines.indexOfFirst { c ->
                    c != lines[0] &&
                        (seenPositions[nextKey(c.move)] ?: 0) == 0 &&
                        HumanLikeEngine.lineScore(c) >= top - 60
                }
                if (alt > 0) {
                    pickIdx = alt
                    note = "Draw avoided: you are better, playing on for the win"
                }
            }
        }
        return makeResult(
            cand = lines[pickIdx],
            kind = MoveKind.BEST,
            note = note,
            engineLabel = got.engineLabel,
            allLines = lines,
            depth = got.depthReached
        )
    }

    private suspend fun analyzeNormalOrCloud(
        position: ChessCore.ChessPosition,
        fen: String,
        turn: Char,
        movetimeMs: Long,
        multiPv: Int,
        allowCloud: Boolean,
        trail: MutableList<String>
    ): SearchOutput {
        if (allowCloud && multiPv <= 5) {
            val cloud = cloudClient.fetchCloudEval(fen, turn, multiPv)
            if (cloud != null && cloud.candidates.isNotEmpty()) {
                // Verify top cloud move is legal in current position
                val legalSet = ChessCore.generateLegalMoves(position).map { it.toUci() }.toSet()
                val validCloud = cloud.candidates.filter { it.move in legalSet }
                if (validCloud.isNotEmpty()) {
                    return cloud.copy(bestMove = validCloud.first().move, candidates = validCloud)
                }
            } else {
                trail.add("Lichess Cloud had no cached eval; used on-device engine")
            }
        }
        return searchEngine.analyze(position, movetimeMs, multiPv, EngineProfile.CLASSICAL)
    }
}
