package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.chess.BoardTheme
import com.example.chess.ChessCore
import com.example.chess.DecisionOptions
import com.example.chess.DecisionResult
import com.example.chess.EngineProfile
import com.example.chess.HumanLikeEngine
import com.example.chess.MoveDecider
import com.example.chess.ObservedPosition
import com.example.chess.PositionTracker
import com.example.chess.PresetPosition
import com.example.chess.SearchEngine
import com.example.chess.SideChoice
import com.example.chess.ThinkSpeed
import com.example.data.AppLanguage
import com.example.data.HelperFeatureKey
import com.example.data.HelperSettings
import com.example.data.SettingsRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONObject
import kotlin.random.Random

data class MoveHistoryEntry(
    val previousPosition: ChessCore.ChessPosition,
    val move: ChessCore.UciMove,
    val san: String,
    val moveNumber: Int,
    val isWhite: Boolean
)

data class BoardUiState(
    val position: ChessCore.ChessPosition = ChessCore.startPosition(),
    val history: List<MoveHistoryEntry> = emptyList(),
    val flipped: Boolean = false,
    val selectedSquare: Int? = null,
    val legalDestinations: Set<Int> = emptySet(),
    val lastMove: Pair<Int, Int>? = null,
    val pendingPromotion: Pair<Int, Int>? = null,
    val gameStatus: ChessCore.GameStatus = ChessCore.GameStatus.ONGOING,
    val isThinking: Boolean = false,
    val suggestion: DecisionResult? = null,
    val suggestedMove: ChessCore.UciMove? = null,
    val statusHeadline: String = "Ready to analyze",
    val statusDetail: String = "Tap any piece or load a puzzle",
    val evalWhiteCp: Int = 0,
    val evalWhiteMate: Int? = null,
    val accuracyMean: Double = HumanLikeEngine.ACC_TARGET,
    val accuracyCount: Int = 0,
    val debugLines: List<String> = emptyList()
)

data class WebHelperUiState(
    val currentUrl: String = "https://lichess.org/training",
    val pageTitle: String = "Lichess Puzzles",
    val readerKind: String = "none",
    val boardDetected: Boolean = false,
    val boardFlipped: Boolean = false,
    val bottomColor: Char = 'w',
    val turn: Char? = null,
    val turnGuessed: Boolean = false,
    val isThinking: Boolean = false,
    val headline: String = "Looking for a chess board…",
    val detail: String = "Open lichess.org, chess.com, or any HTML/SVG chess board.",
    val isWarning: Boolean = false,
    val suggestedMove: ChessCore.UciMove? = null,
    val decision: DecisionResult? = null,
    val overlayVersion: Long = 0L,
    val accuracyMean: Double = HumanLikeEngine.ACC_TARGET,
    val accuracyCount: Int = 0,
    val debugLines: List<String> = emptyList()
)

class ChessHelperViewModel(application: Application) : AndroidViewModel(application) {
    private val settingsRepo = SettingsRepository(application.applicationContext)
    private val moveDecider = MoveDecider()
    private val cpuEngine = SearchEngine()

    val settings: StateFlow<HelperSettings> = settingsRepo.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, HelperSettings())

    private val _boardState = MutableStateFlow(BoardUiState())
    val boardState: StateFlow<BoardUiState> = _boardState.asStateFlow()

    private val _webState = MutableStateFlow(WebHelperUiState())
    val webState: StateFlow<WebHelperUiState> = _webState.asStateFlow()

    private val _showAutoMoveDialog = MutableStateFlow(false)
    val showAutoMoveDialog: StateFlow<Boolean> = _showAutoMoveDialog.asStateFlow()

    private val boardMeter = HumanLikeEngine.AccuracyMeter()
    private val boardSeen = HashMap<String, Int>()
    private var boardExpectedAfter: CharArray? = null
    private var boardExpectedAcc: Double? = null
    private var boardAnalysisJob: Job? = null
    private var cpuReplyJob: Job? = null
    private var autoMoveJob: Job? = null

    private val webTracker = PositionTracker()
    private val webMeter = HumanLikeEngine.AccuracyMeter()
    private val webSeen = HashMap<String, Int>()
    private var webExpectedAfter: CharArray? = null
    private var webExpectedAcc: Double? = null
    private var webLastPosKey: String = ""
    private var webLastObservedBoard: CharArray? = null
    private var webLastObservedLast: List<Int> = emptyList()
    private var webLastObservedBottom: Char = 'w'
    private var webLastObservedFlipped: Boolean = false
    private var webLastObservedKind: String = "none"
    private var webAnalysisJob: Job? = null

    init {
        boardSeen[_boardState.value.position.positionKey()] = 1
        viewModelScope.launch {
            settings.collect { current ->
                val ar = current.language.resolveIsArabic()
                if (!_webState.value.boardDetected) {
                    _webState.update {
                        it.copy(
                            headline = if (ar) "جارٍ البحث عن رقعة شطرنج…" else "Looking for a chess board…",
                            detail = if (ar) "افتح lichess.org أو chess.com أو أي موقع شطرنج." else "Open lichess.org, chess.com, or any HTML/SVG chess board."
                        )
                    }
                }
                triggerBoardAnalysis(current)
                reanalyzeWebPosition(current)
            }
        }
    }

    // ==================== Settings Mutations ====================

    fun toggleEnabled() = updateSettings { it.copy(enabled = !it.enabled) }
    fun toggleAggressive() = updateSettings { it.copy(aggressive = !it.aggressive) }
    fun toggleFastMate() = updateSettings { it.copy(fastMate = !it.fastMate) }
    fun toggleAvoidDraws() = updateSettings { it.copy(avoidDraws = !it.avoidDraws) }
    fun toggleHumanLike() = updateSettings { it.copy(humanLike = !it.humanLike) }
    fun toggleHideDebug() = updateSettings { it.copy(hideDebug = !it.hideDebug) }
    fun toggleBothSides() = updateSettings { it.copy(bothSides = !it.bothSides) }
    fun toggleCloudEval() = updateSettings { it.copy(useCloudEval = !it.useCloudEval) }
    fun toggleQuickControls() = updateSettings { it.copy(showQuickControls = !it.showQuickControls) }
    fun togglePlayVsComputer() = updateSettings { it.copy(playVsComputer = !it.playVsComputer) }
    fun cycleThinkSpeed() = updateSettings { it.copy(thinkSpeed = it.thinkSpeed.next()) }
    fun setThinkSpeed(speed: ThinkSpeed) = updateSettings { it.copy(thinkSpeed = speed) }
    fun cycleSide() = updateSettings { it.copy(side = it.side.next()) }
    fun setSide(side: SideChoice) = updateSettings { it.copy(side = side) }
    fun cycleBoardTheme() = updateSettings { it.copy(boardTheme = it.boardTheme.next()) }
    fun setBoardTheme(theme: BoardTheme) = updateSettings { it.copy(boardTheme = theme) }
    fun setLanguage(lang: AppLanguage) = updateSettings { it.copy(language = lang) }
    fun toggleLanguage() = updateSettings { it.copy(language = it.language.nextToggle()) }
    fun acceptLegalAgreement() = updateSettings {
        it.copy(
            legalAgreementAccepted = true,
            legalAgreementAcceptedAt = System.currentTimeMillis()
        )
    }
    fun revokeLegalAgreement() = updateSettings {
        it.copy(
            legalAgreementAccepted = false,
            legalAgreementAcceptedAt = 0L
        )
    }

    fun setEloText(raw: String) {
        val cleaned = raw.filter { it.isDigit() }.take(4)
        updateSettings { it.copy(eloText = cleaned) }
    }

    fun toggleFeatureVisibility(key: HelperFeatureKey) {
        updateSettings { cur ->
            val next = cur.hiddenFeatures.toMutableSet()
            if (key.id in next) next.remove(key.id) else next.add(key.id)
            cur.copy(hiddenFeatures = next)
        }
    }

    fun requestAutoMoveToggle() {
        if (settings.value.autoMovePractice) {
            updateSettings { it.copy(autoMovePractice = false) }
        } else {
            _showAutoMoveDialog.value = true
        }
    }

    fun confirmAutoMoveEnable() {
        _showAutoMoveDialog.value = false
        updateSettings { it.copy(autoMovePractice = true) }
    }

    fun dismissAutoMoveDialog() {
        _showAutoMoveDialog.value = false
    }

    private fun updateSettings(transform: (HelperSettings) -> HelperSettings) {
        viewModelScope.launch { settingsRepo.update(transform) }
    }

    // ==================== Interactive Board Actions ====================

    fun onSquareTap(sq: Int) {
        val state = _boardState.value
        val pos = state.position
        if (state.gameStatus == ChessCore.GameStatus.CHECKMATE ||
            state.gameStatus == ChessCore.GameStatus.STALEMATE
        ) return

        val selected = state.selectedSquare
        val tappedPiece = pos.board[sq]

        if (selected != null && sq in state.legalDestinations) {
            val legalMoves = ChessCore.generateLegalMoves(pos).filter { it.from == selected && it.to == sq }
            if (legalMoves.size > 1 && legalMoves.any { it.promo != '\u0000' }) {
                _boardState.update { it.copy(pendingPromotion = selected to sq) }
                return
            }
            legalMoves.firstOrNull()?.let { applyUserOrEngineMove(it) }
            return
        }

        if (tappedPiece != '.' && ChessCore.colorOf(tappedPiece) == pos.turn) {
            val dests = ChessCore.generateLegalMoves(pos)
                .filter { it.from == sq }
                .map { it.to }
                .toSet()
            _boardState.update { it.copy(selectedSquare = sq, legalDestinations = dests) }
        } else {
            _boardState.update { it.copy(selectedSquare = null, legalDestinations = emptySet()) }
        }
    }

    fun onPromotionSelected(promoChar: Char) {
        val pending = _boardState.value.pendingPromotion ?: return
        _boardState.update { it.copy(pendingPromotion = null) }
        applyUserOrEngineMove(ChessCore.UciMove(pending.first, pending.second, promoChar))
    }

    fun cancelPromotion() {
        _boardState.update { it.copy(pendingPromotion = null, selectedSquare = null, legalDestinations = emptySet()) }
    }

    fun playSuggestedMove() {
        val mv = _boardState.value.suggestedMove ?: return
        val legal = ChessCore.generateLegalMoves(_boardState.value.position)
        val matched = legal.firstOrNull { it.from == mv.from && it.to == mv.to && it.promo == mv.promo }
            ?: legal.firstOrNull { it.from == mv.from && it.to == mv.to }
            ?: return
        applyUserOrEngineMove(matched)
    }

    private fun applyUserOrEngineMove(mv: ChessCore.UciMove) {
        cpuReplyJob?.cancel()
        autoMoveJob?.cancel()
        val cur = _boardState.value
        val pos = cur.position
        val san = ChessCore.toSan(pos, mv)
        val nextPos = ChessCore.applyMove(pos, mv)

        if (boardExpectedAfter != null && ChessCore.sameBoard(boardExpectedAfter, nextPos.board) && boardExpectedAcc != null) {
            boardMeter.add(boardExpectedAcc!!)
        }
        boardExpectedAfter = null
        boardExpectedAcc = null

        val key = nextPos.positionKey()
        boardSeen[key] = (boardSeen[key] ?: 0) + 1

        val status = ChessCore.evaluateGameStatus(nextPos)
        val entry = MoveHistoryEntry(
            previousPosition = pos,
            move = mv,
            san = san,
            moveNumber = pos.fullMove,
            isWhite = pos.turn == 'w'
        )
        _boardState.update {
            it.copy(
                position = nextPos,
                history = it.history + entry,
                selectedSquare = null,
                legalDestinations = emptySet(),
                lastMove = mv.from to mv.to,
                gameStatus = status,
                suggestedMove = null,
                accuracyMean = boardMeter.mean(),
                accuracyCount = boardMeter.count
            )
        }

        val cfg = settings.value
        val myColor = effectiveBoardSide(cfg, _boardState.value.flipped)
        if (cfg.playVsComputer && nextPos.turn != myColor &&
            status != ChessCore.GameStatus.CHECKMATE &&
            status != ChessCore.GameStatus.STALEMATE
        ) {
            scheduleComputerReply(nextPos, cfg.language.resolveIsArabic())
        } else {
            triggerBoardAnalysis(cfg)
        }
    }

    private fun scheduleComputerReply(pos: ChessCore.ChessPosition, ar: Boolean) {
        cpuReplyJob?.cancel()
        boardAnalysisJob?.cancel()
        _boardState.update {
            it.copy(
                isThinking = true,
                suggestedMove = null,
                statusHeadline = if (ar) "الكمبيوتر يفكر…" else "Computer thinking…",
                statusDetail = if (ar) "دور ${ChessCore.sideName(pos.turn, true)}"
                else "${ChessCore.sideName(pos.turn, false)} to move"
            )
        }
        cpuReplyJob = viewModelScope.launch {
            delay(320L)
            val res = cpuEngine.analyze(pos, movetimeMs = 550L, multiPv = 3, profile = EngineProfile.CLASSICAL)
            val mv = ChessCore.parseUci(res.bestMove) ?: return@launch
            applyUserOrEngineMove(mv)
        }
    }

    fun undoMove() {
        val cur = _boardState.value
        if (cur.history.isEmpty()) return
        cpuReplyJob?.cancel()
        autoMoveJob?.cancel()
        val last = cur.history.last()
        val remaining = cur.history.dropLast(1)
        val prevLastMove = remaining.lastOrNull()?.let { it.move.from to it.move.to }
        val status = ChessCore.evaluateGameStatus(last.previousPosition)
        _boardState.update {
            it.copy(
                position = last.previousPosition,
                history = remaining,
                selectedSquare = null,
                legalDestinations = emptySet(),
                lastMove = prevLastMove,
                gameStatus = status,
                suggestedMove = null
            )
        }
        triggerBoardAnalysis(settings.value)
    }

    fun flipBoard() {
        _boardState.update { it.copy(flipped = !it.flipped) }
        triggerBoardAnalysis(settings.value)
    }

    fun resetBoard() {
        loadFen(ChessCore.startPosition().toFen())
    }

    fun loadPreset(preset: PresetPosition) {
        loadFen(preset.fen)
    }

    fun loadFen(fen: String): Boolean {
        val parsed = ChessCore.parseFen(fen) ?: return false
        cpuReplyJob?.cancel()
        autoMoveJob?.cancel()
        boardMeter.reset()
        boardSeen.clear()
        boardSeen[parsed.positionKey()] = 1
        boardExpectedAfter = null
        boardExpectedAcc = null

        val status = ChessCore.evaluateGameStatus(parsed)
        _boardState.update {
            it.copy(
                position = parsed,
                history = emptyList(),
                selectedSquare = null,
                legalDestinations = emptySet(),
                lastMove = null,
                pendingPromotion = null,
                gameStatus = status,
                suggestedMove = null,
                suggestion = null,
                accuracyMean = boardMeter.mean(),
                accuracyCount = boardMeter.count
            )
        }
        triggerBoardAnalysis(settings.value)
        return true
    }

    private fun effectiveBoardSide(cfg: HelperSettings, flipped: Boolean): Char = when (cfg.side) {
        SideChoice.WHITE -> 'w'
        SideChoice.BLACK -> 'b'
        SideChoice.AUTO -> if (flipped) 'b' else 'w'
    }

    private fun triggerBoardAnalysis(cfg: HelperSettings) {
        boardAnalysisJob?.cancel()
        autoMoveJob?.cancel()

        val ar = cfg.language.resolveIsArabic()
        val state = _boardState.value
        val pos = state.position
        val mySide = effectiveBoardSide(cfg, state.flipped)

        if (state.gameStatus == ChessCore.GameStatus.CHECKMATE) {
            val winner = ChessCore.sideName(ChessCore.other(pos.turn), ar)
            _boardState.update {
                it.copy(
                    isThinking = false,
                    suggestedMove = null,
                    statusHeadline = if (ar) "كش مات — فاز $winner" else "Checkmate — $winner wins",
                    statusDetail = if (ar) "حمّل وضعية جديدة أو تراجع عن نقلة" else "Load a new position or undo a move",
                    debugLines = buildBoardDebug(pos, mySide, null, ar)
                )
            }
            return
        }
        if (state.gameStatus == ChessCore.GameStatus.STALEMATE) {
            _boardState.update {
                it.copy(
                    isThinking = false,
                    suggestedMove = null,
                    statusHeadline = if (ar) "تعادل بالردب (Stalemate)" else "Stalemate — Draw",
                    statusDetail = if (ar) "لا توجد نقلات قانونية متاحة" else "No legal moves remaining",
                    debugLines = buildBoardDebug(pos, mySide, null, ar)
                )
            }
            return
        }

        if (!cfg.enabled) {
            _boardState.update {
                it.copy(
                    isThinking = false,
                    suggestedMove = null,
                    statusHeadline = if (ar) "المساعد متوقف" else "Helper is OFF",
                    statusDetail = if (ar) "قم بتفعيل المساعد لتحليل الوضعيات" else "Turn Helper ON to analyze positions",
                    debugLines = buildBoardDebug(pos, mySide, null, ar)
                )
            }
            return
        }

        if (!cfg.bothSides && pos.turn != mySide) {
            _boardState.update {
                it.copy(
                    isThinking = false,
                    suggestedMove = null,
                    statusHeadline = if (ar) "في انتظار الخصم…" else "Waiting for opponent…",
                    statusDetail = if (ar) {
                        "أنت تلعب بـ ${ChessCore.sideName(mySide, true)} • الدور لـ ${ChessCore.sideName(pos.turn, true)}"
                    } else {
                        "You play ${ChessCore.sideName(mySide, false)} • ${ChessCore.sideName(pos.turn, false)}'s turn"
                    },
                    debugLines = buildBoardDebug(pos, mySide, null, ar)
                )
            }
            return
        }

        _boardState.update {
            it.copy(
                isThinking = true,
                statusHeadline = if (ar) "جارٍ التفكير…" else "Thinking…",
                statusDetail = if (ar) {
                    "${if (cfg.aggressive) "هجومي" else "كلاسيكي"} • ${cfg.thinkSpeed.label(true)}"
                } else {
                    "${if (cfg.aggressive) "Aggressive" else "Normal"} • ${cfg.thinkSpeed.label(false)}"
                }
            )
        }

        boardAnalysisJob = viewModelScope.launch {
            val opts = DecisionOptions(
                thinkSpeed = cfg.thinkSpeed,
                elo = cfg.eloNumber(),
                humanLike = cfg.humanLike,
                aggressive = cfg.aggressive,
                fastMate = cfg.fastMate,
                avoidDraws = cfg.avoidDraws,
                useCloudEval = cfg.useCloudEval,
                isArabic = ar
            )
            val result = moveDecider.decide(pos, boardSeen, boardMeter, opts)
            if (result == null) {
                _boardState.update {
                    it.copy(
                        isThinking = false,
                        statusHeadline = if (ar) "لا توجد نقلات قانونية" else "No legal moves",
                        statusDetail = ""
                    )
                }
                return@launch
            }
            val mv = ChessCore.parseUci(result.move)
            if (mv == null) {
                _boardState.update { it.copy(isThinking = false) }
                return@launch
            }

            boardExpectedAfter = ChessCore.applyMoveToBoard(pos.board, mv)
            boardExpectedAcc = result.accuracy

            val sign = if (pos.turn == 'w') 1 else -1
            val whiteCp = (result.cp ?: 0) * sign
            val whiteMate = result.mate?.times(sign)

            val headline = ChessCore.describeMove(pos.board, mv, ar)
            val evalStr = ChessCore.evalText(result.cp, result.mate, ar)
            val engineRow = if (ar) "المحرك: ${result.engineLabel} (عمق ${result.depth})"
            else "Engine: ${result.engineLabel} (d${result.depth})"
            val detail = listOfNotNull(
                result.note,
                evalStr.takeIf { it.isNotEmpty() },
                engineRow
            ).joinToString("\n")

            _boardState.update {
                it.copy(
                    isThinking = false,
                    suggestion = result,
                    suggestedMove = mv,
                    statusHeadline = headline,
                    statusDetail = detail,
                    evalWhiteCp = whiteCp,
                    evalWhiteMate = whiteMate,
                    accuracyMean = boardMeter.mean(),
                    accuracyCount = boardMeter.count,
                    debugLines = buildBoardDebug(pos, mySide, result, ar)
                )
            }

            if (cfg.autoMovePractice && pos.turn == mySide && cfg.playVsComputer) {
                val waitMs = if (cfg.humanLike) {
                    700L + Random.nextLong(1000L)
                } else {
                    280L
                }
                autoMoveJob = viewModelScope.launch {
                    delay(waitMs)
                    if (settings.value.autoMovePractice && _boardState.value.position == pos) {
                        applyUserOrEngineMove(mv)
                    }
                }
            }
        }
    }

    private fun buildBoardDebug(
        pos: ChessCore.ChessPosition,
        mySide: Char,
        res: DecisionResult?,
        ar: Boolean
    ): List<String> = buildList {
        if (ar) {
            add("الوضع: الرقعة المحلية • لوني: ${ChessCore.sideName(mySide, true)} • الدور: ${ChessCore.sideName(pos.turn, true)}")
            add("FEN: ${pos.toFen()}")
            if (res != null) {
                add("المحرك: ${res.engineLabel} • العمق ${res.depth} • المرشحات: ${res.candidates.size}")
            }
            val accText = if (boardMeter.count > 0) {
                "${"%.1f".format(boardMeter.mean())}% خلال ${boardMeter.count} نقلات"
            } else "لا توجد نقلات بعد"
            add("مقياس الدقة: $accText (الهدف البشري: ${HumanLikeEngine.ACC_LOW}-${HumanLikeEngine.ACC_HIGH}%)")
        } else {
            add("Mode: Native Board • I am ${ChessCore.sideName(mySide)} • Turn: ${ChessCore.sideName(pos.turn)}")
            add("FEN: ${pos.toFen()}")
            if (res != null) {
                add("Engine: ${res.engineLabel} • Depth ${res.depth} • Candidates: ${res.candidates.size}")
            }
            val accText = if (boardMeter.count > 0) {
                "${"%.1f".format(boardMeter.mean())}% over ${boardMeter.count} moves"
            } else "no moves yet"
            add("Accuracy meter: $accText (Human-Like target: ${HumanLikeEngine.ACC_LOW}-${HumanLikeEngine.ACC_HIGH}%)")
        }
        res?.trail?.forEach { add("! $it") }
    }

    // ==================== Web Helper Bridge ====================

    fun updateWebUrl(url: String, title: String? = null) {
        _webState.update {
            it.copy(
                currentUrl = url,
                pageTitle = title?.takeIf { t -> t.isNotBlank() } ?: it.pageTitle
            )
        }
    }

    fun onWebBoardLost() {
        webAnalysisJob?.cancel()
        webLastObservedBoard = null
        val ar = settings.value.language.resolveIsArabic()
        _webState.update {
            it.copy(
                boardDetected = false,
                isThinking = false,
                suggestedMove = null,
                headline = if (ar) "جارٍ البحث عن رقعة شطرنج…" else "Looking for a chess board…",
                detail = if (ar) "انتقل إلى رقعة شطرنج (مثل lichess.org أو chess.com)."
                else "Navigate to a chess board (e.g. lichess.org/training or chess.com/analysis).",
                isWarning = false,
                overlayVersion = it.overlayVersion + 1
            )
        }
    }

    fun onWebBoardPayload(jsonPayload: String) {
        viewModelScope.launch {
            try {
                val obj = JSONObject(jsonPayload)
                val boardStr = obj.optString("board", "")
                if (boardStr.length != 64) return@launch
                val board = boardStr.toCharArray()
                val flipped = obj.optBoolean("flipped", false)
                val bottom = if (obj.optString("bottom", "w") == "b") 'b' else 'w'
                val kind = obj.optString("kind", "generic")
                val lastArr = obj.optJSONArray("last")
                val last = buildList {
                    if (lastArr != null) {
                        for (i in 0 until lastArr.length()) add(lastArr.optInt(i))
                    }
                }

                webLastObservedBoard = board
                webLastObservedLast = last
                webLastObservedBottom = bottom
                webLastObservedFlipped = flipped
                webLastObservedKind = kind

                processObservedWebBoard(board, last, bottom, flipped, kind, fresh = true, cfg = settings.value)
            } catch (_: Exception) {
                // Ignore malformed transient DOM snapshot
            }
        }
    }

    private fun reanalyzeWebPosition(cfg: HelperSettings) {
        val board = webLastObservedBoard ?: return
        processObservedWebBoard(
            board = board,
            last = webLastObservedLast,
            bottom = webLastObservedBottom,
            flipped = webLastObservedFlipped,
            kind = webLastObservedKind,
            fresh = false,
            cfg = cfg
        )
    }

    private fun processObservedWebBoard(
        board: CharArray,
        last: List<Int>,
        bottom: Char,
        flipped: Boolean,
        kind: String,
        fresh: Boolean,
        cfg: HelperSettings
    ) {
        webAnalysisJob?.cancel()
        val ar = cfg.language.resolveIsArabic()
        val obs: ObservedPosition? = webTracker.observe(board, last, bottom)
        val mySide = when (cfg.side) {
            SideChoice.WHITE -> 'w'
            SideChoice.BLACK -> 'b'
            SideChoice.AUTO -> bottom
        }

        if (obs == null) {
            _webState.update {
                it.copy(
                    boardDetected = true,
                    readerKind = kind,
                    boardFlipped = flipped,
                    bottomColor = bottom,
                    turn = null,
                    isThinking = false,
                    suggestedMove = null,
                    headline = if (ar) "في انتظار وضعية صالحة…" else "Waiting for valid position…",
                    detail = if (ar) "قد تكون إحدى القطع قيد الحركة على الصفحة." else "A piece may be mid-animation on the page.",
                    isWarning = true,
                    overlayVersion = it.overlayVersion + 1
                )
            }
            return
        }

        val key = board.concatToString() + obs.turn
        if (fresh) {
            if (ChessCore.sameBoard(board, ChessCore.START_BOARD)) {
                webMeter.reset()
                webSeen.clear()
                webExpectedAfter = null
            }
            if (webExpectedAfter != null && ChessCore.sameBoard(webExpectedAfter, board) && webExpectedAcc != null) {
                webMeter.add(webExpectedAcc!!)
            }
            webExpectedAfter = null
            webExpectedAcc = null
            if (webLastPosKey != key) {
                webSeen[key] = (webSeen[key] ?: 0) + 1
            }
            webLastPosKey = key
        }

        if (!cfg.enabled) {
            _webState.update {
                it.copy(
                    boardDetected = true,
                    readerKind = kind,
                    boardFlipped = flipped,
                    bottomColor = bottom,
                    turn = obs.turn,
                    turnGuessed = obs.turnGuessed,
                    isThinking = false,
                    suggestedMove = null,
                    headline = if (ar) "المساعد متوقف" else "Helper is OFF",
                    detail = if (ar) "قم بتفعيل المساعد لإظهار الأسهم المقترحة." else "Toggle Helper ON to draw move suggestions.",
                    isWarning = false,
                    overlayVersion = it.overlayVersion + 1,
                    debugLines = buildWebDebug(kind, bottom, mySide, obs, null, ar)
                )
            }
            return
        }

        if (!cfg.bothSides && obs.turn != mySide) {
            val guessedNote = if (obs.turnGuessed) {
                if (ar) "\n(تم تخمين الدور — اضبط خيار «لوني» إذا كان غير صحيح.)"
                else "\n(Turn was guessed — set My Piece if wrong.)"
            } else ""
            _webState.update {
                it.copy(
                    boardDetected = true,
                    readerKind = kind,
                    boardFlipped = flipped,
                    bottomColor = bottom,
                    turn = obs.turn,
                    turnGuessed = obs.turnGuessed,
                    isThinking = false,
                    suggestedMove = null,
                    headline = if (ar) "في انتظار الخصم…" else "Waiting for opponent…",
                    detail = if (ar) {
                        "أنت تلعب بـ ${ChessCore.sideName(mySide, true)} • الدور لـ ${ChessCore.sideName(obs.turn, true)}.$guessedNote"
                    } else {
                        "You play ${ChessCore.sideName(mySide)} • ${ChessCore.sideName(obs.turn)}'s turn.$guessedNote"
                    },
                    isWarning = false,
                    overlayVersion = it.overlayVersion + 1,
                    debugLines = buildWebDebug(kind, bottom, mySide, obs, null, ar)
                )
            }
            return
        }

        _webState.update {
            it.copy(
                boardDetected = true,
                readerKind = kind,
                boardFlipped = flipped,
                bottomColor = bottom,
                turn = obs.turn,
                turnGuessed = obs.turnGuessed,
                isThinking = true,
                headline = if (ar) "جارٍ التفكير…" else "Thinking…",
                detail = if (ar) {
                    "${if (cfg.aggressive) "هجومي" else "كلاسيكي"} • ${cfg.thinkSpeed.label(true)}"
                } else {
                    "${if (cfg.aggressive) "Aggressive" else "Normal"} • ${cfg.thinkSpeed.label(false)}"
                },
                isWarning = false
            )
        }

        webAnalysisJob = viewModelScope.launch {
            val opts = DecisionOptions(
                thinkSpeed = cfg.thinkSpeed,
                elo = cfg.eloNumber(),
                humanLike = cfg.humanLike,
                aggressive = cfg.aggressive,
                fastMate = cfg.fastMate,
                avoidDraws = cfg.avoidDraws,
                useCloudEval = cfg.useCloudEval,
                isArabic = ar
            )
            val res = moveDecider.decide(obs.position, webSeen, webMeter, opts)
            if (res == null) {
                _webState.update {
                    it.copy(
                        isThinking = false,
                        suggestedMove = null,
                        headline = if (ar) "لا توجد نقلات قانونية" else "No legal moves found",
                        detail = if (ar) "يبدو أن المباراة انتهت." else "The position appears to be finished.",
                        isWarning = false,
                        overlayVersion = it.overlayVersion + 1
                    )
                }
                return@launch
            }
            val mv = ChessCore.parseUci(res.move)
            val pc = if (mv != null) board[mv.from] else '.'
            if (mv == null || pc == '.' || ChessCore.colorOf(pc) != obs.turn) {
                _webState.update {
                    it.copy(
                        isThinking = false,
                        suggestedMove = null,
                        headline = if (ar) "تغيرت الوضعية أثناء البحث" else "Position changed mid-search",
                        detail = if (ar) "سيتم المحاولة تلقائياً في النقلة التالية." else "Retrying automatically on next move.",
                        isWarning = true,
                        overlayVersion = it.overlayVersion + 1
                    )
                }
                return@launch
            }

            webExpectedAfter = ChessCore.applyMoveToBoard(board, mv)
            webExpectedAcc = res.accuracy

            val evalLine = ChessCore.evalText(res.cp, res.mate, ar)
            val engineRow = if (ar) "المحرك: ${res.engineLabel} (عمق ${res.depth})"
            else "Engine: ${res.engineLabel} (d${res.depth})"
            val guessedLine = if (obs.turnGuessed) {
                if (ar) "(تم تخمين الدور)" else "(Turn was guessed)"
            } else null
            val detail = listOfNotNull(
                res.note,
                evalLine.takeIf { it.isNotEmpty() },
                engineRow,
                guessedLine
            ).joinToString("\n")

            _webState.update {
                it.copy(
                    isThinking = false,
                    suggestedMove = mv,
                    decision = res,
                    headline = ChessCore.describeMove(board, mv, ar),
                    detail = detail,
                    isWarning = false,
                    overlayVersion = it.overlayVersion + 1,
                    accuracyMean = webMeter.mean(),
                    accuracyCount = webMeter.count,
                    debugLines = buildWebDebug(kind, bottom, mySide, obs, res, ar)
                )
            }
        }
    }

    private fun buildWebDebug(
        kind: String,
        bottom: Char,
        mySide: Char,
        obs: ObservedPosition,
        res: DecisionResult?,
        ar: Boolean
    ): List<String> = buildList {
        if (ar) {
            add(
                "القارئ: $kind، الأسفل: ${ChessCore.sideName(bottom, true)} • لوني: ${ChessCore.sideName(mySide, true)} • الدور: ${ChessCore.sideName(obs.turn, true)}" +
                    if (obs.turnGuessed) " (تخمين)" else ""
            )
            if (res != null) {
                add("المحرك: ${res.engineLabel} • العمق ${res.depth} • الخطوط: ${res.candidates.size}")
            }
            val accText = if (webMeter.count > 0) {
                "${"%.1f".format(webMeter.mean())}% خلال ${webMeter.count} نقلات"
            } else "لا توجد نقلات بعد"
            add("الدقة: $accText (الأسلوب البشري يحافظ على ${HumanLikeEngine.ACC_LOW}-${HumanLikeEngine.ACC_HIGH}%)")
        } else {
            add(
                "Reader: $kind, bottom: ${ChessCore.sideName(bottom)} • I am ${ChessCore.sideName(mySide)} • Turn: ${ChessCore.sideName(obs.turn)}" +
                    if (obs.turnGuessed) " (guessed)" else ""
            )
            if (res != null) {
                add("Engine: ${res.engineLabel} • Depth ${res.depth} • Lines: ${res.candidates.size}")
            }
            val accText = if (webMeter.count > 0) {
                "${"%.1f".format(webMeter.mean())}% over ${webMeter.count} moves"
            } else "no moves yet"
            add("Accuracy: $accText (Human-Like keeps ${HumanLikeEngine.ACC_LOW}-${HumanLikeEngine.ACC_HIGH}%)")
        }
        res?.trail?.forEach { add("! $it") }
    }
}
