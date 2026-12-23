package com.exelyn.excode.ui.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.exelyn.excode.ui.app.ExcodeState
import com.exelyn.excode.ui.app.Message
import com.exelyn.excode.ui.theme.Excode
import com.exelyn.excode.ui.theme.ExcodeType
import com.exelyn.excode.ui.ux.Glyph
import com.exelyn.excode.ui.env.exImage
import com.exelyn.excode.ui.env.LocalEnv

@Composable
fun HomePane(state: ExcodeState) {
    Column(Modifier.fillMaxSize().background(Excode.base)) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (state.messages.isEmpty()) {
                HomeHero(state)
            } else {
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 16.dp,
                        bottom = 12.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(state.messages) { message -> ThreadRow(message) }
                }
            }
        }
        Composer(state)
    }
}

@Composable
private fun HomeHero(state: ExcodeState) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 26.dp, bottom = 18.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(top = 6.dp, bottom = 2.dp),
        ) {
            Image(
                painter = exImage("excode_wordmark"),
                contentDescription = "Excode",
                modifier = Modifier.widthIn(max = 128.dp).height(33.dp),
            )
            Text(greeting(LocalEnv.current.hour(), LocalEnv.current.dayOfYear()), style = ExcodeType.greet, color = Excode.fg)
            Text(
                heroSubtitle(state),
                style = ExcodeType.body,
                color = Excode.muted,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 292.dp),
            )
        }

        Column(
            Modifier.padding(top = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            ContextLine("folder", state.folder, "2 items") { state.pane = com.exelyn.excode.ui.app.Pane.Explorer }
            ContextLine("branch", "Connect GitHub", "") { }
        }

        Row(
            Modifier.fillMaxWidth().padding(top = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            HomeAction("plus", "New Lyn Project", primary = true, modifier = Modifier.weight(1f), onClick = { })
            HomeAction("folder-open", "Open Folder", primary = false, modifier = Modifier.weight(1f), onClick = { state.pane = com.exelyn.excode.ui.app.Pane.Explorer })
        }
    }
}

@Composable
private fun ContextLine(icon: String, main: String, meta: String, onClick: () -> Unit) {
    Row(
        Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Glyph(icon, Color(0xFF9D9D9D), 13, stroke = 1.8f)
        Text(
            main,
            style = ExcodeType.monoText.copy(fontSize = 11.sp, lineHeight = 14.3.sp),
            color = Color(0xFF9D9D9D),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (meta.isNotEmpty()) {
            Text(
                meta,
                style = ExcodeType.monoText.copy(fontSize = 10.sp, lineHeight = 13.sp),
                color = Excode.faint,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun HomeAction(icon: String, label: String, primary: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(
        modifier
            .height(42.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (primary) Color(0xFFEEEEEE) else Color.Transparent)
            .border(1.dp, if (primary) Color(0xFFEEEEEE) else Color(0xFF2C2C2C), RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Glyph(icon, if (primary) Color(0xFF111111) else Color(0xFFB5B5B5), 13)
        Text(
            label,
            style = ExcodeType.action,
            color = if (primary) Color(0xFF111111) else Color(0xFFB5B5B5),
            modifier = Modifier.padding(start = 8.dp),
            maxLines = 1,
        )
    }
}

@Composable
private fun ThreadRow(message: Message) {
    val user = message.role == Message.Role.User
    val system = message.role == Message.Role.System
    val shape = RoundedCornerShape(12.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 22.dp)
            .then(
                if (user) Modifier.clip(shape).background(Color(0xFF101010)).border(1.dp, Color(0xFF1E1E1E), shape)
                else Modifier,
            ),
        verticalAlignment = Alignment.Top,
    ) {
        if (user) Box(Modifier.width(2.dp).height(IntrinsicSize.Min).fillMaxHeight().background(Color(0xFF343434)))
        Column(
            Modifier
                .weight(1f)
                .then(if (user) Modifier.padding(start = 12.dp, end = 13.dp, top = 10.dp, bottom = 10.dp) else Modifier),
        ) {
            Text(
                when (message.role) {
                    Message.Role.User -> "You"
                    Message.Role.Agent -> "Assistant"
                    Message.Role.System -> "System"
                },
                style = ExcodeType.monoText.copy(
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.7.sp,
                ),
                color = if (user) Color(0xFF9C9C9C) else Excode.subtle,
                modifier = Modifier.padding(bottom = 5.dp),
            )
            Text(
                message.text,
                style = ExcodeType.body.copy(
                    fontSize = if (system) 12.sp else 13.5.sp,
                    lineHeight = if (system) 20.sp else 22.7.sp,
                ),
                color = if (system) Excode.subtle else Excode.fg,
            )
        }
    }
}

private val GREET = mapOf(
    "morning" to listOf("Good morning", "Morning", "Early start"),
    "afternoon" to listOf("Good afternoon", "Afternoon", "Back at it"),
    "evening" to listOf("Good evening", "Evening", "Ready when you are"),
    "night" to listOf("Working late", "Still up", "Quiet hours"),
)

private fun bucket(hour: Int): String = when {
    hour in 5..10 -> "morning"
    hour in 11..16 -> "afternoon"
    hour in 17..21 -> "evening"
    else -> "night"
}

/** Time says hello, state says what to do next. Stable for the hour, so no flicker. */
internal fun greeting(hour: Int, day: Int = 0): String {
    val lines = GREET.getValue(bucket(hour))
    return lines[(day + hour) % lines.size]
}

private fun heroSubtitle(state: ExcodeState): String = when {
    !state.agent.ready -> "Connect an agent once, then describe the change you want. Everything runs on this device."
    state.messages.isNotEmpty() -> "Your last session is saved. Start a new turn, or reopen it from the chat tab."
    state.agent.name == "Exelyn Agent" -> "${state.agent.name} on ${state.model}. Describe the change you want."
    else -> "Workspace, Exelyn Shell and your agent run on this device."
}
