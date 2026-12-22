package com.exelyn.excode.ui.explorer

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.exelyn.excode.core.CoreBridge
import com.exelyn.excode.ui.editor.LynFileMark
import com.exelyn.excode.ui.shell.Glyph
import com.exelyn.excode.ui.shell.GlyphKind
import com.exelyn.excode.ui.shell.Hairline
import com.exelyn.excode.ui.shell.Pill
import com.exelyn.excode.ui.theme.Excode
import com.exelyn.excode.ui.theme.ExcodeType

data class Entry(
    val path: String,
    val name: String,
    val dir: Boolean,
    val lang: String,
    val depth: Int,
    val expanded: Boolean = false,
)

private val seed = listOf(
    Entry("src", "src", true, "dir", 0),
    Entry("lyn.json", "lyn.json", false, "json", 0),
    Entry("README.md", "README.md", false, "markdown", 0),
    Entry("tests", "tests", true, "dir", 0),
    Entry(".gitignore", ".gitignore", false, "text", 0),
)

private val children = mapOf(
    "src" to listOf(
        Entry("src/main.lyn", "main.lyn", false, "lyn", 1),
        Entry("src/pty.lyn", "pty.lyn", false, "lyn", 1),
        Entry("src/agent.lyn", "agent.lyn", false, "lyn", 1),
        Entry("src/distro.lyn", "distro.lyn", false, "lyn", 1),
    ),
    "tests" to listOf(Entry("tests/pty_test.lyn", "pty_test.lyn", false, "lyn", 1)),
)

@Composable
fun ExplorerPane(core: CoreBridge, onOpen: (String) -> Unit) {
    var rows by remember { mutableStateOf(seed) }
    var query by remember { mutableStateOf("") }

    fun toggle(entry: Entry) {
        val loaded = children[entry.path].orEmpty()
        val index = rows.indexOf(entry)
        if (index < 0) return
        rows = if (entry.expanded) {
            rows.filterNot { it.path.startsWith(entry.path + "/") }
                .toMutableList()
                .also { it[index] = entry.copy(expanded = false) }
        } else {
            rows.toMutableList().also {
                it[index] = entry.copy(expanded = true)
                it.addAll(index + 1, loaded)
            }
        }
    }

    val visible = if (query.isBlank()) rows else rows.filter { it.name.contains(query, ignoreCase = true) }

    Column(Modifier.fillMaxSize().background(Excode.base)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                "WORKSPACE",
                style = ExcodeType.caption.copy(color = Excode.subtle),
                modifier = Modifier.weight(1f),
            )
            Pill("excode", Excode.muted, Excode.green)
        }
        SearchField(query) { query = it }
        Hairline()
        LazyColumn(Modifier.fillMaxSize()) {
            items(visible, key = { it.path }) { entry ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(38.dp)
                        .clickable {
                            if (entry.dir) toggle(entry) else onOpen(entry.path)
                        }
                        .padding(start = (12 + entry.depth * 14).dp, end = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    when {
                        entry.dir -> Glyph(
                            if (entry.expanded) GlyphKind.Chevron else GlyphKind.Folder,
                            if (entry.expanded) Excode.fg else Excode.muted,
                            15,
                        )
                        entry.lang == "lyn" -> LynFileMark(false)
                        else -> Glyph(GlyphKind.File, Excode.subtle, 14)
                    }
                    Text(
                        entry.name,
                        style = ExcodeType.codeSmall.copy(
                            color = if (entry.dir) Excode.fg else Excode.muted,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (!entry.dir && entry.lang == "lyn") {
                        Text("Lyn", style = ExcodeType.caption.copy(color = Excode.purple.copy(alpha = 0.8f)))
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchField(query: String, onChange: (String) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .height(36.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Excode.hover)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Glyph(GlyphKind.Search, Excode.subtle, 14)
        androidx.compose.foundation.text.BasicTextField(
            value = query,
            onValueChange = onChange,
            singleLine = true,
            textStyle = ExcodeType.caption.copy(color = Excode.fg),
            cursorBrush = androidx.compose.ui.graphics.SolidColor(Excode.purple),
            modifier = Modifier.weight(1f),
            decorationBox = { inner ->
                if (query.isEmpty()) {
                    Text("Filter files", style = ExcodeType.caption.copy(color = Excode.subtle))
                }
                inner()
            },
        )
        if (query.isNotEmpty()) {
            Text(
                "clear",
                style = ExcodeType.caption.copy(color = Excode.subtle),
                modifier = Modifier.clickable { onChange("") },
            )
        }
    }
    Box(Modifier.height(8.dp).fillMaxWidth().background(Color.Transparent))
}
