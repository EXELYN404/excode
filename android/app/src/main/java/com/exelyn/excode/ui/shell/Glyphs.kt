package com.exelyn.excode.ui.shell

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.exelyn.excode.ui.theme.Excode

/** Vector glyphs drawn at call sites; no icon font, no bitmap assets. */
@Composable
fun Glyph(kind: GlyphKind, color: Color = Excode.muted, size: Int = 18) {
    Canvas(Modifier.size(size.dp)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = Stroke(width = w * 0.09f, cap = StrokeCap.Round)
        fun p(x: Float, y: Float) = Offset(w * x, h * y)

        when (kind) {
            GlyphKind.Sliders -> {
                val rows = listOf(0.30f to 0.38f, 0.50f to 0.66f, 0.70f to 0.28f)
                rows.forEach { (y, knob) ->
                    drawLine(color, p(0.14f, y), p(0.86f, y), stroke.width, StrokeCap.Round)
                    drawCircle(color, radius = w * 0.09f, center = p(knob, y))
                }
            }
            GlyphKind.Eye -> {
                val lens = Path().apply {
                    moveTo(w * 0.08f, h * 0.50f)
                    quadraticBezierTo(w * 0.50f, h * 0.16f, w * 0.92f, h * 0.50f)
                    quadraticBezierTo(w * 0.50f, h * 0.84f, w * 0.08f, h * 0.50f)
                    close()
                }
                drawPath(lens, color, style = stroke)
                drawCircle(color, radius = w * 0.11f, center = p(0.50f, 0.50f))
            }
            GlyphKind.Palette -> {
                drawCircle(color, radius = w * 0.36f, center = p(0.50f, 0.50f), style = stroke)
                drawCircle(color, radius = w * 0.07f, center = p(0.40f, 0.40f))
                drawCircle(color, radius = w * 0.07f, center = p(0.62f, 0.46f))
                drawCircle(color, radius = w * 0.07f, center = p(0.46f, 0.66f))
            }
            GlyphKind.Code -> {
                drawLine(color, p(0.38f, 0.26f), p(0.18f, 0.50f), stroke.width, StrokeCap.Round)
                drawLine(color, p(0.18f, 0.50f), p(0.38f, 0.74f), stroke.width, StrokeCap.Round)
                drawLine(color, p(0.62f, 0.26f), p(0.82f, 0.50f), stroke.width, StrokeCap.Round)
                drawLine(color, p(0.82f, 0.50f), p(0.62f, 0.74f), stroke.width, StrokeCap.Round)
            }
            GlyphKind.Sparkle -> {
                val path = Path().apply {
                    moveTo(w * 0.50f, h * 0.10f)
                    lineTo(w * 0.58f, h * 0.42f)
                    lineTo(w * 0.90f, h * 0.50f)
                    lineTo(w * 0.58f, h * 0.58f)
                    lineTo(w * 0.50f, h * 0.90f)
                    lineTo(w * 0.42f, h * 0.58f)
                    lineTo(w * 0.10f, h * 0.50f)
                    lineTo(w * 0.42f, h * 0.42f)
                    close()
                }
                drawPath(path, color, style = stroke)
            }
            GlyphKind.Globe -> {
                drawCircle(color, radius = w * 0.36f, center = p(0.50f, 0.50f), style = stroke)
                drawLine(color, p(0.14f, 0.50f), p(0.86f, 0.50f), stroke.width, StrokeCap.Round)
                drawOval(
                    color,
                    topLeft = p(0.34f, 0.14f),
                    size = Size(w * 0.32f, h * 0.72f),
                    style = stroke,
                )
            }
            GlyphKind.Chip -> {
                drawRoundRect(
                    color,
                    topLeft = p(0.26f, 0.26f),
                    size = Size(w * 0.48f, h * 0.48f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.08f),
                    style = stroke,
                )
                listOf(0.38f, 0.62f).forEach { offset ->
                    drawLine(color, p(offset, 0.10f), p(offset, 0.26f), stroke.width, StrokeCap.Round)
                    drawLine(color, p(offset, 0.74f), p(offset, 0.90f), stroke.width, StrokeCap.Round)
                    drawLine(color, p(0.10f, offset), p(0.26f, offset), stroke.width, StrokeCap.Round)
                    drawLine(color, p(0.74f, offset), p(0.90f, offset), stroke.width, StrokeCap.Round)
                }
            }
            GlyphKind.Info -> {
                drawCircle(color, radius = w * 0.36f, center = p(0.50f, 0.50f), style = stroke)
                drawCircle(color, radius = w * 0.05f, center = p(0.50f, 0.32f))
                drawLine(color, p(0.50f, 0.46f), p(0.50f, 0.70f), stroke.width, StrokeCap.Round)
            }
            GlyphKind.Comment -> {
                val path = Path().apply {
                    moveTo(w * 0.16f, h * 0.24f)
                    lineTo(w * 0.84f, h * 0.24f)
                    lineTo(w * 0.84f, h * 0.66f)
                    lineTo(w * 0.44f, h * 0.66f)
                    lineTo(w * 0.26f, h * 0.82f)
                    lineTo(w * 0.26f, h * 0.66f)
                    lineTo(w * 0.16f, h * 0.66f)
                    close()
                }
                drawPath(path, color, style = stroke)
            }
            GlyphKind.ArrowLeft -> {
                drawLine(color, p(0.80f, 0.50f), p(0.22f, 0.50f), stroke.width, StrokeCap.Round)
                drawLine(color, p(0.22f, 0.50f), p(0.46f, 0.26f), stroke.width, StrokeCap.Round)
                drawLine(color, p(0.22f, 0.50f), p(0.46f, 0.74f), stroke.width, StrokeCap.Round)
            }
            GlyphKind.Rotate -> {
                drawArc(
                    color,
                    startAngle = 40f,
                    sweepAngle = 280f,
                    useCenter = false,
                    topLeft = p(0.14f, 0.14f),
                    size = Size(w * 0.72f, h * 0.72f),
                    style = stroke,
                )
                drawLine(color, p(0.70f, 0.10f), p(0.86f, 0.22f), stroke.width, StrokeCap.Round)
                drawLine(color, p(0.86f, 0.22f), p(0.68f, 0.26f), stroke.width, StrokeCap.Round)
            }
            GlyphKind.Download -> {
                drawLine(color, p(0.50f, 0.16f), p(0.50f, 0.62f), stroke.width, StrokeCap.Round)
                drawLine(color, p(0.50f, 0.62f), p(0.32f, 0.44f), stroke.width, StrokeCap.Round)
                drawLine(color, p(0.50f, 0.62f), p(0.68f, 0.44f), stroke.width, StrokeCap.Round)
                drawLine(color, p(0.20f, 0.80f), p(0.80f, 0.80f), stroke.width, StrokeCap.Round)
            }
            GlyphKind.Shield -> {
                val path = Path().apply {
                    moveTo(w * 0.50f, h * 0.12f)
                    lineTo(w * 0.84f, h * 0.26f)
                    lineTo(w * 0.84f, h * 0.50f)
                    quadraticBezierTo(w * 0.82f, h * 0.78f, w * 0.50f, h * 0.90f)
                    quadraticBezierTo(w * 0.18f, h * 0.78f, w * 0.16f, h * 0.50f)
                    lineTo(w * 0.16f, h * 0.26f)
                    close()
                }
                drawPath(path, color, style = stroke)
            }
            GlyphKind.Folder -> {
                val path = Path().apply {
                    moveTo(w * 0.08f, h * 0.28f)
                    lineTo(w * 0.40f, h * 0.28f)
                    lineTo(w * 0.50f, h * 0.40f)
                    lineTo(w * 0.92f, h * 0.40f)
                    lineTo(w * 0.92f, h * 0.78f)
                    lineTo(w * 0.08f, h * 0.78f)
                    close()
                }
                drawPath(path, color, style = stroke)
            }
            GlyphKind.File -> {
                val path = Path().apply {
                    moveTo(w * 0.22f, h * 0.10f)
                    lineTo(w * 0.62f, h * 0.10f)
                    lineTo(w * 0.80f, h * 0.30f)
                    lineTo(w * 0.80f, h * 0.90f)
                    lineTo(w * 0.22f, h * 0.90f)
                    close()
                }
                drawPath(path, color, style = stroke)
                drawLine(color, p(0.62f, 0.10f), p(0.62f, 0.30f), stroke.width, StrokeCap.Round)
                drawLine(color, p(0.62f, 0.30f), p(0.80f, 0.30f), stroke.width, StrokeCap.Round)
            }
            GlyphKind.Terminal -> {
                drawRoundRect(
                    color,
                    topLeft = p(0.08f, 0.16f),
                    size = Size(w * 0.84f, h * 0.68f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.10f),
                    style = stroke,
                )
                drawLine(color, p(0.26f, 0.42f), p(0.40f, 0.52f), stroke.width, StrokeCap.Round)
                drawLine(color, p(0.40f, 0.52f), p(0.26f, 0.62f), stroke.width, StrokeCap.Round)
                drawLine(color, p(0.52f, 0.64f), p(0.72f, 0.64f), stroke.width, StrokeCap.Round)
            }
            GlyphKind.Agent -> {
                val path = Path().apply {
                    moveTo(w * 0.50f, h * 0.12f)
                    lineTo(w * 0.58f, h * 0.42f)
                    lineTo(w * 0.88f, h * 0.50f)
                    lineTo(w * 0.58f, h * 0.58f)
                    lineTo(w * 0.50f, h * 0.88f)
                    lineTo(w * 0.42f, h * 0.58f)
                    lineTo(w * 0.12f, h * 0.50f)
                    lineTo(w * 0.42f, h * 0.42f)
                    close()
                }
                drawPath(path, color)
            }
            GlyphKind.Heart -> {
                val path = Path().apply {
                    moveTo(w * 0.50f, h * 0.84f)
                    cubicTo(w * 0.18f, h * 0.62f, w * 0.10f, h * 0.46f, w * 0.10f, h * 0.34f)
                    cubicTo(w * 0.10f, h * 0.20f, w * 0.21f, h * 0.12f, w * 0.32f, h * 0.12f)
                    cubicTo(w * 0.40f, h * 0.12f, w * 0.47f, h * 0.17f, w * 0.50f, h * 0.24f)
                    cubicTo(w * 0.53f, h * 0.17f, w * 0.60f, h * 0.12f, w * 0.68f, h * 0.12f)
                    cubicTo(w * 0.79f, h * 0.12f, w * 0.90f, h * 0.20f, w * 0.90f, h * 0.34f)
                    cubicTo(w * 0.90f, h * 0.46f, w * 0.82f, h * 0.62f, w * 0.50f, h * 0.84f)
                    close()
                }
                drawPath(path, color, style = stroke)
            }
            GlyphKind.Package -> {
                drawRoundRect(
                    color,
                    topLeft = p(0.10f, 0.22f),
                    size = Size(w * 0.80f, h * 0.62f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.08f),
                    style = stroke,
                )
                drawLine(color, p(0.10f, 0.44f), p(0.90f, 0.44f), stroke.width, StrokeCap.Round)
            }
            GlyphKind.Play -> {
                val path = Path().apply {
                    moveTo(w * 0.32f, h * 0.18f)
                    lineTo(w * 0.82f, h * 0.50f)
                    lineTo(w * 0.32f, h * 0.82f)
                    close()
                }
                drawPath(path, color)
            }
            GlyphKind.Check -> {
                drawLine(color, p(0.18f, 0.54f), p(0.42f, 0.78f), stroke.width * 1.3f, StrokeCap.Round)
                drawLine(color, p(0.42f, 0.78f), p(0.84f, 0.24f), stroke.width * 1.3f, StrokeCap.Round)
            }
            GlyphKind.Close -> {
                drawLine(color, p(0.24f, 0.24f), p(0.76f, 0.76f), stroke.width, StrokeCap.Round)
                drawLine(color, p(0.76f, 0.24f), p(0.24f, 0.76f), stroke.width, StrokeCap.Round)
            }
            GlyphKind.Chevron -> {
                drawLine(color, p(0.36f, 0.26f), p(0.62f, 0.50f), stroke.width, StrokeCap.Round)
                drawLine(color, p(0.62f, 0.50f), p(0.36f, 0.74f), stroke.width, StrokeCap.Round)
            }
            GlyphKind.Search -> {
                drawCircle(color, radius = w * 0.26f, center = p(0.44f, 0.44f), style = stroke)
                drawLine(color, p(0.64f, 0.64f), p(0.86f, 0.86f), stroke.width, StrokeCap.Round)
            }
        }
    }
}

enum class GlyphKind {
    Folder, File, Terminal, Agent, Package, Play, Check, Close, Chevron, Search, Heart,
    Sliders, Palette, Code, Sparkle, Globe, Chip, Info, Comment, ArrowLeft, Rotate, Download,
    Shield, Eye,
}
