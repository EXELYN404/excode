package com.exelyn.excode.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * Icon set transcribed from the vector definitions the preview renders, so glyph
 * shapes and stroke weights stay identical to the validated design.
 */
object ExcodeIcons {
    private data class Shape(val d: String, val filled: Boolean = false)

    private val shapes: Map<String, List<Shape>> = mapOf(
        "arrow-down" to listOf(Shape("M12 5v14"), Shape("m19 12-7 7-7-7")),
        "arrow-left" to listOf(Shape("m12 19-7-7 7-7"), Shape("M19 12H5")),
        "arrow-right" to listOf(Shape("M5 12h14"), Shape("m12 5 7 7-7 7")),
        "arrow-up" to listOf(Shape("m5 12 7-7 7 7"), Shape("M12 19V5")),
        "backspace" to listOf(Shape("M20 5H9l-7 7 7 7h11a2 2 0 0 0 2-2V7a2 2 0 0 0-2-2Z"), Shape("m18 9-6 6"), Shape("m12 9 6 6")),
        "branch" to listOf(Shape("M6 3L6 15"), Shape("M15.0 6.0a3.0 3.0 0 1 0 6.0 0a3.0 3.0 0 1 0 -6.0 0"), Shape("M3.0 18.0a3.0 3.0 0 1 0 6.0 0a3.0 3.0 0 1 0 -6.0 0"), Shape("M18 9a9 9 0 0 1-9 9")),
        "check" to listOf(Shape("M20 6 9 17l-5-5")),
        "chevron-down" to listOf(Shape("m6 9 6 6 6-6")),
        "chevron-left" to listOf(Shape("m15 18-6-6 6-6")),
        "chevron-right" to listOf(Shape("m9 18 6-6-6-6")),
        "clipboard" to listOf(Shape("M9.0 2.0h6.0a1.0 1.0 0 0 1 1.0 1.0v2.0a1.0 1.0 0 0 1 -1.0 1.0h-6.0a1.0 1.0 0 0 1 -1.0 -1.0v-2.0a1.0 1.0 0 0 1 1.0 -1.0Z"), Shape("M16 4h2a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2h2"), Shape("M12 11h4"), Shape("M12 16h4"), Shape("M8 11h.01"), Shape("M8 16h.01")),
        "code" to listOf(Shape("M16 18L22 12L16 6"), Shape("M8 6L2 12L8 18")),
        "commit" to listOf(Shape("M9.0 12.0a3.0 3.0 0 1 0 6.0 0a3.0 3.0 0 1 0 -6.0 0"), Shape("M3 12L9 12"), Shape("M15 12L21 12")),
        "cpu" to listOf(Shape("M6.0 4.0h12.0a2.0 2.0 0 0 1 2.0 2.0v12.0a2.0 2.0 0 0 1 -2.0 2.0h-12.0a2.0 2.0 0 0 1 -2.0 -2.0v-12.0a2.0 2.0 0 0 1 2.0 -2.0Z"), Shape("M10.0 9.0h4.0a1.0 1.0 0 0 1 1.0 1.0v4.0a1.0 1.0 0 0 1 -1.0 1.0h-4.0a1.0 1.0 0 0 1 -1.0 -1.0v-4.0a1.0 1.0 0 0 1 1.0 -1.0Z"), Shape("M15 2v2"), Shape("M15 20v2"), Shape("M2 15h2"), Shape("M2 9h2"), Shape("M20 15h2"), Shape("M20 9h2"), Shape("M9 2v2"), Shape("M9 20v2")),
        "dollar" to listOf(Shape("M12 2L12 22"), Shape("M17 5H9.5a3.5 3.5 0 0 0 0 7h5a3.5 3.5 0 0 1 0 7H6")),
        "enter" to listOf(Shape("M9 10L4 15L9 20"), Shape("M20 4v7a4 4 0 0 1-4 4H4")),
        "external" to listOf(Shape("M15 3h6v6"), Shape("M10 14 21 3"), Shape("M18 13v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h6")),
        "eye" to listOf(Shape("M2.062 12.348a1 1 0 0 1 0-.696 10.75 10.75 0 0 1 19.876 0 1 1 0 0 1 0 .696 10.75 10.75 0 0 1-19.876 0"), Shape("M9.0 12.0a3.0 3.0 0 1 0 6.0 0a3.0 3.0 0 1 0 -6.0 0")),
        "eye-off" to listOf(Shape("M10.733 5.076a10.744 10.744 0 0 1 11.205 6.575 1 1 0 0 1 0 .696 10.747 10.747 0 0 1-1.444 2.49"), Shape("M14.084 14.158a3 3 0 0 1-4.242-4.242"), Shape("M17.479 17.499a10.75 10.75 0 0 1-15.417-5.151 1 1 0 0 1 0-.696 10.75 10.75 0 0 1 4.446-5.143"), Shape("m2 2 20 20")),
        "file-code" to listOf(Shape("M10 12.5 8 15l2 2.5"), Shape("m14 12.5 2 2.5-2 2.5"), Shape("M14 2v4a2 2 0 0 0 2 2h4"), Shape("M15 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V7z")),
        "files" to listOf(Shape("M20 7h-3a2 2 0 0 1-2-2V2"), Shape("M9 18a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h7l4 4v10a2 2 0 0 1-2 2Z"), Shape("M3 7.6v12.8A1.6 1.6 0 0 0 4.6 22h9.8")),
        "folder" to listOf(Shape("M20 20a2 2 0 0 0 2-2V8a2 2 0 0 0-2-2h-7.9a2 2 0 0 1-1.69-.9L9.6 3.9A2 2 0 0 0 7.93 3H4a2 2 0 0 0-2 2v13a2 2 0 0 0 2 2Z")),
        "folder-open" to listOf(Shape("m6 14 1.5-2.9A2 2 0 0 1 9.24 10H20a2 2 0 0 1 1.94 2.5l-1.54 6a2 2 0 0 1-1.95 1.5H4a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h3.9a2 2 0 0 1 1.69.9l.81 1.2a2 2 0 0 0 1.67.9H18a2 2 0 0 1 2 2v2")),
        "github" to listOf(Shape("M12 .5A11.5 11.5 0 0 0 .5 12a11.5 11.5 0 0 0 7.86 10.92c.58.1.79-.25.79-.55v-1.94c-3.2.7-3.88-1.54-3.88-1.54-.52-1.33-1.28-1.68-1.28-1.68-1.05-.72.08-.7.08-.7 1.16.08 1.77 1.19 1.77 1.19 1.03 1.77 2.7 1.26 3.36.96.1-.75.4-1.26.73-1.55-2.55-.29-5.24-1.28-5.24-5.7 0-1.26.45-2.29 1.19-3.1-.12-.29-.52-1.46.11-3.05 0 0 .97-.31 3.18 1.18a11 11 0 0 1 5.8 0c2.2-1.49 3.17-1.18 3.17-1.18.63 1.59.23 2.76.12 3.05.74.81 1.18 1.84 1.18 3.1 0 4.43-2.69 5.4-5.25 5.69.41.36.78 1.06.78 2.14v3.17c0 .3.21.66.8.55A11.5 11.5 0 0 0 23.5 12A11.5 11.5 0 0 0 12 .5Z", true)),
        "globe" to listOf(Shape("M2.0 12.0a10.0 10.0 0 1 0 20.0 0a10.0 10.0 0 1 0 -20.0 0"), Shape("M12 2a14.5 14.5 0 0 0 0 20 14.5 14.5 0 0 0 0-20"), Shape("M2 12h20")),
        "heart" to listOf(Shape("M20.8 4.6a5.5 5.5 0 0 0-7.8 0L12 5.7l-1-1.1a5.5 5.5 0 0 0-7.8 7.8L12 21.2l8.8-8.8a5.5 5.5 0 0 0 0-7.8z")),
        "history" to listOf(Shape("M3 12a9 9 0 1 0 3-6.7L3 8"), Shape("M3 3v5h5"), Shape("M12 7v5l4 2")),
        "home" to listOf(Shape("M3 10.5 12 3l9 7.5"), Shape("M5.5 9.5V20h13V9.5"), Shape("M9.5 20v-5.5h5V20")),
        "key" to listOf(Shape("M2.586 17.414A2 2 0 0 0 2 18.828V21a1 1 0 0 0 1 1h3a1 1 0 0 0 1-1v-1a1 1 0 0 1 1-1h1a1 1 0 0 0 1-1v-1a1 1 0 0 1 1-1h.172a2 2 0 0 0 1.414-.586l.814-.814a6.5 6.5 0 1 0-4-4z"), Shape("M16.0 7.5a0.5 0.5 0 1 0 1.0 0a0.5 0.5 0 1 0 -1.0 0", true)),
        "loader" to listOf(Shape("M21 12a9 9 0 1 1-6.219-8.56")),
        "message" to listOf(Shape("M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z")),
        "pin" to listOf(Shape("M12 17v5"), Shape("M9 10.76a2 2 0 0 1-1.11 1.79l-1.78.9A2 2 0 0 0 5 15.24V16a1 1 0 0 0 1 1h12a1 1 0 0 0 1-1v-.76a2 2 0 0 0-1.11-1.79l-1.78-.9A2 2 0 0 1 15 10.76V7a1 1 0 0 1 1-1 2 2 0 0 0 0-4H8a2 2 0 0 0 0 4 1 1 0 0 1 1 1z")),
        "plus" to listOf(Shape("M5 12h14"), Shape("M12 5v14")),
        "rotate" to listOf(Shape("M3 12a9 9 0 1 0 3-6.7L3 8"), Shape("M3 3v5h5")),
        "search" to listOf(Shape("M3.0 11.0a8.0 8.0 0 1 0 16.0 0a8.0 8.0 0 1 0 -16.0 0"), Shape("m21 21-4.3-4.3")),
        "settings" to listOf(Shape("M12.22 2h-.44a2 2 0 0 0-2 2v.18a2 2 0 0 1-1 1.73l-.43.25a2 2 0 0 1-2 0l-.15-.08a2 2 0 0 0-2.73.73l-.22.38a2 2 0 0 0 .73 2.73l.15.1a2 2 0 0 1 1 1.72v.51a2 2 0 0 1-1 1.74l-.15.09a2 2 0 0 0-.73 2.73l.22.38a2 2 0 0 0 2.73.73l.15-.08a2 2 0 0 1 2 0l.43.25a2 2 0 0 1 1 1.73V20a2 2 0 0 0 2 2h.44a2 2 0 0 0 2-2v-.18a2 2 0 0 1 1-1.73l.43-.25a2 2 0 0 1 2 0l.15.08a2 2 0 0 0 2.73-.73l.22-.39a2 2 0 0 0-.73-2.73l-.15-.08a2 2 0 0 1-1-1.74v-.5a2 2 0 0 1 1-1.74l.15-.09a2 2 0 0 0 .73-2.73l-.22-.38a2 2 0 0 0-2.73-.73l-.15.08a2 2 0 0 1-2 0l-.43-.25a2 2 0 0 1-1-1.73V4a2 2 0 0 0-2-2z"), Shape("M9.0 12.0a3.0 3.0 0 1 0 6.0 0a3.0 3.0 0 1 0 -6.0 0")),
        "shift" to listOf(Shape("M9 18v-6H5l7-8 7 8h-4v6z")),
        "sidebar" to listOf(Shape("M5.0 4.0h14.0a2.0 2.0 0 0 1 2.0 2.0v12.0a2.0 2.0 0 0 1 -2.0 2.0h-14.0a2.0 2.0 0 0 1 -2.0 -2.0v-12.0a2.0 2.0 0 0 1 2.0 -2.0Z"), Shape("M9 4v16")),
        "sliders" to listOf(Shape("M21 4L14 4"), Shape("M10 4L3 4"), Shape("M21 12L12 12"), Shape("M8 12L3 12"), Shape("M21 20L16 20"), Shape("M12 20L3 20"), Shape("M14 2L14 6"), Shape("M8 10L8 14"), Shape("M16 18L16 22")),
        "sparkle" to listOf(Shape("M9.94 4.06 11.5 8l3.94 1.56-3.94 1.56L9.94 15 8.38 11.12 4.44 9.56 8.38 8Z"), Shape("M18 14.5 18.9 17l2.5.9-2.5.9L18 21.3l-.9-2.5-2.5-.9 2.5-.9Z")),
        "terminal" to listOf(Shape("M4 17L10 11L4 5"), Shape("M12 19L20 19")),
        "x" to listOf(Shape("M18 6 6 18"), Shape("m6 6 12 12")),
    )

    private val cache = HashMap<Pair<String, Float>, ImageVector>()

    fun vector(name: String, strokeWidth: Float = 2f): ImageVector =
        cache.getOrPut(name to strokeWidth) {
            val width = 24f
            val builder = ImageVector.Builder(
                name = name,
                defaultWidth = 24.dp,
                defaultHeight = 24.dp,
                viewportWidth = width,
                viewportHeight = width,
            )
            shapes[name]?.forEach { shape ->
                builder.addPath(
                    pathData = addPathNodes(shape.d),
                    fill = if (shape.filled) SolidColor(Color.Black) else null,
                    stroke = if (shape.filled) null else SolidColor(Color.Black),
                    strokeLineWidth = strokeWidth,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                )
            }
            builder.build()
        }
}
