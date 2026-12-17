package com.example.chess

import kotlin.math.roundToLong
import kotlin.random.Random

enum class ThinkSpeed(val index: Int, val labelEn: String, val labelAr: String, val ms: Long) {
    FAST(0, "Fast", "سريع", 500L),
    NORMAL(1, "Normal", "متوسط", 1200L),
    DEEP(2, "Deep", "عميق", 3500L);

    fun label(isArabic: Boolean = false): String = if (isArabic) labelAr else labelEn

    fun next(): ThinkSpeed = when (this) {
        FAST -> NORMAL
        NORMAL -> DEEP
        DEEP -> FAST
    }

    companion object {
        fun fromIndex(i: Int): ThinkSpeed = entries.getOrElse(i.coerceIn(0, 2)) { NORMAL }
    }
}

enum class SideChoice(val code: String, val labelEn: String, val labelAr: String) {
    AUTO("auto", "Auto", "تلقائي"),
    WHITE("w", "White", "أبيض"),
    BLACK("b", "Black", "أسود");

    fun label(isArabic: Boolean = false): String = if (isArabic) labelAr else labelEn

    fun next(): SideChoice = when (this) {
        AUTO -> WHITE
        WHITE -> BLACK
        BLACK -> AUTO
    }

    companion object {
        fun fromCode(c: String): SideChoice = entries.firstOrNull { it.code == c } ?: AUTO
    }
}

enum class BoardTheme(
    val id: String,
    val labelEn: String,
    val labelAr: String
) {
    SLATE("slate", "Classic Slate", "أردوازي كلاسيكي"),
    EMERALD("emerald", "Tournament", "أخضر البطولات"),
    WALNUT("walnut", "Warm Walnut", "خشب الجوز"),
    OCEAN("ocean", "Deep Ocean", "أزرق المحيط"),
    ROYAL("royal", "Royal Amethyst", "بنفسجي ملكي"),
    ROSEWOOD("rosewood", "Rosewood", "خشب الورد"),
    COSMIC("cosmic", "AI Madar Space", "مدار الفضاء"),
    OBSIDIAN("obsidian", "Midnight Sand", "رمال الليل");

    fun label(isArabic: Boolean = false): String = if (isArabic) labelAr else labelEn

    fun next(): BoardTheme = entries[(ordinal + 1) % entries.size]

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
    val useCloudEval: Boolean = true,
    val isArabic: Boolean = false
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
 * with bilingual English & Arabic explanations.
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
        val ar = opts.isArabic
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

        // 1. Aggressive mode (unweakened)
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
                val note = if (ar) "هجومي: كش مات إجباري في $m ${if (m == 1) "نقلة!" else "نقلات!"}"
                else "Aggressive: forced mate in $m ${if (m == 1) "move!" else "moves!"}"
                return makeResult(
                    cand = attMate,
                    kind = MoveKind.MATE,
                    note = note,
                    engineLabel = if (ar) "المحرك الهجومي" else "Aggressive Engine",
                    allLines = attOut.candidates,
                    depth = attOut.depthReached
                )
            }

            val clsOut = analyzeNormalOrCloud(position, fen, turn, budget, 8, opts.useCloudEval, ar, trail)
            val lines = clsOut.candidates
            if (lines.isEmpty()) return null
            val top = HumanLikeEngine.lineScore(lines[0])
            val clsMate = lines.filter { (it.mate ?: 0) > 0 }.minByOrNull { it.mate!! }
            if (clsMate != null) {
                val m = clsMate.mate!!
                val note = if (ar) "كش مات إجباري في $m ${if (m == 1) "نقلة!" else "نقلات!"}"
                else "Forced mate in $m ${if (m == 1) "move!" else "moves!"}"
                return makeResult(
                    cand = clsMate,
                    kind = MoveKind.MATE,
                    note = note,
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
                    val note = if (ar) {
                        if (same) "هجومي: نقلة هجومية يتفق المحرك الكلاسيكي أنها الأفضل"
                        else "هجومي: نقلة هجومية مصنفة آمنة ضمن الحد المسموح"
                    } else {
                        if (same) "Aggressive: attacking move, and Classical agrees it is best"
                        else "Aggressive: attacking move rated safe within tolerance"
                    }
                    return makeResult(
                        cand = lines[hit],
                        kind = MoveKind.ATTACK,
                        note = note,
                        engineLabel = if (ar) "هجومي + ${clsOut.engineLabel}" else "Aggressive + ${clsOut.engineLabel}",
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
                    note = if (ar) "هجومي: كش يحافظ على سلامة الوضعية" else "Aggressive: a check that keeps the position healthy",
                    engineLabel = clsOut.engineLabel,
                    allLines = lines,
                    depth = clsOut.depthReached
                )
            }

            return makeResult(
                cand = lines[0],
                kind = MoveKind.BEST,
                note = if (ar) "هجومي: لا يوجد هجوم آمن، اختيار أفضل نقلة" else "Aggressive: nothing safe to attack with, playing the best move",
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
                val note = if (ar) "هجومي: كش مات إجباري في $m ${if (m == 1) "نقلة!" else "نقلات!"}"
                else "Aggressive: forced mate in $m ${if (m == 1) "move!" else "moves!"}"
                return makeResult(
                    cand = attMate,
                    kind = MoveKind.MATE,
                    note = note,
                    engineLabel = if (ar) "المحرك الهجومي" else "Aggressive Engine",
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
            isArabic = ar,
            trail = trail
        )
        val lines = got.candidates
        if (lines.isEmpty()) return null

        val mateCand = lines.filter { (it.mate ?: 0) > 0 }.minByOrNull { it.mate!! }
        if ((opts.fastMate || opts.aggressive) && mateCand != null) {
            val m = mateCand.mate!!
            val note = if (ar) "كش مات سريع: كش مات إجباري في $m ${if (m == 1) "نقلة!" else "نقلات!"}"
            else "Fast checkmate: forced mate in $m ${if (m == 1) "move!" else "moves!"}"
            return makeResult(
                cand = mateCand,
                kind = MoveKind.MATE,
                note = note,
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
            val note = if (ar) {
                val prefix = (if (opts.aggressive) "هجومي + " else "") +
                    "لعب بشري" + (if (elo > 0) " (Elo $elo)" else "")
                val reason = if (picked.index == 0) "أفضل نقلة هذه المرة" else "نقلة طبيعية قد يلعبها إنسان"
                "$prefix: $reason"
            } else {
                val prefix = (if (opts.aggressive) "Aggressive + " else "") +
                    "Human-Like" + (if (elo > 0) " (Elo $elo)" else "")
                val reason = if (picked.index == 0) "the best move this time" else "a move a person could play"
                "$prefix: $reason"
            }
            val engineName = got.engineLabel + if (aggressiveIdea != null) {
                if (ar) " + هجومي" else " + Aggressive"
            } else ""
            return makeResult(
                cand = chosen,
                kind = if (picked.index == 0) MoveKind.BEST else MoveKind.HUMAN,
                note = note,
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
            val note = if (ar) {
                val prefix = (if (opts.aggressive) "هجومي + " else "") + "تقييم $elo"
                val reason = if (idxPick == 0) "أفضل نقلة هذه المرة" else "نقلة بمستوى هذا التقييم"
                "$prefix: $reason"
            } else {
                val prefix = (if (opts.aggressive) "Aggressive + " else "") + "Elo $elo"
                val reason = if (idxPick == 0) "the best move this time" else "a human-like slip at this Elo"
                "$prefix: $reason"
            }
            val engineName = got.engineLabel + if (aggressiveIdea != null) {
                if (ar) " + هجومي" else " + Aggressive"
            } else ""
            return makeResult(
                cand = chosen,
                kind = if (idxPick == 0) MoveKind.BEST else MoveKind.HUMAN,
                note = note,
                engineLabel = engineName,
                allLines = lines,
                depth = got.depthReached
            )
        }

        // Standard best move + Avoid Draws check
        var pickIdx = 0
        var note = if (ar) "أفضل نقلة" else "The best move"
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
                    note = if (ar) "تم تجنب التعادل: لديك أفضلية، الاستمرار للعب على الفوز"
                    else "Draw avoided: you are better, playing on for the win"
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
        isArabic: Boolean,
        trail: MutableList<String>
    ): SearchOutput {
        if (allowCloud && multiPv <= 5) {
            val cloud = cloudClient.fetchCloudEval(fen, turn, multiPv)
            if (cloud != null && cloud.candidates.isNotEmpty()) {
                val legalSet = ChessCore.generateLegalMoves(position).map { it.toUci() }.toSet()
                val validCloud = cloud.candidates.filter { it.move in legalSet }
                if (validCloud.isNotEmpty()) {
                    return cloud.copy(
                        bestMove = validCloud.first().move,
                        candidates = validCloud,
                        engineLabel = if (isArabic) "سحابة Lichess" else "Lichess Cloud"
                    )
                }
            } else {
                trail.add(
                    if (isArabic) "لا يوجد تقييم سحابي محفوظ؛ تم استخدام المحرك المحلي"
                    else "Lichess Cloud had no cached eval; used on-device engine"
                )
            }
        }
        val out = searchEngine.analyze(position, movetimeMs, multiPv, EngineProfile.CLASSICAL)
        return out.copy(
            engineLabel = if (isArabic) "المحرك الكلاسيكي" else out.engineLabel
        )
    }
}
