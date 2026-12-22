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

enum class GlyphKind { Folder, File, Terminal, Agent, Package, Play, Check, Close, Chevron, Search }
