package com.example.chess

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Exact Kotlin port of the Human-Like (70-85% accuracy steering) and Elo Strength
 * algorithms from the Chess Helper specification.
 */
object HumanLikeEngine {
    const val MATE_SCORE = 30000
    const val ACC_TARGET = 77.5
    const val ACC_LOW = 70
    const val ACC_HIGH = 85
    const val DEFAULT_ELO = 1500
    const val ELO_MIN = 100
    const val ELO_MAX = 3000
    const val ELO_FULL = 2700

    data class EngineCandidate(
        val move: String,
        val cp: Int?,
        val mate: Int?,
        val pv: List<String> = emptyList(),
        val depth: Int = 0
    )

    data class HumanPickResult(val index: Int, val accuracy: Double)

    fun gauss(rng: Random): Double {
        var u = 0.0
        var v = 0.0
        while (u == 0.0) u = rng.nextDouble()
        while (v == 0.0) v = rng.nextDouble()
        return sqrt(-2.0 * ln(u)) * cos(2.0 * Math.PI * v)
    }

    fun lineScore(c: EngineCandidate): Int {
        if (c.mate != null) {
            return if (c.mate > 0) MATE_SCORE - c.mate else -MATE_SCORE + abs(c.mate)
        }
        return c.cp ?: 0
    }

    /** Lichess win probability (0..100) from centipawn evaluation. */
    fun winPct(cp: Int): Double {
        val c = cp.coerceIn(-1500, 1500)
        return 50.0 + 50.0 * (2.0 / (1.0 + exp(-0.00368208 * c)) - 1.0)
    }

    /** Lichess accuracy (0..100) for a move that lost `winLoss` win-chance points. */
    fun moveAccuracy(winLoss: Double): Double {
        val a = 103.1668 * exp(-0.04354 * max(0.0, winLoss)) - 3.1669
        return a.coerceIn(0.0, 100.0)
    }

    fun clampElo(e: Int): Int = e.coerceIn(ELO_MIN, ELO_MAX)

    fun sigmaOf(elo: Int): Double {
        if (elo >= ELO_FULL) return 0.0
        return 12.0 + 380.0 * exp(-(elo - 400.0) / 520.0)
    }

    fun randomChance(elo: Int): Double {
        if (elo >= 1000) return 0.0
        return max(0.0, (1000.0 - elo) / 600.0 * 0.30)
    }

    fun lossCap(elo: Int): Double {
        if (elo <= 600) return 75.0
        if (elo >= 2600) return 24.0
        val table = arrayOf(
            600.0 to 75.0,
            1000.0 to 62.0,
            1400.0 to 48.0,
            1800.0 to 38.0,
            2200.0 to 30.0,
            2600.0 to 24.0
        )
        for (i in 1 until table.size) {
            if (elo <= table[i].first) {
                val f = (elo - table[i - 1].first) / (table[i].first - table[i - 1].first)
                return table[i - 1].second + f * (table[i].second - table[i - 1].second)
            }
        }
        return 24.0
    }

    fun blurOf(elo: Int): Double = max(0.5, sigmaOf(min(elo, ELO_FULL)) / 22.0)

    class AccuracyMeter {
        private var sum: Double = 0.0
        var count: Int = 0
            private set

        fun reset() {
            sum = 0.0
            count = 0
        }

        fun add(accuracy: Double) {
            sum += accuracy
            count++
        }

        fun mean(): Double = if (count == 0) ACC_TARGET else sum / count
    }

    /** Elo-only noisy pick (Human-Like OFF). */
    fun strengthPick(cands: List<EngineCandidate>, elo: Int, rng: Random = Random): Int {
        val n = cands.size
        if (n <= 1 || elo >= ELO_FULL) return 0
        val sc = IntArray(n) { lineScore(cands[it]) }
        if (sc[0] >= MATE_SCORE - 1) return 0
        val rc = randomChance(elo)
        if (rc > 0.0 && rng.nextDouble() < rc) {
            val i = rng.nextInt(n)
            if (sc[i] > -MATE_SCORE + 200) return i
        }
        val sg = sigmaOf(elo)
        val cap = if (elo < 1600) 1500 else 3000
        var best = 0
        var bestV = -1e18
        for (i in 0 until n) {
            val s = sc[i].coerceIn(-cap, cap).toDouble()
            val v = s + gauss(rng) * sg
            if (v > bestV) {
                bestV = v
                best = i
            }
        }
        return best
    }

    private fun expectedAcc(
        ok: BooleanArray,
        seen: DoubleArray,
        prior: DoubleArray,
        acc: DoubleArray,
        t: Double
    ): Double {
        var s = 0.0
        var a = 0.0
        for (i in ok.indices) {
            if (!ok[i]) continue
            val w = prior[i] * exp(-seen[i] / t)
            s += w
            a += w * acc[i]
        }
        return if (s <= 0.0) 100.0 else a / s
    }

    /**
     * Human-Like move selection: picks a natural move calibrated to the target Elo
     * while steering overall game accuracy inside the 70-85% band.
     */
    fun humanPick(
        board: CharArray,
        cands: List<EngineCandidate>,
        elo: Int,
        meter: AccuracyMeter,
        rng: Random = Random,
        boost: ((String) -> Double)? = null
    ): HumanPickResult {
        val n = cands.size
        if (n <= 1) return HumanPickResult(0, 100.0)
        val e = if (elo <= 0) DEFAULT_ELO else clampElo(elo)
        val sc = IntArray(n) { lineScore(cands[it]) }
        if (sc[0] >= MATE_SCORE - 1) return HumanPickResult(0, 100.0)

        val best = winPct(sc[0])
        val loss = DoubleArray(n)
        val acc = DoubleArray(n)
        val seen = DoubleArray(n)
        val prior = DoubleArray(n)
        val ok = BooleanArray(n)

        var cap = lossCap(e)
        val bl = blurOf(e)
        val over = if (meter.count >= 3) meter.mean() - ACC_TARGET else 0.0
        if (over > 6.0) cap = min(85.0, cap * (1.0 + over / 20.0))

        var okCount = 0
        for (i in 0 until n) {
            loss[i] = max(0.0, best - winPct(sc[i]))
            acc[i] = moveAccuracy(loss[i])
            ok[i] = i == 0 || (loss[i] <= cap && sc[i] > -MATE_SCORE + 200)
            if (ok[i]) okCount++
            seen[i] = max(0.0, loss[i] + (if (i == 0) 0.0 else gauss(rng) * bl))
            prior[i] = ChessCore.naturalness(board, cands[i].move) * (boost?.invoke(cands[i].move) ?: 1.0)
        }
        if (okCount < 2) return HumanPickResult(0, acc[0])

        val gain = min(8.0, 0.15 * meter.count)
        val steer = (ACC_TARGET + gain * (ACC_TARGET - meter.mean())).coerceIn(52.0, 99.5)

        var lo = ln(0.25)
        var hi = ln(600.0)
        val hiE = expectedAcc(ok, seen, prior, acc, exp(lo))
        val loE = expectedAcc(ok, seen, prior, acc, exp(hi))
        val t = when {
            steer >= hiE -> exp(lo)
            steer <= loE -> exp(hi)
            else -> {
                repeat(40) {
                    val mid = (lo + hi) / 2.0
                    if (expectedAcc(ok, seen, prior, acc, exp(mid)) > steer) lo = mid else hi = mid
                }
                exp((lo + hi) / 2.0)
            }
        }

        var total = 0.0
        val w = DoubleArray(n)
        for (i in 0 until n) {
            w[i] = if (ok[i]) prior[i] * exp(-seen[i] / t) else 0.0
            total += w[i]
        }

        var pick = 0
        if (total > 0.0) {
            var x = rng.nextDouble() * total
            for (i in 0 until n) {
                x -= w[i]
                if (x <= 0.0 && w[i] > 0.0) {
                    pick = i
                    break
                }
            }
        }
        return HumanPickResult(pick, acc[pick])
    }
}
