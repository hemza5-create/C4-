package com.example.chess

import kotlin.math.abs

/**
 * Pure chess board representation, move generation, legality checks, FEN conversion,
 * and PositionTracker ported faithfully from the Chess Helper specification.
 *
 * Board layout: CharArray(64), index 0 = a8 ... 63 = h1 (row 0 = rank 8).
 * Uppercase = White ('P','N','B','R','Q','K'), lowercase = Black, '.' = empty.
 */
object ChessCore {
    const val FILES = "abcdefgh"
    val START_BOARD: CharArray =
        "rnbqkbnrpppppppp................................PPPPPPPPRNBQKBNR".toCharArray()

    private val PIECE_NAMES = mapOf(
        'p' to "Pawn",
        'n' to "Knight",
        'b' to "Bishop",
        'r' to "Rook",
        'q' to "Queen",
        'k' to "King"
    )

    fun idx(file: Int, rank: Int): Int = (7 - rank) * 8 + file
    fun fileOf(i: Int): Int = i % 8
    fun rankOf(i: Int): Int = 7 - (i / 8)
    fun sqName(i: Int): String = "${FILES[fileOf(i)]}${rankOf(i) + 1}"

    fun sqFromName(s: String): Int {
        if (s.length < 2) return -1
        val f = FILES.indexOf(s[0])
        val r = s[1].digitToIntOrNull()?.minus(1) ?: -1
        if (f !in 0..7 || r !in 0..7) return -1
        return idx(f, r)
    }

    fun colorOf(ch: Char): Char? = when {
        ch == '.' -> null
        ch.isUpperCase() -> 'w'
        else -> 'b'
    }

    fun other(c: Char): Char = if (c == 'w') 'b' else 'w'

    fun sameBoard(a: CharArray?, b: CharArray?): Boolean =
        a != null && b != null && a.contentEquals(b)

    private val PIECE_NAMES_AR = mapOf(
        'p' to "البيدق",
        'n' to "الحصان",
        'b' to "الفيل",
        'r' to "الرخ",
        'q' to "الوزير",
        'k' to "الملك"
    )

    fun sideName(c: Char, arabic: Boolean = false): String = when {
        arabic -> if (c == 'w') "الأبيض" else "الأسود"
        else -> if (c == 'w') "White" else "Black"
    }

    fun kingAttacked(board: CharArray, color: Char): Boolean {
        val king = if (color == 'w') 'K' else 'k'
        val k = board.indexOf(king)
        if (k < 0) return false
        return isSquareAttacked(board, k, other(color))
    }

    fun isSquareAttacked(board: CharArray, sq: Int, byColor: Char): Boolean {
        val kf = fileOf(sq)
        val kr = rankOf(sq)
        fun isAttacker(ch: Char, set: String): Boolean =
            ch != '.' && colorOf(ch) == byColor && ch.lowercaseChar() in set

        // Pawns attacking `sq`
        val pawnRank = if (byColor == 'b') kr + 1 else kr - 1
        if (pawnRank in 0..7) {
            for (df in intArrayOf(-1, 1)) {
                val f = kf + df
                if (f in 0..7 && isAttacker(board[idx(f, pawnRank)], "p")) return true
            }
        }

        // Knights
        val knightDeltas = arrayOf(
            intArrayOf(1, 2), intArrayOf(2, 1), intArrayOf(-1, 2), intArrayOf(-2, 1),
            intArrayOf(1, -2), intArrayOf(2, -1), intArrayOf(-1, -2), intArrayOf(-2, -1)
        )
        for (d in knightDeltas) {
            val f = kf + d[0]
            val r = kr + d[1]
            if (f in 0..7 && r in 0..7 && isAttacker(board[idx(f, r)], "n")) return true
        }

        // Adjacent King
        for (df in -1..1) {
            for (dr in -1..1) {
                if (df == 0 && dr == 0) continue
                val f = kf + df
                val r = kr + dr
                if (f in 0..7 && r in 0..7 && isAttacker(board[idx(f, r)], "k")) return true
            }
        }

        // Sliding rays
        val rays = arrayOf(
            Triple(1, 0, "rq"), Triple(-1, 0, "rq"), Triple(0, 1, "rq"), Triple(0, -1, "rq"),
            Triple(1, 1, "bq"), Triple(1, -1, "bq"), Triple(-1, 1, "bq"), Triple(-1, -1, "bq")
        )
        for ((df, dr, set) in rays) {
            var f = kf + df
            var r = kr + dr
            while (f in 0..7 && r in 0..7) {
                val ch = board[idx(f, r)]
                if (ch != '.') {
                    if (isAttacker(ch, set)) return true
                    break
                }
                f += df
                r += dr
            }
        }
        return false
    }

    fun moverOf(prev: CharArray, cur: CharArray): Char? {
        var w = false
        var b = false
        for (i in 0 until 64) {
            if (cur[i] != '.' && cur[i] != prev[i]) {
                if (colorOf(cur[i]) == 'w') w = true else b = true
            }
        }
        return if (w == b) null else if (w) 'w' else 'b'
    }

    fun moverFromLast(board: CharArray, last: List<Int>): Char? {
        if (last.size != 2) return null
        val occupied = last.filter { it in 0..63 && board[it] != '.' }
        return if (occupied.size == 1) colorOf(board[occupied[0]]) else null
    }

    fun boardIsSane(board: CharArray): Boolean {
        if (board.size != 64) return false
        var wk = 0
        var bk = 0
        var n = 0
        for (ch in board) {
            if (ch == 'K') wk++ else if (ch == 'k') bk++
            if (ch != '.') n++
        }
        if (wk != 1 || bk != 1 || n > 32) return false
        for (f in 0 until 8) {
            for (r in intArrayOf(0, 7)) {
                val ch = board[idx(f, r)]
                if (ch == 'P' || ch == 'p') return false
            }
        }
        return true
    }

    fun boardToFen(board: CharArray, turn: Char, rights: String, ep: String): String {
        val sb = StringBuilder()
        for (r in 0 until 8) {
            if (r > 0) sb.append('/')
            var empty = 0
            for (f in 0 until 8) {
                val ch = board[r * 8 + f]
                if (ch == '.') {
                    empty++
                } else {
                    if (empty > 0) {
                        sb.append(empty)
                        empty = 0
                    }
                    sb.append(ch)
                }
            }
            if (empty > 0) sb.append(empty)
        }
        val cleanRights = rights.ifEmpty { "-" }
        val cleanEp = ep.ifEmpty { "-" }
        return "$sb $turn $cleanRights $cleanEp 0 1"
    }

    data class ChessPosition(
        val board: CharArray,
        val turn: Char = 'w',
        val castling: String = "KQkq",
        val ep: String = "-",
        val halfMove: Int = 0,
        val fullMove: Int = 1
    ) {
        fun toFen(): String {
            val base = boardToFen(board, turn, castling, ep)
            return base.substringBeforeLast(" 0 1") + " $halfMove $fullMove"
        }

        fun positionKey(): String = board.concatToString() + turn

        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is ChessPosition) return false
            return board.contentEquals(other.board) &&
                turn == other.turn &&
                castling == other.castling &&
                ep == other.ep
        }

        override fun hashCode(): Int {
            var res = board.contentHashCode()
            res = 31 * res + turn.hashCode()
            res = 31 * res + castling.hashCode()
            res = 31 * res + ep.hashCode()
            return res
        }
    }

    fun startPosition(): ChessPosition = ChessPosition(START_BOARD.copyOf(), 'w', "KQkq", "-", 0, 1)

    fun parseFen(fen: String): ChessPosition? {
        val parts = fen.trim().split(Regex("\\s+"))
        if (parts.isEmpty()) return null
        val rows = parts[0].split('/')
        if (rows.size != 8) return null
        val board = CharArray(64) { '.' }
        for (r in 0 until 8) {
            var f = 0
            for (ch in rows[r]) {
                if (ch in '1'..'8') {
                    f += ch - '0'
                } else if (ch in "PNBRQKpnbrqk") {
                    if (f >= 8) return null
                    board[r * 8 + f] = ch
                    f++
                } else {
                    return null
                }
            }
            if (f != 8) return null
        }
        if (!boardIsSane(board)) return null
        val turn = if (parts.size > 1 && parts[1] == "b") 'b' else 'w'
        val castling = if (parts.size > 2 && parts[2].isNotEmpty()) parts[2] else "-"
        val ep = if (parts.size > 3 && parts[3].isNotEmpty()) parts[3] else "-"
        val half = parts.getOrNull(4)?.toIntOrNull() ?: 0
        val full = parts.getOrNull(5)?.toIntOrNull() ?: 1
        return ChessPosition(board, turn, castling, ep, half, full)
    }

    data class UciMove(val from: Int, val to: Int, val promo: Char = '\u0000') {
        fun toUci(): String = buildString {
            append(sqName(from))
            append(sqName(to))
            if (promo != '\u0000') append(promo.lowercaseChar())
        }
    }

    fun parseUci(m: String?): UciMove? {
        if (m == null || m.length < 4 || m == "(none)" || m == "0000") return null
        val from = sqFromName(m.substring(0, 2))
        val to = sqFromName(m.substring(2, 4))
        if (from !in 0..63 || to !in 0..63) return null
        val promo = if (m.length >= 5 && m[4].lowercaseChar() in "qrbn") m[4].lowercaseChar() else '\u0000'
        return UciMove(from, to, promo)
    }

    fun describeMove(board: CharArray, mv: UciMove, arabic: Boolean = false): String {
        val pc = board[mv.from]
        val isEp = (pc == 'P' || pc == 'p') && fileOf(mv.from) != fileOf(mv.to) && board[mv.to] == '.'
        val isCastle = (pc == 'K' || pc == 'k') && abs(fileOf(mv.to) - fileOf(mv.from)) == 2
        if (arabic) {
            if (isCastle) {
                return if (fileOf(mv.to) > fileOf(mv.from)) "تبييت قصير (O-O)" else "تبييت طويل (O-O-O)"
            }
            val name = PIECE_NAMES_AR[pc.lowercaseChar()] ?: "القطعة"
            val action = if (board[mv.to] != '.' || isEp) "يأخذ على" else "إلى"
            val promoStr = if (mv.promo != '\u0000') " (يترقى إلى ${PIECE_NAMES_AR[mv.promo] ?: mv.promo})" else ""
            return "حرّك $name ${sqName(mv.from)} $action ${sqName(mv.to)}$promoStr"
        }
        val name = PIECE_NAMES[pc.lowercaseChar()] ?: "Piece"
        if (isCastle) {
            return if (fileOf(mv.to) > fileOf(mv.from)) "Castle kingside (O-O)" else "Castle queenside (O-O-O)"
        }
        val take = if (board[mv.to] != '.' || isEp) " takes" else " to"
        val promoStr = if (mv.promo != '\u0000') " (becomes ${PIECE_NAMES[mv.promo] ?: mv.promo})" else ""
        return "Move the $name ${sqName(mv.from)}$take ${sqName(mv.to)}$promoStr"
    }

    fun evalText(cp: Int?, mate: Int?, arabic: Boolean = false): String {
        if (mate != null) {
            val m = abs(mate)
            return if (arabic) {
                if (mate > 0) "كش مات في $m ${if (m == 1) "نقلة" else "نقلات"}"
                else "تتعرض لكش مات في $m ${if (m == 1) "نقلة" else "نقلات"}"
            } else {
                (if (mate > 0) "Checkmate in " else "You get mated in ") + m + (if (m == 1) " move" else " moves")
            }
        }
        if (cp == null) return ""
        val v = cp / 100.0
        val sign = if (v >= 0) "+" else ""
        return if (arabic) {
            "التقييم $sign${"%.2f".format(v)} للطرف الذي عليه الدور"
        } else {
            "Eval $sign${"%.2f".format(v)} for the side to move"
        }
    }

    fun applyUci(board: CharArray, uci: String): CharArray {
        val mv = parseUci(uci) ?: return board.copyOf()
        return applyMoveToBoard(board, mv)
    }

    fun applyMoveToBoard(board: CharArray, mv: UciMove): CharArray {
        val b = board.copyOf()
        val pc = b[mv.from]
        val isPawn = pc == 'P' || pc == 'p'
        val isKing = pc == 'K' || pc == 'k'
        if (isPawn && fileOf(mv.from) != fileOf(mv.to) && b[mv.to] == '.') {
            b[idx(fileOf(mv.to), rankOf(mv.from))] = '.'
        }
        if (isKing && abs(fileOf(mv.to) - fileOf(mv.from)) == 2) {
            val rank = rankOf(mv.from)
            val kingSide = fileOf(mv.to) > fileOf(mv.from)
            b[idx(if (kingSide) 5 else 3, rank)] = b[idx(if (kingSide) 7 else 0, rank)]
            b[idx(if (kingSide) 7 else 0, rank)] = '.'
        }
        b[mv.to] = if (mv.promo != '\u0000') {
            if (colorOf(pc) == 'w') mv.promo.uppercaseChar() else mv.promo.lowercaseChar()
        } else {
            pc
        }
        b[mv.from] = '.'
        return b
    }

    fun applyMove(pos: ChessPosition, mv: UciMove): ChessPosition {
        val pc = pos.board[mv.from]
        val captured = pos.board[mv.to]
        val newBoard = applyMoveToBoard(pos.board, mv)

        // Update castling rights
        val rights = StringBuilder()
        if ('K' in pos.castling && mv.from != 60 && mv.from != 63 && mv.to != 63 && newBoard[60] == 'K' && newBoard[63] == 'R') rights.append('K')
        if ('Q' in pos.castling && mv.from != 60 && mv.from != 56 && mv.to != 56 && newBoard[60] == 'K' && newBoard[56] == 'R') rights.append('Q')
        if ('k' in pos.castling && mv.from != 4 && mv.from != 7 && mv.to != 7 && newBoard[4] == 'k' && newBoard[7] == 'r') rights.append('k')
        if ('q' in pos.castling && mv.from != 4 && mv.from != 0 && mv.to != 0 && newBoard[4] == 'k' && newBoard[0] == 'r') rights.append('q')
        val newCastling = if (rights.isEmpty()) "-" else rights.toString()

        // En passant square
        val newEp = if ((pc == 'P' || pc == 'p') && abs(rankOf(mv.from) - rankOf(mv.to)) == 2) {
            sqName(idx(fileOf(mv.from), (rankOf(mv.from) + rankOf(mv.to)) / 2))
        } else {
            "-"
        }

        val isPawn = pc == 'P' || pc == 'p'
        val nextHalf = if (isPawn || captured != '.') 0 else pos.halfMove + 1
        val nextFull = if (pos.turn == 'b') pos.fullMove + 1 else pos.fullMove
        return ChessPosition(newBoard, other(pos.turn), newCastling, newEp, nextHalf, nextFull)
    }

    fun givesCheck(board: CharArray, uci: String): Boolean {
        val mv = parseUci(uci) ?: return false
        val pc = board[mv.from]
        val c = colorOf(pc) ?: return false
        return kingAttacked(applyMoveToBoard(board, mv), other(c))
    }

    /** Naturalness prior for Human-Like mode: captures, castling, promotions, and checks are slightly more likely. */
    fun naturalness(board: CharArray, uci: String): Double {
        var p = 1.0
        val mv = parseUci(uci) ?: return p
        val pc = board[mv.from]
        val c = colorOf(pc) ?: return p
        val isPawn = pc == 'P' || pc == 'p'
        if (board[mv.to] != '.' || (isPawn && fileOf(mv.from) != fileOf(mv.to))) p *= 1.35
        if ((pc == 'K' || pc == 'k') && abs(fileOf(mv.to) - fileOf(mv.from)) == 2) p *= 1.2
        if (mv.promo != '\u0000') p *= 1.3
        if (kingAttacked(applyMoveToBoard(board, mv), other(c))) p *= 1.25
        return p
    }

    /** Complete legal move generator for the given ChessPosition. */
    fun generateLegalMoves(pos: ChessPosition): List<UciMove> {
        val pseudo = generatePseudoLegalMoves(pos)
        val legal = ArrayList<UciMove>(pseudo.size)
        for (mv in pseudo) {
            val next = applyMoveToBoard(pos.board, mv)
            if (!kingAttacked(next, pos.turn)) {
                legal.add(mv)
            }
        }
        return legal
    }

    private fun generatePseudoLegalMoves(pos: ChessPosition): List<UciMove> {
        val moves = ArrayList<UciMove>(40)
        val board = pos.board
        val side = pos.turn
        val enemy = other(side)
        val epIdx = if (pos.ep != "-") sqFromName(pos.ep) else -1

        for (i in 0 until 64) {
            val pc = board[i]
            if (pc == '.' || colorOf(pc) != side) continue
            val f = fileOf(i)
            val r = rankOf(i)
            when (pc.lowercaseChar()) {
                'p' -> {
                    val dir = if (side == 'w') 1 else -1
                    val startRank = if (side == 'w') 1 else 6
                    val promoRank = if (side == 'w') 7 else 0
                    val nr = r + dir
                    if (nr in 0..7) {
                        val oneStep = idx(f, nr)
                        if (board[oneStep] == '.') {
                            if (nr == promoRank) {
                                for (pr in charArrayOf('q', 'r', 'b', 'n')) moves.add(UciMove(i, oneStep, pr))
                            } else {
                                moves.add(UciMove(i, oneStep))
                                if (r == startRank) {
                                    val twoStep = idx(f, r + 2 * dir)
                                    if (board[twoStep] == '.') moves.add(UciMove(i, twoStep))
                                }
                            }
                        }
                        for (df in intArrayOf(-1, 1)) {
                            val nf = f + df
                            if (nf in 0..7) {
                                val target = idx(nf, nr)
                                val tpc = board[target]
                                if ((tpc != '.' && colorOf(tpc) == enemy) || target == epIdx) {
                                    if (nr == promoRank) {
                                        for (pr in charArrayOf('q', 'r', 'b', 'n')) moves.add(UciMove(i, target, pr))
                                    } else {
                                        moves.add(UciMove(i, target))
                                    }
                                }
                            }
                        }
                    }
                }
                'n' -> {
                    val deltas = arrayOf(
                        intArrayOf(1, 2), intArrayOf(2, 1), intArrayOf(-1, 2), intArrayOf(-2, 1),
                        intArrayOf(1, -2), intArrayOf(2, -1), intArrayOf(-1, -2), intArrayOf(-2, -1)
                    )
                    for (d in deltas) {
                        val nf = f + d[0]
                        val nr = r + d[1]
                        if (nf in 0..7 && nr in 0..7) {
                            val target = idx(nf, nr)
                            if (colorOf(board[target]) != side) moves.add(UciMove(i, target))
                        }
                    }
                }
                'b', 'r', 'q' -> {
                    val dirs = when (pc.lowercaseChar()) {
                        'b' -> arrayOf(intArrayOf(1, 1), intArrayOf(1, -1), intArrayOf(-1, 1), intArrayOf(-1, -1))
                        'r' -> arrayOf(intArrayOf(1, 0), intArrayOf(-1, 0), intArrayOf(0, 1), intArrayOf(0, -1))
                        else -> arrayOf(
                            intArrayOf(1, 0), intArrayOf(-1, 0), intArrayOf(0, 1), intArrayOf(0, -1),
                            intArrayOf(1, 1), intArrayOf(1, -1), intArrayOf(-1, 1), intArrayOf(-1, -1)
                        )
                    }
                    for (d in dirs) {
                        var nf = f + d[0]
                        var nr = r + d[1]
                        while (nf in 0..7 && nr in 0..7) {
                            val target = idx(nf, nr)
                            val tpc = board[target]
                            if (tpc == '.') {
                                moves.add(UciMove(i, target))
                            } else {
                                if (colorOf(tpc) == enemy) moves.add(UciMove(i, target))
                                break
                            }
                            nf += d[0]
                            nr += d[1]
                        }
                    }
                }
                'k' -> {
                    for (df in -1..1) {
                        for (dr in -1..1) {
                            if (df == 0 && dr == 0) continue
                            val nf = f + df
                            val nr = r + dr
                            if (nf in 0..7 && nr in 0..7) {
                                val target = idx(nf, nr)
                                if (colorOf(board[target]) != side) moves.add(UciMove(i, target))
                            }
                        }
                    }
                    // Castling
                    if (side == 'w' && i == 60 && !isSquareAttacked(board, 60, 'b')) {
                        if ('K' in pos.castling && board[61] == '.' && board[62] == '.' && board[63] == 'R' &&
                            !isSquareAttacked(board, 61, 'b') && !isSquareAttacked(board, 62, 'b')
                        ) {
                            moves.add(UciMove(60, 62))
                        }
                        if ('Q' in pos.castling && board[59] == '.' && board[58] == '.' && board[57] == '.' && board[56] == 'R' &&
                            !isSquareAttacked(board, 59, 'b') && !isSquareAttacked(board, 58, 'b')
                        ) {
                            moves.add(UciMove(60, 58))
                        }
                    } else if (side == 'b' && i == 4 && !isSquareAttacked(board, 4, 'w')) {
                        if ('k' in pos.castling && board[5] == '.' && board[6] == '.' && board[7] == 'r' &&
                            !isSquareAttacked(board, 5, 'w') && !isSquareAttacked(board, 6, 'w')
                        ) {
                            moves.add(UciMove(4, 6))
                        }
                        if ('q' in pos.castling && board[3] == '.' && board[2] == '.' && board[1] == '.' && board[0] == 'r' &&
                            !isSquareAttacked(board, 3, 'w') && !isSquareAttacked(board, 2, 'w')
                        ) {
                            moves.add(UciMove(4, 2))
                        }
                    }
                }
            }
        }
        return moves
    }

    enum class GameStatus { ONGOING, CHECK, CHECKMATE, STALEMATE }

    fun evaluateGameStatus(pos: ChessPosition): GameStatus {
        val legal = generateLegalMoves(pos)
        val inCheck = kingAttacked(pos.board, pos.turn)
        return when {
            legal.isEmpty() && inCheck -> GameStatus.CHECKMATE
            legal.isEmpty() -> GameStatus.STALEMATE
            inCheck -> GameStatus.CHECK
            else -> GameStatus.ONGOING
        }
    }

    /** Formats a legal move in concise algebraic notation (SAN) for move history. */
    fun toSan(pos: ChessPosition, mv: UciMove): String {
        val pc = pos.board[mv.from]
        val isCapture = pos.board[mv.to] != '.' ||
            ((pc == 'P' || pc == 'p') && fileOf(mv.from) != fileOf(mv.to))
        val base = when {
            (pc == 'K' || pc == 'k') && abs(fileOf(mv.to) - fileOf(mv.from)) == 2 ->
                if (fileOf(mv.to) > fileOf(mv.from)) "O-O" else "O-O-O"
            pc == 'P' || pc == 'p' -> {
                val capPrefix = if (isCapture) "${FILES[fileOf(mv.from)]}x" else ""
                val promo = if (mv.promo != '\u0000') "=${mv.promo.uppercaseChar()}" else ""
                "$capPrefix${sqName(mv.to)}$promo"
            }
            else -> {
                val letter = pc.uppercaseChar()
                val x = if (isCapture) "x" else ""
                "$letter$x${sqName(mv.to)}"
            }
        }
        val next = applyMove(pos, mv)
        val suffix = when (evaluateGameStatus(next)) {
            GameStatus.CHECKMATE -> "#"
            GameStatus.CHECK -> "+"
            else -> ""
        }
        return base + suffix
    }
}

data class ObservedPosition(
    val fen: String,
    val turn: Char,
    val turnGuessed: Boolean,
    val position: ChessCore.ChessPosition
)

/**
 * Exact Kotlin port of PositionTracker from the Chess Helper userscript.
 * Infers side-to-move, castling rights, and en passant square from observed web boards.
 */
class PositionTracker {
    private var prev: CharArray? = null
    private var turn: Char? = null
    private var turnGuessed: Boolean = false
    private val lost = mutableMapOf('K' to false, 'Q' to false, 'k' to false, 'q' to false)
    private var ep: String = "-"

    fun reset() {
        prev = null
        turn = null
        turnGuessed = false
        lost['K'] = false
        lost['Q'] = false
        lost['k'] = false
        lost['q'] = false
        ep = "-"
    }

    fun observe(board: CharArray, last: List<Int>, bottom: Char): ObservedPosition? {
        if (!ChessCore.boardIsSane(board)) return null
        val atStart = ChessCore.sameBoard(board, ChessCore.START_BOARD)
        if (atStart) {
            reset()
            turn = 'w'
        } else if (prev != null && !ChessCore.sameBoard(prev, board)) {
            val p = prev!!
            var changed = 0
            var before = 0
            var after = 0
            for (i in 0 until 64) {
                if (p[i] != board[i]) changed++
                if (p[i] != '.') before++
                if (board[i] != '.') after++
            }
            if (changed > 4 || after > before) {
                lost['K'] = false
                lost['Q'] = false
                lost['k'] = false
                lost['q'] = false
                ep = "-"
            }
            val mover = ChessCore.moverOf(p, board)
            turn = mover?.let { ChessCore.other(it) }
            turnGuessed = false
        }

        val hint = ChessCore.moverFromLast(board, last)
        if (hint != null) {
            turn = ChessCore.other(hint)
            turnGuessed = false
        }
        if (turn == null) {
            turn = if (bottom == 'b') 'b' else 'w'
            turnGuessed = true
        }
        val activeTurn = turn!!
        if (ChessCore.kingAttacked(board, ChessCore.other(activeTurn))) {
            if (ChessCore.kingAttacked(board, activeTurn)) return null
            turn = ChessCore.other(activeTurn)
            turnGuessed = true
        }

        val finalTurn = turn!!
        val need = mapOf(
            'K' to Quad(60, 'K', 63, 'R'),
            'Q' to Quad(60, 'K', 56, 'R'),
            'k' to Quad(4, 'k', 7, 'r'),
            'q' to Quad(4, 'k', 0, 'r')
        )
        val rights = StringBuilder()
        for (key in charArrayOf('K', 'Q', 'k', 'q')) {
            val q = need.getValue(key)
            if (board[q.ki] != q.kc || board[q.ri] != q.rc) lost[key] = true
            if (lost[key] != true) rights.append(key)
        }

        ep = "-"
        if (last.size == 2) {
            for ((a, b) in listOf(last[0] to last[1], last[1] to last[0])) {
                if (a !in 0..63 || b !in 0..63) continue
                val pc = board[b]
                if ((pc == 'P' || pc == 'p') &&
                    ChessCore.fileOf(a) == ChessCore.fileOf(b) &&
                    abs(ChessCore.rankOf(a) - ChessCore.rankOf(b)) == 2 &&
                    board[a] == '.'
                ) {
                    val mid = ChessCore.idx(ChessCore.fileOf(a), (ChessCore.rankOf(a) + ChessCore.rankOf(b)) / 2)
                    if ((pc == 'P') == (finalTurn == 'b')) ep = ChessCore.sqName(mid)
                }
            }
        }

        prev = board.copyOf()
        val rightsStr = if (rights.isEmpty()) "-" else rights.toString()
        val fen = ChessCore.boardToFen(board, finalTurn, rightsStr, ep)
        val pos = ChessCore.ChessPosition(board.copyOf(), finalTurn, rightsStr, ep)
        return ObservedPosition(fen, finalTurn, turnGuessed, pos)
    }

    private data class Quad(val ki: Int, val kc: Char, val ri: Int, val rc: Char)
}
