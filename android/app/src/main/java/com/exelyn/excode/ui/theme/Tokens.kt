package com.exelyn.excode.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.exelyn.excode.ui.env.TypeRamp

/** Palette transcribed from the validated Excode design tokens. */
object Excode {
    val base = Color(0xFF000000)
    val editor = Color(0xFF0A0A0A)
    val surface = Color(0xFF090909)
    val raised = Color(0xFF101010)
    val panel = Color(0xFF0E0E0E)
    val card = Color(0xFF111111)

    val hover = Color(0x1AFFFFFF)
    val active = Color(0x1AFFFFFF)
    val selection = Color(0x10FFFFFF)

    val fg = Color(0xFFEDEDED)
    val muted = Color(0xFFA1A1A1)
    val subtle = Color(0xFF878787)
    val faint = Color(0xFF5C5C5C)

    val line = Color(0xFF242424)
    val lineSoft = Color(0xFF333333)
    val lineCard = Color(0xFF292929)

    val blue = Color(0xFF62A6FF)
    val pink = Color(0xFFF05B8D)
    val green = Color(0xFF58C760)
    val yellow = Color(0xFFF99902)
    val purple = Color(0xFFB675F1)
    val cyan = Color(0xFF14CBB7)
    val red = Color(0xFFF56464)

    val comment = Color(0xFFA1A1A1)
    val keyword = pink
    val string = green
    val function = purple
    val constant = blue
    val type = blue
    val operator = pink
    val number = yellow
    val attribute = purple

    val islandBg = Color(0x12FFFFFF)
    val islandLine = Color(0x2EFFFFFF)
    val scrim = Color(0xB3000000)
}

/** Type ramp measured from the validated interface. */
object ExcodeType {
    private var installed by mutableStateOf(TypeRamp(FontFamily.SansSerif, FontFamily.Monospace))

    /** The platform installs its faces once, before the first frame it wants to show. */
    fun install(ramp: TypeRamp) {
        if (installed != ramp) installed = ramp
    }

    private val sans: FontFamily get() = installed.sans
    private val mono: FontFamily get() = installed.mono

    val display: TextStyle get() = TextStyle(fontFamily = sans, fontSize = 26.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold, letterSpacing = (-1).sp)
    val greet: TextStyle get() = TextStyle(fontFamily = sans, fontSize = 24.sp, lineHeight = 31.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.35).sp)
    val heading: TextStyle get() = TextStyle(fontFamily = sans, fontSize = 20.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.7).sp)

    val body: TextStyle get() = TextStyle(fontFamily = sans, fontSize = 12.5.sp, lineHeight = 20.6.sp)
    val bodySmall: TextStyle get() = TextStyle(fontFamily = sans, fontSize = 11.sp, lineHeight = 17.sp)
    val label: TextStyle get() = TextStyle(fontFamily = sans, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.135).sp)
    val caption: TextStyle get() = TextStyle(fontFamily = sans, fontSize = 11.sp)
    val action: TextStyle get() = TextStyle(fontFamily = sans, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    val title: TextStyle get() = TextStyle(fontFamily = sans, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.12).sp)

    val eyebrow: TextStyle get() = TextStyle(fontFamily = mono, fontSize = 8.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.4.sp)
    val panelTitle: TextStyle get() = TextStyle(fontFamily = sans, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
    val statusBar: TextStyle get() = TextStyle(fontFamily = mono, fontSize = 11.sp)
    val keyCap: TextStyle get() = TextStyle(fontFamily = mono, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    val monoText: TextStyle get() = TextStyle(fontFamily = mono)

    val code: TextStyle get() = TextStyle(fontFamily = mono, fontSize = 12.5.sp, lineHeight = 19.sp)
    val codeSmall: TextStyle get() = TextStyle(fontFamily = mono, fontSize = 11.5.sp, lineHeight = 17.sp)
    val terminal: TextStyle get() = TextStyle(fontFamily = mono, fontSize = 12.sp, lineHeight = 18.sp)
}

object ExcodeShape {
    val xs = RoundedCornerShape(4.dp)
    val sm = RoundedCornerShape(6.dp)
    val md = RoundedCornerShape(8.dp)
    val card = RoundedCornerShape(10.dp)
    val panel = RoundedCornerShape(11.dp)
    val lg = RoundedCornerShape(12.dp)
    val sheet = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp)
    val pill = RoundedCornerShape(percent = 50)
}

/** Layout constants of the shell chrome. */
object ExcodeMetrics {
    val hairline = 1.dp
    val titleBar = 36.dp
    val titleButton = 26.dp
    val island = 22.dp
    val statusBar = 22.dp
    val panelHead = 32.dp
    val panelButton = 24.dp
    val key = 30.dp
    val keyMinWidth = 34.dp
    val composerRadius = 8.dp
    val gutter = 44.dp
}
