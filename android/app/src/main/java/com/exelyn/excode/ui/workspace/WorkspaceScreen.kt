package com.exelyn.excode.ui.workspace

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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.exelyn.excode.ui.app.ExcodeState
import com.exelyn.excode.ui.app.Pane
import com.exelyn.excode.ui.editor.EditorPane
import com.exelyn.excode.ui.explorer.ExplorerPane
import com.exelyn.excode.ui.agent.AgentPane
import com.exelyn.excode.ui.home.HomePane
import com.exelyn.excode.ui.settings.SettingsState
import com.exelyn.excode.ui.settings.SettingsSurface
import com.exelyn.excode.ui.app.SheetId
import com.exelyn.excode.ui.sheets.AgentConfigSheet
import com.exelyn.excode.ui.sheets.AgentSetupSheet
import com.exelyn.excode.ui.sheets.AgentSheet
import com.exelyn.excode.ui.sheets.FolderSheet
import com.exelyn.excode.ui.sheets.GithubSheet
import com.exelyn.excode.ui.sheets.ModelSheet
import com.exelyn.excode.ui.sheets.NewFileSheet
import com.exelyn.excode.ui.sheets.RepoSheet
import com.exelyn.excode.ui.sheets.RunSheet
import com.exelyn.excode.ui.shell.SessionDrawer
import com.exelyn.excode.ui.shell.ExtraKeysBar
import com.exelyn.excode.ui.shell.KeyToken
import com.exelyn.excode.ui.terminal.ShellPane
import com.exelyn.excode.ui.support.SupportChannel
import com.exelyn.excode.ui.support.rememberSupportChannel
import com.exelyn.excode.ui.theme.Excode
import com.exelyn.excode.ui.theme.ExcodeMetrics
import com.exelyn.excode.ui.theme.ExcodeType
import com.exelyn.excode.ui.ux.Glyph
import com.exelyn.excode.ui.ux.Hairline
import com.exelyn.excode.ui.env.exImage
import com.exelyn.excode.ui.env.LocalEnv
import com.exelyn.excode.ui.env.LocalKeyboardVisible

/** Shell chrome: title bar, panes, extra keys, status bar and overlays. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WorkspaceScreen(state: ExcodeState) {
    val env = LocalEnv.current
    var keySink by remember { mutableStateOf<(KeyToken) -> Unit>({}) }
    val pager = rememberPagerState(initialPage = state.pane.ordinal) { Pane.entries.size }
    val support = rememberSupportChannel(env)
    val settings = remember { SettingsState(env.settings) }

    LaunchedEffect(state.pane) {
        if (pager.currentPage != state.pane.ordinal) pager.animateScrollToPage(state.pane.ordinal)
    }
    LaunchedEffect(pager.currentPage) { state.pane = Pane.entries[pager.currentPage] }

    Box(Modifier.fillMaxSize().background(Excode.base)) {
        Column(Modifier.fillMaxSize()) {
            TitleBar(state = state, support = support, onPane = { state.pane = it })
            HorizontalPager(
                state = pager,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                beyondViewportPageCount = 0,
            ) { page ->
                when (Pane.entries[page]) {
                    Pane.Home -> HomePane(state)
                    Pane.Explorer -> ExplorerPane(onOpen = { state.pane = Pane.Editor })
                    Pane.Editor -> EditorPane(onKeySink = { keySink = it }, completionsPinned = state.completions)
                    Pane.Shell -> ShellPane(onKeySink = { keySink = it })
                    Pane.Agent -> AgentPane()
                }
            }
            if (LocalKeyboardVisible.current) ExtraKeysBar(onKey = { keySink(it) })
            StatusBar(state)
        }

        state.toast?.let { text ->
            LaunchedEffect(text) {
                kotlinx.coroutines.delay(2200)
                if (state.toast == text) state.toast = null
            }
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                Text(
                    text,
                    style = ExcodeType.caption.copy(fontSize = 11.5.sp),
                    color = Color(0xFFE6E6E6),
                    modifier = Modifier
                        .padding(bottom = 58.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xF2161616))
                        .border(1.dp, Color(0xFF2A2A2A), RoundedCornerShape(8.dp))
                        .padding(horizontal = 11.dp, vertical = 7.dp),
                )
            }
        }

        if (state.settings) {
            SettingsSurface(
                store = settings,
                support = support,
                onDismiss = { state.settings = false },
                initialPage = state.settingsTarget,
                agentName = state.agent.name,
                onSwitchAgent = {
                    state.settings = false
                    state.agentSheet = true
                },
            )
        }
        if (state.agentSheet) AgentSheet(state)
        if (state.runSheet) RunSheet(state)
        if (state.drawer) SessionDrawer(state)
        when (state.sheet) {
            SheetId.Github -> GithubSheet(state)
            SheetId.Repo -> RepoSheet(state)
            SheetId.Model -> ModelSheet(state)
            SheetId.Folder -> FolderSheet(state)
            SheetId.AgentConfig -> AgentConfigSheet(state)
            SheetId.AgentSetup -> AgentSetupSheet(state)
            SheetId.NewFile -> NewFileSheet(state)
            null -> Unit
        }
    }
}

@Composable
private fun TitleBar(state: ExcodeState, support: SupportChannel?, onPane: (Pane) -> Unit) {
    Column {
        Row(
            Modifier
                .fillMaxWidth()
                .height(ExcodeMetrics.titleBar)
                .background(Excode.base)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            TitleIcon("sidebar", active = state.pane == Pane.Explorer) { onPane(Pane.Explorer) }
            if (state.pane == Pane.Home) {
                TitleIcon("history") { state.drawer = true }
            }
            Image(
                painter = exImage("excode_app_icon"),
                contentDescription = "Excode",
                modifier = Modifier.size(16.dp),
            )
            Text(
                "Excode",
                style = ExcodeType.action.copy(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                color = Excode.fg,
            )
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                val cards = listOf(
                    Triple("folder", state.folder, Pane.Explorer),
                    Triple("terminal", state.shellStatus, Pane.Shell),
                    Triple(
                        "cpu",
                        if (state.agent.name == "No agent connected") "no agent configured" else "${state.agent.name} · configured",
                        Pane.Home,
                    ),
                )
                val card = cards[state.island % cards.size]
                Row(
                    Modifier
                        .height(ExcodeMetrics.island)
                        .widthIn(max = 168.dp)
                        .clip(RoundedCornerShape(percent = 50))
                        .background(Excode.islandBg)
                        .border(1.dp, Excode.islandLine, RoundedCornerShape(percent = 50))
                        .clickable { state.island = (state.island + 1) % cards.size }
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Glyph(card.first, Excode.subtle, 10)
                    Text(
                        card.second,
                        style = ExcodeType.monoText.copy(fontSize = 10.sp, letterSpacing = 0.3.sp),
                        color = Excode.fg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(1.dp)) {
                        IslandStep("chevron-left") {
                            state.island = (state.island - 1 + cards.size) % cards.size
                        }
                        IslandStep("chevron-right") {
                            state.island = (state.island + 1) % cards.size
                        }
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    Modifier
                        .height(26.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .border(1.dp, Excode.line, RoundedCornerShape(8.dp))
                        .clickable(enabled = support != null) { }
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Glyph("heart", Excode.muted, 12)
                    Text("Support", style = ExcodeType.caption.copy(fontSize = 10.5.sp), color = Excode.muted)
                }
                TitleIcon("home") { state.pane = Pane.Home }
                Box(Modifier.padding(horizontal = 2.dp).size(width = 1.dp, height = 18.dp).background(Excode.line))
                Pane.entries.forEach { pane ->
                    TitleIcon(pane.icon, active = state.pane == pane) { onPane(pane) }
                }
            }
        }
        Hairline()
    }
}

@Composable
private fun IslandStep(icon: String, onClick: () -> Unit) {
    Box(
        Modifier.size(14.dp).clip(RoundedCornerShape(3.dp)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Glyph(icon, Excode.subtle, 9) }
}

@Composable
private fun TitleIcon(icon: String, active: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier
            .size(ExcodeMetrics.titleButton)
            .clip(RoundedCornerShape(4.dp))
            .background(if (active) Color(0x1AFFFFFF) else Color.Transparent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Glyph(icon, if (active) Excode.fg else Excode.subtle, 15) }
}

@Composable
private fun StatusBar(state: ExcodeState) {
    Column {
        Hairline()
        Row(
            Modifier
                .fillMaxWidth()
                .height(ExcodeMetrics.statusBar)
                .background(Excode.base)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusItem("branch", state.branch)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusItem(null, state.language)
                StatusItem(null, state.cursor)
                StatusItem(null, "UTF-8")
                Box(
                    Modifier.size(24.dp).clip(RoundedCornerShape(2.dp)).clickable { state.settingsTarget = null; state.settings = true },
                    contentAlignment = Alignment.Center,
                ) { Glyph("settings", Excode.subtle, 13) }
            }
        }
    }
}

@Composable
private fun StatusItem(icon: String?, text: String) {
    Row(
        Modifier.height(21.dp).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (icon != null) Glyph(icon, Excode.subtle, 11)
        Text(text, style = ExcodeType.statusBar, color = Excode.subtle, maxLines = 1)
    }
}
