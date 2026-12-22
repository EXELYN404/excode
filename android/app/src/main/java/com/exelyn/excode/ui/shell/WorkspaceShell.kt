package com.exelyn.excode.ui.shell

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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.exelyn.excode.core.CoreBridge
import com.exelyn.excode.ui.agent.AgentPane
import com.exelyn.excode.ui.editor.EditorPane
import com.exelyn.excode.ui.explorer.ExplorerPane
import com.exelyn.excode.ui.settings.SettingsState
import com.exelyn.excode.ui.settings.SettingsSurface
import com.exelyn.excode.ui.support.SupportChannel
import com.exelyn.excode.ui.support.openSupport
import com.exelyn.excode.ui.support.rememberSupportChannel
import com.exelyn.excode.ui.terminal.ShellPane
import com.exelyn.excode.ui.theme.Excode
import com.exelyn.excode.ui.theme.ExcodeType
import kotlinx.coroutines.launch

private enum class Workspace(val label: String, val glyph: GlyphKind) {
    Explorer("Explorer", GlyphKind.Folder),
    Editor("Editor", GlyphKind.File),
    Shell("Shell", GlyphKind.Terminal),
    Agent("Agent", GlyphKind.Agent),
}

@Composable
fun WorkspaceShell(core: CoreBridge) {
    val pager = rememberPagerState(pageCount = { Workspace.entries.size })
    val scope = rememberCoroutineScope()
    var settingsOpen by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val settings = remember(context) { SettingsState(context) }
    var keySink by remember { mutableStateOf<(KeyToken) -> Unit>({}) }
    var status by remember { mutableStateOf("ash \u00B7 userspace ready") }
    val support = rememberSupportChannel(core)

    CompositionLocalProvider(LocalKeySink provides { keySink(it) }) {
        Column(
            Modifier
                .fillMaxSize()
                .background(Excode.base)
                .statusBarsPadding(),
        ) {
            Header(
                status = status,
                support = support,
                onSettings = { settingsOpen = true },
            )
            TabRail(
                selected = pager.currentPage,
                onSelect = { index -> scope.launch { pager.animateScrollToPage(index) } },
            )
            HorizontalPager(
                state = pager,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                beyondViewportPageCount = 0,
            ) { page ->
                when (Workspace.entries[page]) {
                    Workspace.Explorer -> ExplorerPane(core = core, onOpen = { path ->
                        status = path.substringAfterLast('/')
                        scope.launch { pager.animateScrollToPage(Workspace.Editor.ordinal) }
                    })
                    Workspace.Editor -> EditorPane(core = core, onKeySink = { keySink = it })
                    Workspace.Shell -> ShellPane(core = core, onKeySink = { keySink = it })
                    Workspace.Agent -> AgentPane(core = core)
                }
            }
            ExtraKeysBar(onKey = { keySink(it) })
        }

        if (settingsOpen) {
            SettingsSurface(store = settings, support = support, onDismiss = { settingsOpen = false })
        }
    }
}

@Composable
private fun Header(status: String, support: SupportChannel?, onSettings: () -> Unit) {
    Column {
        Row(
            Modifier.fillMaxWidth().height(46.dp).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                Modifier
                    .height(20.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(Excode.purple.copy(alpha = 0.16f))
                    .padding(horizontal = 7.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text("EX", style = ExcodeType.caption.copy(color = Excode.purple))
            }
            Column(Modifier.weight(1f)) {
                Text("excode", style = ExcodeType.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(status, style = ExcodeType.caption.copy(color = Excode.subtle), maxLines = 1)
            }
            SupportButton(support)
            Box(
                Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .border(1.dp, Excode.line, RoundedCornerShape(9.dp))
                    .background(Excode.hover)
                    .clickable(onClick = onSettings),
                contentAlignment = Alignment.Center,
            ) { Glyph(GlyphKind.Sliders, Excode.fg, 18) }
        }
        Hairline()
    }
}

@Composable
private fun TabRail(selected: Int, onSelect: (Int) -> Unit) {
    Column {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Workspace.entries.forEachIndexed { index, workspace ->
                val active = index == selected
                Row(
                    Modifier
                        .weight(1f)
                        .height(38.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (active) Excode.active else Color.Transparent)
                        .border(1.dp, if (active) Excode.line else Color.Transparent, RoundedCornerShape(9.dp))
                        .clickable { onSelect(index) },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Glyph(workspace.glyph, if (active) Excode.fg else Excode.subtle, 15)
                    Text(
                        workspace.label,
                        style = ExcodeType.caption.copy(color = if (active) Excode.fg else Excode.subtle),
                        modifier = Modifier.padding(start = 6.dp),
                        maxLines = 1,
                    )
                }
            }
        }
        Hairline()
    }
}

/** Monochrome support entry point, present on every surface of the shell. */
@Composable
fun SupportButton(channel: SupportChannel?, compact: Boolean = false) {
    val context = LocalContext.current
    val enabled = channel != null
    val tint = if (enabled) Excode.fg else Excode.subtle

    Row(
        Modifier
            .height(30.dp)
            .clip(RoundedCornerShape(8.dp))
            .border(1.dp, if (enabled) Excode.line else Excode.lineSoft, RoundedCornerShape(8.dp))
            .background(if (enabled) Excode.hover else Color.Transparent)
            .clickable(enabled = enabled) {
                channel?.let { openSupport(context, it.url) }
            }
            .padding(horizontal = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Glyph(GlyphKind.Heart, tint, 14)
        if (!compact) {
            Text("Support", style = ExcodeType.caption.copy(color = tint), maxLines = 1)
        }
    }
}
