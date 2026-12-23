package com.exelyn.excode.ui.terminal

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.exelyn.excode.core.CoreBridge
import com.exelyn.excode.ui.shell.Hairline
import com.exelyn.excode.ui.shell.KeyToken
import com.exelyn.excode.ui.shell.SpecialKey
import com.exelyn.excode.ui.ux.Glyph
import com.exelyn.excode.ui.theme.Excode
import com.exelyn.excode.ui.theme.ExcodeMetrics
import com.exelyn.excode.ui.theme.ExcodeType

private data class Line(val text: String, val kind: Kind) {
    enum class Kind { Command, Output, Muted, Error }
}

@Composable
fun ShellPane(core: CoreBridge, onKeySink: ((KeyToken) -> Unit) -> Unit) {
    val lines = remember { mutableStateListOf<Line>() }
    var input by remember { mutableStateOf(TextFieldValue("")) }
    val listState = rememberLazyListState()

    fun submit() {
        val command = input.text.trim()
        if (command.isEmpty()) return
        lines += Line("~ $ $command", Line.Kind.Command)
        val output = respond(command)
        if (output.isNotEmpty()) {
            output.lines().forEach { lines += Line(it, if (it.startsWith("ash:")) Line.Kind.Error else Line.Kind.Output) }
        }
        input = TextFieldValue("")
    }

    val sink: (KeyToken) -> Unit = { token ->
        when (token) {
            is KeyToken.Insert -> input = TextFieldValue(input.text + token.text.removePrefix("\u0000ctrl:"))
            is KeyToken.Special -> when (token.key) {
                SpecialKey.Enter -> submit()
                SpecialKey.Backspace -> if (input.text.isNotEmpty()) input = TextFieldValue(input.text.dropLast(1))
                SpecialKey.Tab -> input = TextFieldValue(input.text + "  ")
                else -> Unit
            }
        }
    }

    LaunchedEffect(Unit) { onKeySink(sink) }
    LaunchedEffect(lines.size) { if (lines.isNotEmpty()) listState.animateScrollToItem(lines.lastIndex) }

    Column(Modifier.fillMaxSize().background(Excode.base)) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(ExcodeMetrics.panelHead + 6.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Glyph("terminal", Excode.muted, 13)
            Row(
                Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(Excode.active)
                    .height(22.dp)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Box(Modifier.size(6.dp).clip(RoundedCornerShape(3.dp)).background(Excode.green))
                Text("1", style = ExcodeType.monoText.copy(fontSize = 12.sp), color = Excode.muted)
            }
            Box(Modifier.weight(1f))
            PanelAction("plus")
            PanelAction("x")
        }
        Hairline()

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 10.dp),
        ) {
            itemsIndexed(lines) { _, line ->
                Text(
                    line.text,
                    style = ExcodeType.terminal.copy(
                        fontSize = 12.sp,
                        lineHeight = 18.6.sp,
                        color = when (line.kind) {
                            Line.Kind.Command -> Color(0xFFD6D6D6)
                            Line.Kind.Output -> Color(0xFFD6D6D6)
                            Line.Kind.Muted -> Excode.subtle
                            Line.Kind.Error -> Excode.red
                        },
                    ),
                )
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("~", style = ExcodeType.terminal.copy(fontSize = 12.sp, lineHeight = 18.6.sp), color = Excode.subtle)
                    Text(" $", style = ExcodeType.terminal.copy(fontSize = 12.sp, lineHeight = 18.6.sp), color = Excode.green)
                    Text(" ", style = ExcodeType.terminal.copy(fontSize = 12.sp, lineHeight = 18.6.sp))
                    Box(Modifier.width(7.dp).height(15.dp).background(Color(0xFFD8D8D8)))
                }
            }
        }

        Row(
            Modifier
                .fillMaxWidth()
                .background(Color(0xFF080808))
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("$", style = ExcodeType.monoText.copy(fontSize = 12.sp), color = Excode.green)
            BasicTextField(
                value = input,
                onValueChange = { input = it },
                singleLine = true,
                textStyle = ExcodeType.monoText.copy(fontSize = 12.sp).copy(color = Excode.fg),
                cursorBrush = SolidColor(Excode.fg),
                modifier = Modifier.weight(1f),
                decorationBox = { inner ->
                    if (input.text.isEmpty()) {
                        Text("Command", style = ExcodeType.monoText.copy(fontSize = 12.sp), color = Excode.subtle)
                    }
                    inner()
                },
            )
        }
        Hairline()
    }
}

@Composable
private fun PanelAction(icon: String) {
    Box(
        Modifier.size(24.dp).clip(RoundedCornerShape(4.dp)).clickable { },
        contentAlignment = Alignment.Center,
    ) {
        Glyph(icon, Excode.muted, 14)
    }
}

private fun respond(command: String): String = when {
    command.startsWith("ls") -> "lyn.json   src   tests   README.md"
    command.startsWith("pwd") -> "/data/data/com.exelyn.excode/files/workspace/excode"
    command.startsWith("cat") -> "// Lyn module"
    command.startsWith("lyn") -> "lyn 0.1.0 \u00B7 aarch64-linux-android \u00B7 region allocator"
    command.startsWith("uname") -> "Linux localhost 6.1 aarch64 Exelyn"
    command == "clear" -> ""
    command.startsWith("exit") -> "session closed"
    else -> "ash: ${command.substringBefore(' ')}: command not found"
}
