package com.exelyn.excode.ui.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.exelyn.excode.ui.app.ExcodeState
import com.exelyn.excode.ui.app.SessionItem
import com.exelyn.excode.ui.theme.Excode
import com.exelyn.excode.ui.theme.ExcodeType
import com.exelyn.excode.ui.ux.Dot
import com.exelyn.excode.ui.ux.Glyph
import com.exelyn.excode.ui.ux.Hairline

/** Conversation history, opened from the home pane. */
@Composable
fun SessionDrawer(state: ExcodeState) {
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Excode.scrim)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                    state.drawer = false
                },
        )
        Column(
            Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .width(266.dp)
                .background(Excode.surface)
                .border(1.dp, Color(0xFF232323)),
        ) {
            Row(
                Modifier.fillMaxWidth().height(44.dp).padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Sessions", style = ExcodeType.action.copy(fontWeight = FontWeight.SemiBold), color = Excode.fg, modifier = Modifier.weight(1f))
                Row(
                    Modifier
                        .height(26.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(Color(0x12FFFFFF))
                        .clickable { state.drawer = false }
                        .padding(horizontal = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Glyph("plus", Excode.fg, 11)
                    Text("New chat", style = ExcodeType.caption.copy(color = Excode.fg))
                }
            }
            Hairline()
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (state.sessions.isEmpty()) {
                    Text(
                        "No conversations yet. Send a prompt and it will be saved here.",
                        style = ExcodeType.bodySmall,
                        color = Color(0xFF777777),
                        modifier = Modifier.padding(10.dp),
                    )
                }
                state.sessions.forEach { session ->
                    SessionRow(session) { state.drawer = false }
                }
            }
        }
    }
}

@Composable
private fun SessionRow(session: SessionItem, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(if (session.active) Color(0x10FFFFFF) else Color(0x05FFFFFF))
            .border(1.dp, if (session.active) Color(0xFF2A2A2A) else Color(0xFF1B1B1B), RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Dot(if (session.active) Excode.fg else Excode.subtle, 5.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(session.title, style = ExcodeType.title, color = Excode.fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(session.detail, style = ExcodeType.caption, color = Color(0xFF777777), maxLines = 1)
        }
    }
}
