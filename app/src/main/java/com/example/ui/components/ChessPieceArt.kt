package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke

/**
 * Crisp custom vector-drawn Staunton-inspired chess pieces rendered on Compose Canvas.
 * Guarantees sharp, uniform contrast across all Android densities without relying on emoji fonts.
 */
@Composable
fun ChessPieceCanvas(
    piece: Char,
    modifier: Modifier = Modifier
) {
    val isWhite = piece.isUpperCase()
    val fill = if (isWhite) Color(0xFFF8FAFC) else Color(0xFF151922)
    val stroke = if (isWhite) Color(0xFF1E2533) else Color(0xFFE2E8F0)
    val detail = if (isWhite) Color(0xFF334155) else Color(0xFF94A3B8)

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val sw = (w * 0.055f).coerceAtLeast(1.8f)
        val strokeStyle = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)

        when (piece.lowercaseChar()) {
            'p' -> drawPawn(w, h, fill, stroke, strokeStyle)
            'r' -> drawRook(w, h, fill, stroke, detail, strokeStyle)
            'n' -> drawKnight(w, h, fill, stroke, detail, strokeStyle)
            'b' -> drawBishop(w, h, fill, stroke, detail, strokeStyle)
            'q' -> drawQueen(w, h, fill, stroke, detail, strokeStyle)
            'k' -> drawKing(w, h, fill, stroke, detail, strokeStyle)
        }
    }
}

private fun DrawScope.drawPawn(w: Float, h: Float, fill: Color, stroke: Color, st: Stroke) {
    // Base & stem
    val body = Path().apply {
        moveTo(w * 0.24f, h * 0.86f)
        lineTo(w * 0.76f, h * 0.86f)
        cubicTo(w * 0.74f, h * 0.74f, w * 0.64f, h * 0.68f, w * 0.59f, h * 0.56f)
        lineTo(w * 0.63f, h * 0.49f)
        lineTo(w * 0.37f, h * 0.49f)
        lineTo(w * 0.41f, h * 0.56f)
        cubicTo(w * 0.36f, h * 0.68f, w * 0.26f, h * 0.74f, w * 0.24f, h * 0.86f)
        close()
    }
    drawPath(body, fill, style = Fill)
    drawPath(body, stroke, style = st)

    // Head
    val headCenter = Offset(w * 0.50f, h * 0.33f)
    val r = w * 0.165f
    drawCircle(fill, radius = r, center = headCenter)
    drawCircle(stroke, radius = r, center = headCenter, style = st)
}

private fun DrawScope.drawRook(w: Float, h: Float, fill: Color, stroke: Color, detail: Color, st: Stroke) {
    val body = Path().apply {
        moveTo(w * 0.20f, h * 0.86f)
        lineTo(w * 0.80f, h * 0.86f)
        lineTo(w * 0.76f, h * 0.75f)
        lineTo(w * 0.68f, h * 0.70f)
        lineTo(w * 0.66f, h * 0.38f)
        lineTo(w * 0.74f, h * 0.32f)
        lineTo(w * 0.74f, h * 0.16f)
        lineTo(w * 0.63f, h * 0.16f)
        lineTo(w * 0.63f, h * 0.24f)
        lineTo(w * 0.55f, h * 0.24f)
        lineTo(w * 0.55f, h * 0.16f)
        lineTo(w * 0.45f, h * 0.16f)
        lineTo(w * 0.45f, h * 0.24f)
        lineTo(w * 0.37f, h * 0.24f)
        lineTo(w * 0.37f, h * 0.16f)
        lineTo(w * 0.26f, h * 0.16f)
        lineTo(w * 0.26f, h * 0.32f)
        lineTo(w * 0.34f, h * 0.38f)
        lineTo(w * 0.32f, h * 0.70f)
        lineTo(w * 0.24f, h * 0.75f)
        close()
    }
    drawPath(body, fill, style = Fill)
    drawPath(body, stroke, style = st)
    drawLine(detail, Offset(w * 0.33f, h * 0.38f), Offset(w * 0.67f, h * 0.38f), strokeWidth = st.width * 0.8f)
    drawLine(detail, Offset(w * 0.31f, h * 0.71f), Offset(w * 0.69f, h * 0.71f), strokeWidth = st.width * 0.8f)
}

private fun DrawScope.drawKnight(w: Float, h: Float, fill: Color, stroke: Color, detail: Color, st: Stroke) {
    val horse = Path().apply {
        moveTo(w * 0.22f, h * 0.86f)
        lineTo(w * 0.78f, h * 0.86f)
        lineTo(w * 0.74f, h * 0.74f)
        cubicTo(w * 0.77f, h * 0.54f, w * 0.75f, h * 0.31f, w * 0.56f, h * 0.20f)
        lineTo(w * 0.50f, h * 0.13f)
        lineTo(w * 0.44f, h * 0.21f)
        cubicTo(w * 0.32f, h * 0.25f, w * 0.22f, h * 0.38f, w * 0.20f, h * 0.49f)
        lineTo(w * 0.29f, h * 0.54f)
        cubicTo(w * 0.38f, h * 0.49f, w * 0.46f, h * 0.46f, w * 0.51f, h * 0.48f)
        cubicTo(w * 0.44f, h * 0.58f, w * 0.31f, h * 0.65f, w * 0.26f, h * 0.74f)
        close()
    }
    drawPath(horse, fill, style = Fill)
    drawPath(horse, stroke, style = st)
    // Eye
    drawCircle(detail, radius = w * 0.035f, center = Offset(w * 0.38f, h * 0.34f))
}

private fun DrawScope.drawBishop(w: Float, h: Float, fill: Color, stroke: Color, detail: Color, st: Stroke) {
    val body = Path().apply {
        moveTo(w * 0.20f, h * 0.86f)
        lineTo(w * 0.80f, h * 0.86f)
        lineTo(w * 0.72f, h * 0.75f)
        cubicTo(w * 0.66f, h * 0.66f, w * 0.72f, h * 0.44f, w * 0.50f, h * 0.22f)
        cubicTo(w * 0.28f, h * 0.44f, w * 0.34f, h * 0.66f, w * 0.28f, h * 0.75f)
        close()
    }
    drawPath(body, fill, style = Fill)
    drawPath(body, stroke, style = st)
    // Top finial
    drawCircle(fill, radius = w * 0.065f, center = Offset(w * 0.50f, h * 0.16f))
    drawCircle(stroke, radius = w * 0.065f, center = Offset(w * 0.50f, h * 0.16f), style = st)
    // Mitre slash
    drawLine(detail, Offset(w * 0.43f, h * 0.48f), Offset(w * 0.57f, h * 0.35f), strokeWidth = st.width * 0.9f, cap = StrokeCap.Round)
    drawLine(detail, Offset(w * 0.32f, h * 0.73f), Offset(w * 0.68f, h * 0.73f), strokeWidth = st.width * 0.8f)
}

private fun DrawScope.drawQueen(w: Float, h: Float, fill: Color, stroke: Color, detail: Color, st: Stroke) {
    val crown = Path().apply {
        moveTo(w * 0.22f, h * 0.86f)
        lineTo(w * 0.78f, h * 0.86f)
        lineTo(w * 0.73f, h * 0.73f)
        lineTo(w * 0.84f, h * 0.32f)
        lineTo(w * 0.64f, h * 0.54f)
        lineTo(w * 0.63f, h * 0.24f)
        lineTo(w * 0.50f, h * 0.50f)
        lineTo(w * 0.37f, h * 0.24f)
        lineTo(w * 0.36f, h * 0.54f)
        lineTo(w * 0.16f, h * 0.32f)
        lineTo(w * 0.27f, h * 0.73f)
        close()
    }
    drawPath(crown, fill, style = Fill)
    drawPath(crown, stroke, style = st)

    val tips = listOf(
        Offset(w * 0.16f, h * 0.28f),
        Offset(w * 0.37f, h * 0.20f),
        Offset(w * 0.63f, h * 0.20f),
        Offset(w * 0.84f, h * 0.28f)
    )
    for (pt in tips) {
        drawCircle(fill, radius = w * 0.048f, center = pt)
        drawCircle(stroke, radius = w * 0.048f, center = pt, style = st)
    }
    drawLine(detail, Offset(w * 0.27f, h * 0.74f), Offset(w * 0.73f, h * 0.74f), strokeWidth = st.width * 0.85f)
}

private fun DrawScope.drawKing(w: Float, h: Float, fill: Color, stroke: Color, detail: Color, st: Stroke) {
    // Cross
    drawLine(stroke, Offset(w * 0.50f, h * 0.10f), Offset(w * 0.50f, h * 0.29f), strokeWidth = st.width * 1.15f, cap = StrokeCap.Round)
    drawLine(stroke, Offset(w * 0.41f, h * 0.17f), Offset(w * 0.59f, h * 0.17f), strokeWidth = st.width * 1.15f, cap = StrokeCap.Round)

    // Crown lobes
    val body = Path().apply {
        moveTo(w * 0.22f, h * 0.86f)
        lineTo(w * 0.78f, h * 0.86f)
        lineTo(w * 0.73f, h * 0.73f)
        cubicTo(w * 0.86f, h * 0.50f, w * 0.78f, h * 0.30f, w * 0.58f, h * 0.33f)
        lineTo(w * 0.50f, h * 0.43f)
        lineTo(w * 0.42f, h * 0.33f)
        cubicTo(w * 0.22f, h * 0.30f, w * 0.14f, h * 0.50f, w * 0.27f, h * 0.73f)
        close()
    }
    drawPath(body, fill, style = Fill)
    drawPath(body, stroke, style = st)
    drawRoundRect(
        color = detail,
        topLeft = Offset(w * 0.27f, h * 0.71f),
        size = Size(w * 0.46f, h * 0.05f),
        cornerRadius = CornerRadius(4f, 4f)
    )
}
