package com.example

import com.example.chess.ChessCore
import com.example.chess.DecisionOptions
import com.example.chess.EngineProfile
import com.example.chess.HumanLikeEngine
import com.example.chess.MoveDecider
import com.example.chess.MoveKind
import com.example.chess.PositionTracker
import com.example.chess.SearchEngine
import com.example.chess.ThinkSpeed
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class ChessCoreTest {

    @Test
    fun startPositionHasTwentyLegalMoves() {
        val pos = ChessCore.startPosition()
        val moves = ChessCore.generateLegalMoves(pos)
        assertEquals(20, moves.size)
    }

    @Test
    fun positionTrackerDetectsTurnAndCastlingRights() {
        val tracker = PositionTracker()
        val start = ChessCore.START_BOARD.copyOf()
        val obs1 = tracker.observe(start, emptyList(), 'w')
        assertNotNull(obs1)
        assertEquals('w', obs1!!.turn)
        assertTrue(obs1.fen.contains("KQkq"))

        val afterE4 = ChessCore.applyUci(start, "e2e4")
        val e2 = ChessCore.sqFromName("e2")
        val e4 = ChessCore.sqFromName("e4")
        val obs2 = tracker.observe(afterE4, listOf(e2, e4), 'w')
        assertNotNull(obs2)
        assertEquals('b', obs2!!.turn)
        assertTrue(obs2.fen.contains(" e3 "))
    }

    @Test
    fun searchEngineFindsBackRankMateInOne() = runTest {
        val mateIn1 = ChessCore.parseFen("6k1/5ppp/8/8/8/8/5PPP/3R2K1 w - - 0 1")!!
        val engine = SearchEngine()
        val out = engine.analyze(mateIn1, movetimeMs = 500L, multiPv = 3, profile = EngineProfile.CLASSICAL)
        assertEquals("d1d8", out.bestMove)
        assertEquals(1, out.candidates.first().mate)
    }

    @Test
    fun humanLikeKeepsAccuracyWithinTargetBand() {
        val meter = HumanLikeEngine.AccuracyMeter()
        val board = ChessCore.START_BOARD.copyOf()
        val cands = listOf(
            HumanLikeEngine.EngineCandidate("e2e4", cp = 35, mate = null),
            HumanLikeEngine.EngineCandidate("d2d4", cp = 30, mate = null),
            HumanLikeEngine.EngineCandidate("g1f3", cp = 15, mate = null),
            HumanLikeEngine.EngineCandidate("c2c4", cp = -15, mate = null),
            HumanLikeEngine.EngineCandidate("b1c3", cp = -55, mate = null),
            HumanLikeEngine.EngineCandidate("a2a3", cp = -110, mate = null),
            HumanLikeEngine.EngineCandidate("h2h4", cp = -180, mate = null),
            HumanLikeEngine.EngineCandidate("f2f4", cp = -240, mate = null)
        )
        val rng = Random(42)
        repeat(40) {
            val picked = HumanLikeEngine.humanPick(board, cands, 1500, meter, rng)
            meter.add(picked.accuracy)
        }
        val avg = meter.mean()
        assertTrue("Expected mean accuracy near 70-85%, was $avg", avg in 66.0..89.0)
    }

    @Test
    fun moveDeciderFastMatePrioritizesForcedMate() = runTest {
        val decider = MoveDecider()
        val matePos = ChessCore.parseFen("6k1/5ppp/8/8/8/8/5PPP/3R2K1 w - - 0 1")!!
        val res = decider.decide(
            position = matePos,
            seenPositions = emptyMap(),
            meter = HumanLikeEngine.AccuracyMeter(),
            opts = DecisionOptions(
                thinkSpeed = ThinkSpeed.FAST,
                fastMate = true,
                useCloudEval = false
            )
        )
        assertNotNull(res)
        assertEquals("d1d8", res!!.move)
        assertEquals(MoveKind.MATE, res.kind)
    }

    @Test
    fun bilingualDescriptionsAndLanguageResolutionWork() {
        val board = ChessCore.START_BOARD.copyOf()
        val mv = ChessCore.parseUci("e2e4")!!
        assertEquals("Move the Pawn e2 to e4", ChessCore.describeMove(board, mv, arabic = false))
        assertEquals("حرّك البيدق e2 إلى e4", ChessCore.describeMove(board, mv, arabic = true))
        assertEquals("Checkmate in 2 moves", ChessCore.evalText(cp = null, mate = 2, arabic = false))
        assertEquals("كش مات في 2 نقلات", ChessCore.evalText(cp = null, mate = 2, arabic = true))
        assertEquals("الأبيض", ChessCore.sideName('w', arabic = true))
        assertEquals("White", ChessCore.sideName('w', arabic = false))
        val arLocale = java.util.Locale.forLanguageTag("ar")
        assertTrue(com.example.data.AppLanguage.ARABIC.resolveIsArabic(java.util.Locale.ENGLISH))
        assertTrue(!com.example.data.AppLanguage.ENGLISH.resolveIsArabic(arLocale))
        assertTrue(com.example.data.AppLanguage.SYSTEM.resolveIsArabic(arLocale))
    }

    @Test
    fun boardThemeEntriesAndLabelsWork() {
        val themes = com.example.chess.BoardTheme.entries
        assertEquals(8, themes.size)
        themes.forEach { theme ->
            assertEquals(theme, com.example.chess.BoardTheme.fromId(theme.id))
            assertTrue(theme.label(isArabic = false).isNotBlank())
            assertTrue(theme.label(isArabic = true).isNotBlank())
        }
    }
}
