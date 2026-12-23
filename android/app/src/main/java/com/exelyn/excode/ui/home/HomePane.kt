package com.exelyn.excode.ui.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.exelyn.excode.R
import com.exelyn.excode.ui.app.ExcodeState
import com.exelyn.excode.ui.app.Message
import com.exelyn.excode.ui.theme.Excode
import com.exelyn.excode.ui.theme.ExcodeType
import com.exelyn.excode.ui.ux.Glyph
import java.time.LocalTime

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
                painter = painterResource(R.drawable.excode_wordmark),
                contentDescription = "Excode",
                modifier = Modifier.widthIn(max = 128.dp).height(33.dp),
            )
            Text(greeting(), style = ExcodeType.greet, color = Excode.fg)
            Text(
                "${state.agent.name} on ${state.model}. Describe the change you want.",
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
    when (message.role) {
        Message.Role.User -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Text(
                message.text,
                style = ExcodeType.body.copy(color = Excode.fg),
                modifier = Modifier
                    .widthIn(max = 300.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0x14FFFFFF))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }

        Message.Role.Agent -> Text(message.text, style = ExcodeType.body, color = Excode.fg)

        Message.Role.System -> Text(
            message.text,
            style = ExcodeType.bodySmall,
            color = Excode.subtle,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0x0AFFFFFF))
                .padding(horizontal = 12.dp, vertical = 10.dp),
        )
    }
}

internal fun greeting(now: LocalTime = LocalTime.now()): String {
    val hour = now.hour
    return when {
        hour in 5..11 -> "Good morning"
        hour in 12..16 -> "Good afternoon"
        hour in 17..21 -> "Good evening"
        else -> "Working late"
    }
}
