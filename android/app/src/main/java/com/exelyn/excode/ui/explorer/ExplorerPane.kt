package com.exelyn.excode.ui.explorer

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.exelyn.excode.core.CoreBridge
import com.exelyn.excode.ui.shell.Hairline
import com.exelyn.excode.ui.ux.Glyph
import com.exelyn.excode.ui.theme.Excode
import com.exelyn.excode.ui.theme.ExcodeMetrics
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
    Entry("core", "core", true, "dir", 0),
    Entry("README.md", "README.md", false, "markdown", 0),
)

private val children = mapOf(
    "core" to listOf(
        Entry("core/lyn", "lyn", true, "dir", 1),
        Entry("core/lyn/lyn.json", "lyn.json", false, "json", 1),
    ),
    "core/lyn" to listOf(
        Entry("core/lyn/src", "src", true, "dir", 2),
        Entry("core/lyn/lyn.json", "lyn.json", false, "json", 2),
    ),
    "core/lyn/src" to listOf(
        Entry("core/lyn/src/main.lyn", "main.lyn", false, "lyn", 3),
        Entry("core/lyn/src/sandbox.lyn", "sandbox.lyn", false, "lyn", 3),
        Entry("core/lyn/src/agent.lyn", "agent.lyn", false, "lyn", 3),
    ),
)

@Composable
fun ExplorerPane(core: CoreBridge, onOpen: (String) -> Unit) {
    var rows by remember { mutableStateOf(seed) }

    fun toggle(entry: Entry) {
        val index = rows.indexOf(entry)
        if (index < 0) return
        rows = if (entry.expanded) {
            rows.filterNot { it.path.startsWith(entry.path + "/") }
                .toMutableList()
                .also { it[index] = entry.copy(expanded = false) }
        } else {
            rows.toMutableList().also {
                it[index] = entry.copy(expanded = true)
                it.addAll(index + 1, children[entry.path].orEmpty())
            }
        }
    }

    Column(Modifier.fillMaxSize().background(Excode.base)) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(ExcodeMetrics.panelHead + 6.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Glyph("files", Excode.subtle, 14)
            Text(
                "WORKSPACE",
                style = ExcodeType.panelTitle.copy(color = Excode.muted),
            )
            Spacer(Modifier.weight(1f))
            HeaderAction("plus")
            HeaderAction("rotate")
        }
        Hairline()

        LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(top = 4.dp, bottom = 12.dp)) {
            items(rows, key = { it.path }) { entry ->
                TreeRow(entry = entry, onOpen = onOpen, onToggle = { toggle(entry) })
            }
        }
    }
}

@Composable
private fun HeaderAction(icon: String) {
    Box(
        Modifier.size(24.dp).clickable { },
        contentAlignment = Alignment.Center,
    ) {
        Glyph(icon, Excode.muted, 14)
    }
}

@Composable
private fun TreeRow(entry: Entry, onOpen: (String) -> Unit, onToggle: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(24.dp)
            .clickable { if (entry.dir) onToggle() else onOpen(entry.path) }
            .padding(start = (entry.depth * 12 + 6).dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(Modifier.width(14.dp), contentAlignment = Alignment.Center) {
            if (entry.dir) {
                Glyph(if (entry.expanded) "chevron-down" else "chevron-right", Excode.muted, 12)
            }
        }
        FileTypeIcon(
            name = entry.name,
            dir = entry.dir,
            expanded = entry.expanded,
            modifier = Modifier.size(14.dp),
        )
        Text(
            entry.name,
            style = ExcodeType.body.copy(fontSize = 13.sp, lineHeight = 16.sp)
                .copy(color = if (entry.name.startsWith(".")) Excode.subtle else Excode.fg),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
