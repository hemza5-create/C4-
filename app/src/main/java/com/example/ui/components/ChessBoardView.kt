package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.chess.BoardTheme
import com.example.chess.ChessCore
import com.example.chess.HumanLikeEngine
import com.example.ui.theme.AppSurfaceAlpha
import com.example.ui.theme.BoardDarkClassic
import com.example.ui.theme.BoardDarkCosmic
import com.example.ui.theme.BoardDarkEmerald
import com.example.ui.theme.BoardDarkObsidian
import com.example.ui.theme.BoardDarkOcean
import com.example.ui.theme.BoardDarkRosewood
import com.example.ui.theme.BoardDarkRoyal
import com.example.ui.theme.BoardDarkWalnut
import com.example.ui.theme.BoardLightClassic
import com.example.ui.theme.BoardLightCosmic
import com.example.ui.theme.BoardLightEmerald
import com.example.ui.theme.BoardLightObsidian
import com.example.ui.theme.BoardLightOcean
import com.example.ui.theme.BoardLightRosewood
import com.example.ui.theme.BoardLightRoyal
import com.example.ui.theme.BoardLightWalnut
import com.example.ui.theme.CheckHighlight
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LastMoveHighlight
import com.example.ui.theme.LegalMoveDot
import com.example.ui.theme.SelectedSquareHighlight
import com.example.ui.theme.SlateObsidian
import com.example.ui.theme.SlateOutline
import com.example.ui.theme.TacticalBlue
import com.example.ui.theme.TacticalBlueDim
import kotlin.math.abs
import kotlin.math.hypot

fun BoardTheme.squareColors(): Pair<Color, Color> = when (this) {
    BoardTheme.SLATE -> BoardLightClassic to BoardDarkClassic
    BoardTheme.EMERALD -> BoardLightEmerald to BoardDarkEmerald
    BoardTheme.WALNUT -> BoardLightWalnut to BoardDarkWalnut
    BoardTheme.OCEAN -> BoardLightOcean to BoardDarkOcean
    BoardTheme.ROYAL -> BoardLightRoyal to BoardDarkRoyal
    BoardTheme.ROSEWOOD -> BoardLightRosewood to BoardDarkRosewood
    BoardTheme.COSMIC -> BoardLightCosmic to BoardDarkCosmic
    BoardTheme.OBSIDIAN -> BoardLightObsidian to BoardDarkObsidian
}

@Composable
fun InteractiveChessBoard(
    position: ChessCore.ChessPosition,
    flipped: Boolean,
    boardTheme: BoardTheme,
    selectedSquare: Int?,
    legalDestinations: Set<Int>,
    lastMove: Pair<Int, Int>?,
    suggestedMove: ChessCore.UciMove?,
    onSquareTap: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val (lightSq, darkSq) = boardTheme.squareColors()

    val checkedKingSq = if (ChessCore.kingAttacked(position.board, position.turn)) {
        val kChar = if (position.turn == 'w') 'K' else 'k'
        position.board.indexOf(kChar).takeIf { it >= 0 }
    } else null

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(
            modifier = modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(14.dp))
                .border(1.5.dp, SlateOutline.copy(alpha = AppSurfaceAlpha), RoundedCornerShape(14.dp))
                .testTag("chess_board")
        ) {
            val squareSize = maxWidth / 8f

        Column(modifier = Modifier.fillMaxSize()) {
            for (row in 0 until 8) {
                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    for (col in 0 until 8) {
                        val sq = if (flipped) (7 - row) * 8 + (7 - col) else row * 8 + col
                        val isLight = (ChessCore.fileOf(sq) + ChessCore.rankOf(sq)) % 2 != 0
                        val baseColor = (if (isLight) lightSq else darkSq).copy(alpha = AppSurfaceAlpha)
                        val coordColor = (if (isLight) darkSq else lightSq).copy(alpha = 0.92f)
                        val piece = position.board[sq]
                        val isSelected = sq == selectedSquare
                        val isLast = lastMove != null && (sq == lastMove.first || sq == lastMove.second)
                        val isLegal = sq in legalDestinations
                        val isKingCheck = sq == checkedKingSq

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .background(baseColor)
                                .clickable { onSquareTap(sq) }
                                .testTag("sq_${ChessCore.sqName(sq)}"),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isLast) {
                                Box(Modifier.fillMaxSize().background(LastMoveHighlight))
                            }
                            if (isSelected) {
                                Box(Modifier.fillMaxSize().background(SelectedSquareHighlight))
                            }
                            if (isKingCheck) {
                                Box(Modifier.fillMaxSize().background(CheckHighlight))
                            }

                            // Coordinate labels on left file and bottom rank
                            if (col == 0) {
                                val rankText = (ChessCore.rankOf(sq) + 1).toString()
                                Text(
                                    text = rankText,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = coordColor,
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(start = 2.dp, top = 1.dp)
                                )
                            }
                            if (row == 7) {
                                val fileText = ChessCore.FILES[ChessCore.fileOf(sq)].toString()
                                Text(
                                    text = fileText,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = coordColor,
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(end = 2.dp, bottom = 1.dp)
                                )
                            }

                            if (piece != '.') {
                                ChessPieceCanvas(
                                    piece = piece,
                                    modifier = Modifier.size(squareSize * 0.86f)
                                )
                            }

                            if (isLegal) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    if (piece == '.') {
                                        drawCircle(
                                            color = LegalMoveDot,
                                            radius = size.minDimension * 0.16f
                                        )
                                    } else {
                                        drawCircle(
                                            color = LegalMoveDot,
                                            radius = size.minDimension * 0.42f,
                                            style = Stroke(width = size.minDimension * 0.09f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Signature Chess Helper Blue Square Boxes + Directional Arrow Overlay
        if (suggestedMove != null) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cellW = size.width / 8f
                val cellH = size.height / 8f

                fun cellXY(sq: Int): Pair<Float, Float> {
                    val f = ChessCore.fileOf(sq)
                    val r = ChessCore.rankOf(sq)
                    val col = if (flipped) 7 - f else f
                    val row = if (flipped) r else 7 - r
                    return col * cellW to row * cellH
                }

                val (fx, fy) = cellXY(suggestedMove.from)
                val (tx, ty) = cellXY(suggestedMove.to)
                val pad = cellW * 0.04f
                val boxSize = Size(cellW * 0.92f, cellH * 0.92f)
                val corner = CornerRadius(cellW * 0.08f, cellH * 0.08f)

                for ((bx, by) in listOf(fx to fy, tx to ty)) {
                    drawRoundRect(
                        color = TacticalBlueDim,
                        topLeft = Offset(bx + pad, by + pad),
                        size = boxSize,
                        cornerRadius = corner
                    )
                    drawRoundRect(
                        color = TacticalBlue,
                        topLeft = Offset(bx + pad, by + pad),
                        size = boxSize,
                        cornerRadius = corner,
                        style = Stroke(width = cellW * 0.07f)
                    )
                }

                val x1 = fx + cellW * 0.5f
                val y1 = fy + cellH * 0.5f
                val x2 = tx + cellW * 0.5f
                val y2 = ty + cellH * 0.5f
                val len = hypot((x2 - x1).toDouble(), (y2 - y1).toDouble()).toFloat().coerceAtLeast(1f)
                val ux = (x2 - x1) / len
                val uy = (y2 - y1) / len
                val px = -uy
                val py = ux

                val headHalf = cellW * 0.30f
                val headBack = cellW * 0.38f
                val ex = x2 - ux * headBack
                val ey = y2 - uy * headBack

                drawLine(
                    color = TacticalBlue.copy(alpha = 0.92f),
                    start = Offset(x1 + ux * cellW * 0.24f, y1 + uy * cellH * 0.24f),
                    end = Offset(ex, ey),
                    strokeWidth = cellW * 0.16f,
                    cap = StrokeCap.Round
                )

                val tipX = x2 - ux * cellW * 0.06f
                val tipY = y2 - uy * cellH * 0.06f
                val arrowHead = Path().apply {
                    moveTo(tipX, tipY)
                    lineTo(ex + px * headHalf, ey + py * headHalf)
                    lineTo(ex - px * headHalf, ey - py * headHalf)
                    close()
                }
                drawPath(arrowHead, color = TacticalBlue.copy(alpha = 0.96f))
            }
        }
        }
    }
}

@Composable
fun EvaluationBar(
    whiteCp: Int,
    whiteMate: Int?,
    modifier: Modifier = Modifier
) {
    val targetWin = when {
        whiteMate != null -> if (whiteMate > 0) 0.98f else 0.02f
        else -> (HumanLikeEngine.winPct(whiteCp) / 100.0).toFloat().coerceIn(0.04f, 0.96f)
    }
    val animatedFill by animateFloatAsState(
        targetValue = targetWin,
        animationSpec = spring(stiffness = 260f),
        label = "eval_bar"
    )
    val label = when {
        whiteMate != null -> "${if (whiteMate > 0) "+" else "-"}M${abs(whiteMate)}"
        else -> {
            val v = whiteCp / 100.0
            "${if (v >= 0) "+" else ""}${"%.2f".format(v)}"
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(22.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(SlateObsidian.copy(alpha = AppSurfaceAlpha))
                .border(1.dp, SlateOutline.copy(alpha = 0.48f), RoundedCornerShape(8.dp))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(animatedFill)
                    .background(Color(0xFFE8EDF5).copy(alpha = 0.72f))
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = if (animatedFill > 0.52f) SlateObsidian else InkPrimary,
                modifier = Modifier
                    .align(if (animatedFill > 0.52f) Alignment.CenterStart else Alignment.CenterEnd)
                    .padding(horizontal = 8.dp)
            )
        }
    }
}
