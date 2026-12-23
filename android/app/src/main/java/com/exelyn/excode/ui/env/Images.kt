package com.exelyn.excode.ui.env

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.graphics.painter.Painter

/** Resolves a named mark, drawing nothing when the platform does not carry it. */
@Composable
fun exImage(name: String): Painter = LocalEnv.current.images.painter(name) ?: ColorPainter(Color.Transparent)
