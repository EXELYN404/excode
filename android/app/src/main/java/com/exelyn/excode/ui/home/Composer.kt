package com.exelyn.excode.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.exelyn.excode.ui.app.Approval
import com.exelyn.excode.ui.app.ExcodeState
import com.exelyn.excode.ui.theme.Excode
import com.exelyn.excode.ui.theme.ExcodeShape
import com.exelyn.excode.ui.theme.ExcodeType
import com.exelyn.excode.ui.ux.Dot
import com.exelyn.excode.ui.ux.Glyph

/** Prompt box with the mode, model, approval and send controls of the validated design. */
@Composable
fun Composer(state: ExcodeState) {
    var draft by remember { mutableStateOf("") }

    fun submit() {
        state.send(draft)
        draft = ""
    }

    Box(Modifier.padding(10.dp).fillMaxWidth()) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(Excode.base)
                .border(1.dp, Excode.line, RoundedCornerShape(8.dp)),
        ) {
            if (state.attachments.isNotEmpty()) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 8.dp, end = 8.dp, top = 8.dp)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    state.attachments.forEach { path ->
                        Row(
                            Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0x0AFFFFFF))
                                .border(1.dp, Excode.line, RoundedCornerShape(6.dp))
                                .padding(start = 8.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            com.exelyn.excode.ui.editor.LynFileMark(active = false, size = 10)
                            Text(path, style = ExcodeType.caption, color = Excode.fg, maxLines = 1)
                            Box(
                                Modifier.size(16.dp).clip(RoundedCornerShape(4.dp)).clickable { state.detach(path) },
                                contentAlignment = Alignment.Center,
                            ) { Glyph("x", Excode.subtle, 9) }
                        }
                    }
                }
            }
            BasicTextField(
                value = draft,
                onValueChange = { draft = it },
                textStyle = ExcodeType.body.copy(fontSize = 12.sp, lineHeight = 19.2.sp, color = Excode.fg),
                cursorBrush = SolidColor(Excode.fg),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { submit() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 42.dp)
                    .padding(start = 12.dp, end = 12.dp, top = 9.dp, bottom = 4.dp),
                decorationBox = { inner ->
                    if (draft.isEmpty()) {
                        Text(
                            "Ask about this workspace",
                            style = ExcodeType.body.copy(fontSize = 12.sp, lineHeight = 19.2.sp),
                            color = Color(0xFF6E6E6E),
                        )
                    }
                    inner()
                },
            )
            Row(
                Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    Modifier
                        .size(18.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .clickable { state.sheet = com.exelyn.excode.ui.app.SheetId.NewFile },
                    contentAlignment = Alignment.Center,
                ) { Glyph("plus", Excode.muted, 14) }
                ModePill(
                    label = modeLabel(state),
                    on = state.mode == "ask",
                    onClick = { state.cycleMode() },
                )
                ModelChip(state.model) { state.sheet = com.exelyn.excode.ui.app.SheetId.Model }
                Box(Modifier.weight(1f))
                ApprovalChip(state) { state.cycleApproval() }
                Box(
                    Modifier.size(18.dp).clip(RoundedCornerShape(4.dp)).clickable { state.runSheet = true },
                    contentAlignment = Alignment.Center,
                ) { Glyph("sliders", Excode.muted, 14) }
                Box(
                    Modifier
                        .size(24.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Excode.fg)
                        .clickable { submit() },
                    contentAlignment = Alignment.Center,
                ) { Glyph("arrow-up", Excode.base, 14) }
            }
        }
    }
}

@Composable
private fun modeLabel(state: ExcodeState): String {
    if (state.mode != "ask") return "Agent"
    val model = state.model.substringBefore(":latest")
    return if (model.isBlank()) "Ask" else "Ask \u00B7 $model"
}

@Composable
private fun ModePill(label: String, on: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .heightIn(min = 22.dp)
            .clip(RoundedCornerShape(percent = 50))
            .background(if (on) Excode.raised else Color.Transparent)
            .border(1.dp, Excode.line, RoundedCornerShape(percent = 50))
            .clickable(onClick = onClick)
            .padding(start = 8.dp, end = 7.dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Text(
            label,
            style = ExcodeType.action.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Medium, fontSize = 12.sp),
            color = if (on) Excode.fg else Excode.muted,
        )
        Glyph("chevron-down", if (on) Excode.fg else Excode.muted, 10)
    }
}

@Composable
private fun ModelChip(model: String, onClick: () -> Unit) {
    Row(
        Modifier
            .heightIn(min = 22.dp)
            .clip(RoundedCornerShape(percent = 50))
            .border(1.dp, Excode.line, RoundedCornerShape(percent = 50))
            .clickable(onClick = onClick)
            .padding(start = 8.dp, end = 7.dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            model,
            style = ExcodeType.monoText.copy(fontSize = 10.5.sp),
            color = Excode.muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ApprovalChip(state: ExcodeState, onClick: () -> Unit) {
    val (dot, line, text) = when (state.approval) {
        Approval.Manual -> Triple(Color(0xFFDFAE6B), Color(0xFF3A2F22), Color(0xFFDFAE6B))
        Approval.Auto -> Triple(Color(0xFF77D29A), Color(0xFF233A2B), Color(0xFF77D29A))
        Approval.Normal -> Triple(Color(0xFF8A8A8A), Color(0xFF262626), Color(0xFFA8A8A8))
    }
    Row(
        Modifier
            .heightIn(min = 22.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(Color(0xFF101010))
            .border(1.dp, line, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Dot(dot, 5.dp)
        Text(
            state.approval.label,
            style = ExcodeType.monoText.copy(fontSize = 9.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold, letterSpacing = 0.5.sp),
            color = text,
        )
    }
}
