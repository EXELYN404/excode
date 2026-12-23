package com.exelyn.excode.ui.onboarding

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Canvas
import com.exelyn.excode.R
import com.exelyn.excode.ui.theme.Excode
import com.exelyn.excode.ui.theme.ExcodeType
import com.exelyn.excode.ui.ux.Glyph

/** Onboarding entry point, matching the validated welcome surface. */
@Composable
fun WelcomeScreen(
    folder: String,
    version: String,
    onGitHub: () -> Unit,
    onContinue: () -> Unit,
    onNewProject: () -> Unit,
    onConnectAgent: () -> Unit,
    onSkip: () -> Unit,
) {
    Box(Modifier.fillMaxSize().background(Excode.base)) {
        AmbientOrbits()
        Column(
            Modifier.fillMaxSize().padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 12.dp),
        ) {
            Column(
                Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                Image(
                    painter = painterResource(R.drawable.excode_app_icon),
                    contentDescription = null,
                    modifier = Modifier.size(64.dp).clip(RoundedCornerShape(18.dp)),
                )
                Text("Excode", style = ExcodeType.display, color = Excode.fg)
                Text(
                    "Workspace, Exelyn Shell and your agent run on this device.",
                    style = ExcodeType.caption.copy(lineHeight = 17.sp),
                    color = Color(0xFF999999),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(max = 296.dp),
                )
            }

            Spacer(Modifier.weight(1f))

            Column(
                Modifier.fillMaxWidth().padding(horizontal = 15.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                WelcomeAction(
                    icon = "github",
                    stroke = 1.6f,
                    iconSize = 17,
                    title = "Sign in with GitHub",
                    subtitle = "Pick a repository and branch — the agent opens your project",
                    primary = true,
                    height = 79,
                    onClick = onGitHub,
                )
                WelcomeAction(
                    icon = "folder-open",
                    iconSize = 15,
                    title = "Continue without login",
                    subtitle = folder,
                    height = 62,
                    muted = true,
                    onClick = onContinue,
                )
                WelcomeAction(
                    icon = "plus",
                    iconSize = 15,
                    title = "New Lyn project",
                    subtitle = "main.lyn, lyn.json, src/",
                    height = 62,
                    onClick = onNewProject,
                )
                WelcomeAction(
                    icon = "cpu",
                    iconSize = 15,
                    title = "Connect an agent",
                    subtitle = "CLI binary, OpenAI-compatible API, local socket",
                    height = 62,
                    onClick = onConnectAgent,
                )
            }

            Spacer(Modifier.weight(1f))

            Column(Modifier.fillMaxWidth().padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Excode $version · Exelyn Research",
                    style = ExcodeType.caption.copy(letterSpacing = 0.11.sp),
                    color = Excode.subtle,
                )
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                    Box(
                        Modifier
                            .height(38.dp)
                            .clip(RoundedCornerShape(percent = 50))
                            .background(Color(0x06FFFFFF))
                            .border(1.dp, Color(0xE6EDEDED), RoundedCornerShape(percent = 50))
                            .clickable(onClick = onSkip)
                            .padding(horizontal = 17.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("Skip setup", style = ExcodeType.action, color = Excode.fg)
                    }
                }
            }
        }
    }
}

@Composable
private fun WelcomeAction(
    icon: String,
    title: String,
    subtitle: String,
    height: Int,
    iconSize: Int = 15,
    stroke: Float = 2f,
    primary: Boolean = false,
    muted: Boolean = false,
    onClick: () -> Unit,
) {
    val titleColor = when {
        primary -> Color(0xFF0B0B0B)
        muted -> Excode.muted
        else -> Excode.fg
    }
    val subtitleColor = when {
        primary -> Color(0xFF4A4A4A)
        else -> Excode.subtle
    }
    Row(
        Modifier
            .fillMaxWidth()
            .height(height.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                when {
                    primary -> Color(0xFFE9E9E9)
                    muted -> Color.Transparent
                    else -> Color(0x08FFFFFF)
                },
            )
            .border(
                1.dp,
                when {
                    primary -> Color(0xFFE9E9E9)
                    muted -> Color(0xFF1D1D1D)
                    else -> Excode.line
                },
                RoundedCornerShape(12.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = if (primary) 14.dp else 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Glyph(icon, if (primary) Color(0xFF0B0B0B) else if (muted) Excode.muted else Excode.fg, iconSize, stroke = stroke)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = ExcodeType.label.merge(androidx.compose.ui.text.TextStyle(fontSize = if (primary) 13.5.sp else 13.sp)), color = titleColor)
            Text(subtitle, style = ExcodeType.caption, color = subtitleColor)
        }
    }
}

/** Two soft orbit arcs and a diffuse glow, drawn instead of shipping a bitmap. */
@Composable
private fun AmbientOrbits() {
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(440.dp)
                .padding(horizontal = 0.dp),
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val w = size.width * 1.25f
                val h = size.height * 0.96f
                drawOval(
                    brush = Brush.verticalGradient(
                        listOf(Color(0x09FFFFFF), Color.Transparent),
                        startY = 0f,
                        endY = h * 0.72f,
                    ),
                    topLeft = Offset((size.width - w) / 2f, -h * 0.42f),
                    size = Size(w, h),
                )
                drawOval(
                    color = Color(0x21D2D2D2),
                    topLeft = Offset((size.width - w) / 2f, -h * 0.42f),
                    size = Size(w, h),
                    style = Stroke(width = 1f),
                )
            }
        }
        Box(
            Modifier.align(Alignment.TopCenter).padding(top = 120.dp).width(288.dp).height(640.dp).blur(45.dp),
        ) {
            Canvas(Modifier.fillMaxSize()) {
                drawOval(
                    brush = Brush.radialGradient(
                        listOf(Color(0x13B4B4B4), Color.Transparent),
                        center = Offset(size.width / 2f, size.height / 2f),
                        radius = size.width / 2f,
                    ),
                    topLeft = Offset.Zero,
                    size = size,
                )
            }
        }
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(260.dp)) {
            Canvas(Modifier.fillMaxSize()) {
                val w = size.width * 1.25f
                val h = 420.dp.toPx()
                drawOval(
                    brush = Brush.verticalGradient(
                        listOf(Color.Transparent, Color(0x09FFFFFF)),
                        startY = h * 0.3f,
                        endY = h,
                    ),
                    topLeft = Offset((size.width - w) / 2f, size.height - h * 0.55f),
                    size = Size(w, h),
                )
                drawOval(
                    color = Color(0x1AD2D2D2),
                    topLeft = Offset((size.width - w) / 2f, size.height - h * 0.55f),
                    size = Size(w, h),
                    style = Stroke(width = 1f),
                )
            }
        }
    }
}
