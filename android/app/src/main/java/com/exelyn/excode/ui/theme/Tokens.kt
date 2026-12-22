package com.exelyn.excode.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Single source of truth for the Excode surface. Values mirror the desktop theme. */
object Excode {
    val base = Color(0xFF000000)
    val editor = Color(0xFF0A0A0A)
    val raised = Color(0xFF101010)
    val hover = Color(0x14FFFFFF)
    val active = Color(0x1FFFFFFF)
    val selection = Color(0x26FFFFFF)

    val fg = Color(0xFFEDEDED)
    val muted = Color(0xFFA1A1A1)
    val subtle = Color(0xFF878787)

    val line = Color(0xFF242424)
    val lineSoft = Color(0xFF1A1A1A)

    val blue = Color(0xFF62A6FF)
    val pink = Color(0xFFF05B8D)
    val green = Color(0xFF58C760)
    val yellow = Color(0xFFF99902)
    val purple = Color(0xFFB675F1)
    val cyan = Color(0xFF14CBB7)
    val red = Color(0xFFF56464)

    val comment = Color(0xFF7C7C7C)
    val keyword = pink
    val string = green
    val function = purple
    val constant = blue
    val type = blue
    val operator = pink
    val number = yellow
    val attribute = cyan
}

object ExcodeType {
    val mono = FontFamily.Monospace

    val code = TextStyle(fontFamily = mono, fontSize = 13.sp, lineHeight = 20.sp, letterSpacing = 0.sp)
    val codeSmall = TextStyle(fontFamily = mono, fontSize = 11.5.sp, lineHeight = 17.sp)
    val terminal = TextStyle(fontFamily = mono, fontSize = 12.5.sp, lineHeight = 18.sp)
    val label = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.2.sp)
    val caption = TextStyle(fontSize = 11.sp, lineHeight = 14.sp, letterSpacing = 0.2.sp)
    val title = TextStyle(fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.1.sp)
}

object ExcodeShape {
    val sm = RoundedCornerShape(6.dp)
    val md = RoundedCornerShape(10.dp)
    val lg = RoundedCornerShape(14.dp)
}

object ExcodeMetrics {
    val hairline = 1.dp
    val gutter = 44.dp
    val extraKey = 34.dp
    val tabBar = 52.dp
}
