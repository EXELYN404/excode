package com.exelyn.excode.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.exelyn.excode.core.CoreBridge
import com.exelyn.excode.ui.explorer.FileTypeIcon
import com.exelyn.excode.ui.shell.Hairline
import com.exelyn.excode.ui.shell.KeyToken
import com.exelyn.excode.ui.shell.LocalKeySink
import com.exelyn.excode.ui.shell.SpecialKey
import com.exelyn.excode.ui.ux.Glyph
import com.exelyn.excode.ui.theme.Excode
import com.exelyn.excode.ui.theme.ExcodeMetrics
import com.exelyn.excode.ui.theme.ExcodeType

private data class Doc(val path: String, var text: TextFieldValue, var dirty: Boolean = false)

private val starter = """
    // Excode Core Engine — bootstrap
    mod pty
    mod fs

    use core::log

    pub const VERSION: str = "0.1.0"

    pub fn main(args: &[str]) -> i32 {
        let listener = ipc::listen(SOCKET) or return 1
        log::info("excode-core ${'$'}{VERSION}")
        return 0
    }
""".trimIndent()

@Composable
fun EditorPane(core: CoreBridge, onKeySink: ((KeyToken) -> Unit) -> Unit) {
    val docs = remember {
        mutableStateOf(
            listOf(
                Doc("src/main.lyn", TextFieldValue(starter, TextRange(0))),
                Doc("src/sandbox.lyn", TextFieldValue("// Path confinement\nimport std.fs\n", TextRange(0))),
                Doc("lyn.json", TextFieldValue("{\n  \"name\": \"excode-core\"\n}\n", TextRange(0))),
            )
        )
    }
    var active by remember { mutableStateOf(0) }
    val focus = remember { FocusRequester() }
    var completions by remember { mutableStateOf(LynCompletions.snippets.take(0)) }

    val doc = docs.value[active]

    fun update(next: TextFieldValue) {
        val copy = docs.value.toMutableList()
        copy[active] = copy[active].copy(text = next, dirty = true)
        docs.value = copy
        val prefix = next.text.take(next.selection.end).takeLastWhile { it.isLetterOrDigit() || it == '_' }
        completions = if (prefix.length >= 2) LynCompletions.forPrefix(prefix) else emptyList()
    }

    fun insert(raw: String) {
        val value = doc.text
        val start = value.selection.min
        val end = value.selection.max
        val text = value.text.replaceRange(start, end, raw)
        update(TextFieldValue(text, TextRange(start + raw.length)))
    }

    val sink: (KeyToken) -> Unit = { token ->
        when (token) {
            is KeyToken.Insert -> insert(token.text.removePrefix("\u0000ctrl:"))
            is KeyToken.Special -> when (token.key) {
                SpecialKey.Tab -> insert("    ")
                SpecialKey.Enter -> insert("\n")
                SpecialKey.Backspace -> {
                    val value = doc.text
                    if (value.selection.min > 0) {
                        val at = value.selection.min
                        update(TextFieldValue(value.text.removeRange(at - 1, at), TextRange(at - 1)))
                    }
                }
                SpecialKey.Left -> update(doc.text.copy(selection = TextRange((doc.text.selection.min - 1).coerceAtLeast(0))))
                SpecialKey.Right -> update(doc.text.copy(selection = TextRange((doc.text.selection.max + 1).coerceAtMost(doc.text.text.length))))
                SpecialKey.Up, SpecialKey.Down, SpecialKey.Escape, SpecialKey.Ctrl -> Unit
            }
        }
    }

    LaunchedEffect(Unit) { onKeySink(sink) }

    Column(Modifier.fillMaxSize().background(Excode.editor)) {
        FileStrip(
            docs = docs.value.map { it.path },
            active = active,
            dirty = docs.value.map { it.dirty },
            onSelect = { active = it },
            onClose = { index ->
                if (docs.value.size > 1) {
                    docs.value = docs.value.toMutableList().also { it.removeAt(index) }
                    active = active.coerceAtMost(docs.value.lastIndex)
                }
            },
        )
        Row(Modifier.weight(1f).fillMaxWidth()) {
            val lines = doc.text.text.count { it == '\n' } + 1
            Column(
                Modifier
                    .width(ExcodeMetrics.gutter)
                    .fillMaxSize()
                    .padding(top = 10.dp),
                horizontalAlignment = Alignment.End,
            ) {
                repeat(lines.coerceAtMost(400)) { index ->
                    Text(
                        "${index + 1}",
                        style = ExcodeType.codeSmall.copy(color = Excode.line.copy(alpha = 0.9f)),
                        textAlign = TextAlign.End,
                        modifier = Modifier.padding(end = 8.dp, bottom = 3.dp),
                    )
                }
            }
            Box(Modifier.width(1.dp).fillMaxSize().background(Excode.lineSoft))
            BasicTextField(
                value = doc.text,
                onValueChange = { update(it) },
                textStyle = ExcodeType.code.copy(color = Excode.fg),
                cursorBrush = SolidColor(Excode.purple),
                visualTransformation = { LynSyntax.highlight(it.text).let { annotated -> androidx.compose.ui.text.input.TransformedText(annotated, androidx.compose.ui.text.input.OffsetMapping.Identity) } },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize()
                    .padding(10.dp)
                    .focusRequester(focus),
            )
        }

        if (completions.isNotEmpty()) {
            Hairline(Excode.line)
            Row(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                completions.forEach { item ->
                    Row(
                        Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(Excode.hover)
                            .border(1.dp, Excode.line, RoundedCornerShape(6.dp))
                            .clickable {
                                insert(item.insert)
                                completions = emptyList()
                            }
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(item.label, style = ExcodeType.codeSmall.copy(color = LynSyntax.colorOf(item.kind)))
                        Text(
                            "  ${item.detail}",
                            style = ExcodeType.caption.copy(color = Excode.subtle),
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FileStrip(docs: List<String>, active: Int, dirty: List<Boolean>, onSelect: (Int) -> Unit, onClose: (Int) -> Unit) {
    Column {
        Row(
            Modifier.fillMaxWidth().height(35.dp).horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            docs.forEachIndexed { index, path ->
                val selected = index == active
                Column(
                    Modifier
                        .height(35.dp)
                        .background(if (selected) Excode.editor else Excode.base)
                        .clickable { onSelect(index) },
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(2.dp)
                            .background(if (selected) Excode.blue else Color.Transparent),
                    )
                    Row(
                        Modifier
                            .height(33.dp)
                            .padding(start = 12.dp, end = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        FileTypeIcon(
                            name = path.substringAfterLast('/'),
                            dir = false,
                            expanded = false,
                            modifier = Modifier.width(13.dp).height(13.dp),
                        )
                        Text(
                            path.substringAfterLast('/'),
                            style = ExcodeType.body.copy(fontSize = 12.sp, lineHeight = 15.sp).copy(
                                color = if (selected) Excode.fg else Excode.muted,
                                fontWeight = if (selected) androidx.compose.ui.text.font.FontWeight.Medium else androidx.compose.ui.text.font.FontWeight.Normal,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 130.dp),
                        )
                        if (dirty[index]) {
                            Box(Modifier.width(8.dp).height(8.dp).clip(RoundedCornerShape(4.dp)).background(Excode.muted))
                        }
                        if (selected) {
                            Box(
                                Modifier
                                    .width(16.dp)
                                    .height(16.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .clickable { onClose(index) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Glyph("x", Excode.muted, 12)
                            }
                        }
                    }
                }
                Box(Modifier.width(1.dp).height(35.dp).background(Excode.line))
            }
        }
        Hairline(Excode.line)
    }
}

/** Language mark for Lyn files: hex outline with a diagonal cut. */
@Composable
fun LynFileMark(active: Boolean, size: Int = 12) {
    androidx.compose.foundation.Canvas(Modifier.width(size.dp).height(size.dp)) {
        val color: Color = if (active) Excode.purple else Excode.subtle
        val w = this.size.width
        val h = this.size.height
        val path = androidx.compose.ui.graphics.Path().apply {
            moveTo(w * 0.5f, h * 0.06f)
            lineTo(w * 0.94f, h * 0.29f)
            lineTo(w * 0.94f, h * 0.71f)
            lineTo(w * 0.5f, h * 0.94f)
            lineTo(w * 0.06f, h * 0.71f)
            lineTo(w * 0.06f, h * 0.29f)
            close()
        }
        drawPath(path, color, style = androidx.compose.ui.graphics.drawscope.Stroke(width = w * 0.12f))
        drawLine(color, androidx.compose.ui.geometry.Offset(w * 0.34f, h * 0.5f), androidx.compose.ui.geometry.Offset(w * 0.66f, h * 0.5f), strokeWidth = w * 0.1f)
    }
}
