package com.exelyn.excode.ui.terminal

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.exelyn.excode.core.CoreBridge
import com.exelyn.excode.ui.shell.Hairline
import com.exelyn.excode.ui.shell.KeyToken
import com.exelyn.excode.ui.shell.Pill
import com.exelyn.excode.ui.shell.SpecialKey
import com.exelyn.excode.ui.theme.Excode
import com.exelyn.excode.ui.theme.ExcodeType

private data class Line(val text: String, val kind: Kind) {
    enum class Kind { Prompt, Output, Muted, Error }
}

@Composable
fun ShellPane(core: CoreBridge, onKeySink: ((KeyToken) -> Unit) -> Unit) {
    val lines = remember {
        mutableStateListOf(
            Line("excode-core 0.1.0 \u00B7 userspace aarch64", Line.Kind.Muted),
            Line("ash 1.36 \u00B7 coreutils static", Line.Kind.Muted),
            Line("", Line.Kind.Output),
        )
    }
    var input by remember { mutableStateOf(TextFieldValue("")) }
    val listState = rememberLazyListState()

    fun submit() {
        val command = input.text.trim()
        if (command.isEmpty()) return
        lines += Line("\u276F $command", Line.Kind.Prompt)
        lines += Line(respond(command), if (command.startsWith("exit")) Line.Kind.Muted else Line.Kind.Output)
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
    LaunchedEffect(lines.size) { listState.animateScrollToItem((lines.size - 1).coerceAtLeast(0)) }

    Column(Modifier.fillMaxSize().background(Excode.base)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("EXELYN SHELL", style = ExcodeType.caption.copy(color = Excode.subtle), modifier = Modifier.weight(1f))
            Pill("ash", Excode.green, Excode.green)
            Pill("~", Excode.muted)
        }
        Hairline()
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            itemsIndexed(lines) { _, line ->
                Text(
                    line.text,
                    style = ExcodeType.terminal.copy(
                        color = when (line.kind) {
                            Line.Kind.Prompt -> Excode.purple
                            Line.Kind.Output -> Excode.fg
                            Line.Kind.Muted -> Excode.subtle
                            Line.Kind.Error -> Excode.red
                        },
                    ),
                )
            }
        }
        Hairline()
        Row(
            Modifier.fillMaxWidth().height(44.dp).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("\u276F", style = ExcodeType.terminal.copy(color = Excode.purple))
            BasicTextField(
                value = input,
                onValueChange = { input = it },
                singleLine = true,
                textStyle = ExcodeType.terminal.copy(color = Excode.fg),
                cursorBrush = SolidColor(Excode.purple),
                modifier = Modifier.weight(1f),
            )
            Text(
                "run",
                style = ExcodeType.caption.copy(color = Excode.green),
                modifier = Modifier.clickable { submit() }.padding(6.dp),
            )
        }
    }
}

private fun respond(command: String): String = when {
    command.startsWith("ls") -> "lyn.json   src   tests   README.md"
    command.startsWith("pwd") -> "/data/data/com.exelyn.excode/files/workspace/excode"
    command.startsWith("cat") -> "// Lyn module"
    command.startsWith("lyn") -> "lyn 0.1.0 \u00B7 aarch64-linux-android \u00B7 region allocator"
    command.startsWith("uname") -> "Linux localhost 6.1 aarch64 Exelyn"
    command.startsWith("clear") -> ""
    command.startsWith("exit") -> "session closed"
    else -> "ash: ${command.substringBefore(' ')}: command not found"
}
