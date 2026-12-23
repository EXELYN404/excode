package com.exelyn.excode.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.exelyn.excode.ui.agent.AgentMark
import com.exelyn.excode.ui.agent.presets
import com.exelyn.excode.ui.app.ExcodeState
import com.exelyn.excode.ui.shell.Glyph
import com.exelyn.excode.ui.shell.GlyphKind
import com.exelyn.excode.ui.shell.Hairline
import com.exelyn.excode.ui.shell.Pill
import com.exelyn.excode.ui.support.SupportChannel
import com.exelyn.excode.ui.support.openSupport
import com.exelyn.excode.ui.theme.Excode
import com.exelyn.excode.ui.theme.ExcodeShape
import com.exelyn.excode.ui.theme.ExcodeType
import com.exelyn.excode.ui.env.Prefs
import com.exelyn.excode.ui.env.LocalEnv

/** Persisted preference surface. Values survive process death; no engine call is needed. */
class SettingsState(private val prefs: Prefs) {

    val flags = mutableStateMapOf<String, Boolean>().apply {
        flagDefaults.forEach { (key, fallback) -> put(key, prefs.bool(key, fallback)) }
    }
    val numbers = mutableStateMapOf<String, Int>().apply {
        numberDefaults.forEach { (key, fallback) -> put(key, prefs.number(key, fallback)) }
    }
    val installed = mutableStateMapOf<String, Boolean>().apply {
        packageDefaults.forEach { (key, fallback) -> put(key, prefs.bool("pkg.$key", fallback)) }
    }

    fun flag(key: String): Boolean = flags[key] ?: flagDefaults[key] ?: false

    fun toggle(key: String) {
        val next = !flag(key)
        flags[key] = next
        prefs.setBool(key, next)
    }

    fun number(key: String): Int = numbers[key] ?: numberDefaults[key] ?: 0

    fun setNumber(key: String, value: Int) {
        numbers[key] = value
        prefs.setNumber(key, value)
    }

    fun isInstalled(key: String): Boolean = installed[key] ?: packageDefaults[key] ?: false

    fun install(key: String) {
        installed[key] = true
        prefs.setBool("pkg.$key", true)
    }

    private companion object {
        val flagDefaults = mapOf(
            "restore" to true,
            "reopen" to true,
            "confirmDelete" to true,
            "lineNumbers" to true,
            "completions" to true,
            "brackets" to true,
            "wordWrap" to false,
            "formatOnSave" to false,
            "extraKeys" to true,
            "approvals" to true,
            "streaming" to true,
        )
        val numberDefaults = mapOf(
            "autosave" to 2,
            "channel" to 0,
            "theme" to 1,
            "density" to 0,
            "uiScale" to 100,
            "editorSize" to 13,
            "lineHeight" to 1,
            "ghostDelay" to 300,
            "tabSize" to 1,
            "shell" to 0,
            "shellSize" to 12,
            "scrollback" to 1,
            "cursor" to 0,
            "timeout" to 120,
            "promptTab" to 0,
        )
        val packageDefaults = mapOf(
            "ash" to true,
            "coreutils-static" to true,
            "busybox-extras" to true,
            "lyn" to true,
            "lyn-lsp" to false,
            "git" to false,
            "ripgrep" to false,
            "fd" to false,
        )
    }
}

private data class Pkg(val key: String, val version: String, val group: String, val size: String)

private val catalogue = listOf(
    Pkg("ash", "1.36", "runtime", "112 KB"),
    Pkg("coreutils-static", "9.5", "runtime", "1.4 MB"),
    Pkg("busybox-extras", "1.37", "runtime", "620 KB"),
    Pkg("lyn", "1.3.0", "toolchain", "9.2 MB"),
    Pkg("lyn-lsp", "1.3.0", "toolchain", "3.1 MB"),
    Pkg("git", "2.47", "util", "6.8 MB"),
    Pkg("ripgrep", "14.1", "util", "1.2 MB"),
    Pkg("fd", "10.2", "util", "890 KB"),
)

private val prompts = linkedMapOf(
    "Agent" to "You are the coding agent inside Excode. Work only inside the open workspace, prefer Lyn for new modules, and show a diff before writing.",
    "Ask" to "Answer questions about the open workspace. Quote the file and line you are reasoning about, and keep answers short.",
    "Plan" to "Draft an implementation plan with ordered steps, the files each step touches, and the checks that prove the step is done.",
)

private val shellSnippet = """
    __excode_prompt() {
        local code=${'$'}?
        printf '\033]133;D;%s\007' "${'$'}code"
        printf '\033]7;file://%s%s\007' "${'$'}HOSTNAME" "${'$'}PWD"
    }
    PROMPT_COMMAND="__excode_prompt${'$'}{PROMPT_COMMAND:+;${'$'}PROMPT_COMMAND}"
""".trimIndent()

private val snippets = listOf(
    "fn" to "fn name(args: Type) -> Type {\n    return value\n}",
    "mod" to "mod name\n\npub fn init() -> void {\n}",
    "struct" to "pub struct Name {\n    field: Type,\n}",
    "match" to "match value {\n    Pattern => handle(value),\n    _ => fallback(),\n}",
    "test" to "test \"name\" {\n    assert(actual == expected)\n}",
)

enum class SettingsPage(val title: String, val summary: String, val glyph: GlyphKind) {
    Display("Display", "Scale, type, rhythm", GlyphKind.Eye),
    Editor("Editor", "Lyn language and behaviour", GlyphKind.Code),
    Shell("Exelyn Shell", "Terminal and extra keys", GlyphKind.Terminal),
    Agent("Agent", "Transport, model, attachments", GlyphKind.Comment),
    Toolchain("Toolchain", "Userspace, compiler, packages", GlyphKind.Package),
    About("About", "Version, engine, support", GlyphKind.Sliders),
}

private val PREFERENCE_PAGES = listOf(
    SettingsPage.Display, SettingsPage.Editor, SettingsPage.Shell, SettingsPage.Agent,
)

private val SYSTEM_PAGES = listOf(SettingsPage.Toolchain, SettingsPage.About)

@Composable
fun SettingsSurface(
    store: SettingsState,
    support: SupportChannel?,
    onDismiss: () -> Unit,
    initialPage: SettingsPage? = null,
    agentName: String = "Exelyn Agent",
    onSwitchAgent: () -> Unit = {},
    onResetOnboarding: () -> Unit = {},
) {
    var page by remember { mutableStateOf(initialPage) }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val cap = maxHeight * 0.92f
        val interaction = remember { MutableInteractionSource() }
        Box(
            Modifier
                .fillMaxSize()
                .background(Excode.scrim)
                .clickable(interactionSource = interaction, indication = null, onClick = onDismiss),
        )
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .heightIn(max = cap)
                .clip(ExcodeShape.sheet)
                .background(Excode.base)
                .border(1.dp, Color(0xFF252525), ExcodeShape.sheet),
        ) {
            SettingsHeader(page = page, onBack = { page = null }, onClose = onDismiss)
            Hairline()
            when (page) {
                null -> SettingsIndex(
                    support = support,
                    onOpen = { page = it },
                )
                SettingsPage.Display -> DisplayPage(store)
                SettingsPage.Editor -> EditorPage(store)
                SettingsPage.Shell -> ShellPage(store)
                SettingsPage.Agent -> AgentPage(agentName, onSwitchAgent)
                SettingsPage.Toolchain -> ToolchainPage(store)
                SettingsPage.About -> AboutPage(support, onResetOnboarding)
            }
        }
    }
}

@Composable
private fun SettingsHeader(page: SettingsPage?, onBack: () -> Unit, onClose: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (page != null) {
            Box(
                Modifier
                    .size(34.dp)
                    .clip(ExcodeShape.sm)
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center,
            ) { Glyph(GlyphKind.ArrowLeft, Excode.muted, 17) }
        }
        Column(Modifier.weight(1f)) {
            Text(
                page?.title ?: "Settings",
                style = ExcodeType.title.copy(color = Excode.fg),
                maxLines = 1,
            )
            Text(
                page?.summary ?: "Excode ${LocalEnv.current.version} \u00B7 local workspace \u00B7 Lyn 1.3.0",
                style = ExcodeType.caption.copy(color = Excode.subtle),
                maxLines = 1,
            )
        }
        Box(
            Modifier
                .size(38.dp)
                .clip(ExcodeShape.sm)
                .border(1.dp, Excode.line, ExcodeShape.sm)
                .clickable(onClick = onClose),
            contentAlignment = Alignment.Center,
        ) { Glyph(GlyphKind.Close, Excode.muted, 16) }
    }
}

@Composable
private fun SettingsIndex(support: SupportChannel?, onOpen: (SettingsPage) -> Unit) {
    SettingsList {
        item { GroupLabel("PREFERENCES") }
        PREFERENCE_PAGES.forEach { page ->
            item(key = page.name) { LinkRow(page.glyph, page.title, page.summary, onOpen = { onOpen(page) }) }
        }
        item { GroupLabel("SYSTEM") }
        SYSTEM_PAGES.forEach { page ->
            item(key = page.name) { LinkRow(page.glyph, page.title, page.summary, onOpen = { onOpen(page) }) }
        }
        item { SupportCard(support) }
    }
}

@Composable
private fun DisplayPage(store: SettingsState) {
    SettingsList {
        item { GroupLabel("SURFACE") }
        item {
            StepperRow(
                label = "Interface scale",
                desc = "Scales text and controls together.",
                value = "${store.number("uiScale")}%",
            ) { delta -> store.setNumber("uiScale", (store.number("uiScale") + delta * 5).coerceIn(85, 115)) }
        }
        item {
            StepperRow(
                label = "Code size",
                desc = "Monospace size in the editor.",
                value = "${store.number("editorSize")} px",
            ) { delta -> store.setNumber("editorSize", (store.number("editorSize") + delta).coerceIn(11, 20)) }
        }
        item {
            SegmentRow(
                label = "Line height",
                desc = "Vertical rhythm of code lines.",
                options = listOf("1.4", "1.6", "1.8"),
                selected = store.number("lineHeight"),
            ) { store.setNumber("lineHeight", it) }
        }
        item { GroupLabel("CODE") }
        item {
            ToggleRow("Line numbers", "Show the gutter with absolute line numbers.", store.flag("lineNumbers")) {
                store.toggle("lineNumbers")
            }
        }
        item {
            ToggleRow("Word wrap", "Wrap long lines at the viewport edge.", store.flag("wordWrap")) {
                store.toggle("wordWrap")
            }
        }
    }
}

@Composable
private fun EditorPage(store: SettingsState) {
    SettingsList {
        item { GroupLabel("LYN") }
        item {
            Note(
                ".lyn files and lyn.json manifests get the Lyn file mark, syntax classes, " +
                    "snippets and inline completion.",
            )
        }
        item {
            ToggleRow(
                "Inline completions",
                "Ghost text while you type. Tab accepts, Esc dismisses.",
                store.flag("completions"),
            ) { store.toggle("completions") }
        }
        item {
            SegmentRow(
                label = "Tab size",
                desc = "Indent width for Tab and auto-indent.",
                options = listOf("2", "4", "8"),
                selected = store.number("tabSize"),
            ) { store.setNumber("tabSize", it) }
        }
        item { GroupLabel("BEHAVIOUR") }
        item {
            ToggleRow("Auto-close brackets", "Pair (), [], {} and quotes as you type.", store.flag("brackets")) {
                store.toggle("brackets")
            }
        }
        item { Note("Snippets are live in the editor: type fn, mod, struct, match or test and press Tab.") }
    }
}

@Composable
private fun ShellPage(store: SettingsState) {
    SettingsList {
        item { GroupLabel("SESSION") }
        item {
            StepperRow(
                label = "Terminal size",
                desc = "Monospace size in the shell pane.",
                value = "${store.number("shellSize")} px",
            ) { delta -> store.setNumber("shellSize", (store.number("shellSize") + delta).coerceIn(10, 18)) }
        }
        item {
            Note(
                "The shell runs inside the Exelyn userspace beside the workspace, so paths and " +
                    "permissions match the editor.",
            )
        }
        item { GroupLabel("INPUT") }
        item {
            ToggleRow(
                "Extra keys bar",
                "Tab, Ctrl, Esc, arrows and code symbols above the keyboard.",
                store.flag("extraKeys"),
            ) { store.toggle("extraKeys") }
        }
    }
}

@Composable
private fun AgentPage(agentName: String, onSwitchAgent: () -> Unit) {
    SettingsList {
        item { GroupLabel("CONNECTION") }
        item { ValueRow("Active agent", "ACP \u00B7 running on this device", agentName) }
        item { LinkRow(GlyphKind.Chip, "Switch agent", "ACP registry or a custom transport", onOpen = onSwitchAgent) }
        item { GroupLabel("PROMPT CONTENT") }
        item { ValueRow("Images", "Sent to the agent as binary content.", "accepted") }
        item { ValueRow("Text files", "Referenced by path so the agent reads them with its tools.", "accepted") }
        item {
            Note(
                "Excode reads these capabilities from the agent at connect time, so the attach " +
                    "button reflects what the running agent accepts.",
            )
        }
    }
}

@Composable
private fun ToolchainPage(store: SettingsState) {
    var reading by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        delay(500)
        reading = false
    }
    SettingsList {
        item { GroupLabel("USERSPACE") }
        if (reading) {
            item {
                Text(
                    "Reading the userspace image on this device.",
                    style = ExcodeType.caption.copy(color = Excode.subtle),
                    modifier = Modifier.padding(vertical = 4.dp),
                )
            }
        }
        item {
            ValueRow(
                "Userspace root",
                "Where Exelyn userspace is mounted",
                LocalEnv.current.root,
            )
        }
        item { ValueRow("Login shell", "The shell a terminal starts with", "ash") }
        catalogue.filter { it.group == "runtime" }.forEach { pkg ->
            item(key = "userspace-${pkg.key}") {
                PackageRow(pkg.key, "${pkg.version} \u00B7 ${pkg.size}", store.isInstalled(pkg.key)) {
                    store.install(pkg.key)
                }
            }
        }
        item { GroupLabel("LYN TOOLCHAIN") }
        item { PackageRow("Lyn engine", "1.3.0 \u00B7 ahead-of-time compilation", true) {} }
        item { PackageRow("Lyn compiler", "lync \u00B7 on PATH", true) {} }
        item {
            Note(
                "The release carries the compiler inside the userspace image. A host build only " +
                    "reports what its PATH exposes.",
            )
        }
        item { GroupLabel("PACKAGES") }
        catalogue.filter { it.group != "runtime" }.forEach { pkg ->
            item(key = "pkg-${pkg.key}") {
                PackageRow(pkg.key, "${pkg.version} \u00B7 ${pkg.size}", store.isInstalled(pkg.key)) {
                    store.install(pkg.key)
                }
            }
        }
        item { LinkRow(GlyphKind.Rotate, "Rescan", "Re-read the userspace and compiler") {} }
        item {
            Note(
                "Package actions run against the userspace image that ships with the release, so " +
                    "versions and paths here are the ones the shell uses.",
            )
        }
    }
}

@Composable
private fun AboutPage(support: SupportChannel?, onResetOnboarding: () -> Unit) {
    SettingsList {
        item { GroupLabel("EXCODE") }
        item {
            ValueRow("Version", "Excode for Android \u00B7 com.exelyn.excode", LocalEnv.current.version)
        }
        item { ValueRow("Lyn engine", "Ahead-of-time compilation, explicit allocation", "1.3.0") }
        item { ValueRow("Backend", "Runs on the device, no hosted service", "local") }
        item { GroupLabel("RESOURCES") }
        item { LinkRow(GlyphKind.Globe, "Documentation", "docs/lyn-language.md") {} }
        item { LinkRow(GlyphKind.Globe, "Source", "github.com/EXELYN404/excode") {} }
        item { GroupLabel("WORKSPACE") }
        item {
            LinkRow(GlyphKind.Rotate, "Reset onboarding", "Show the first-run screens again", onOpen = onResetOnboarding)
        }
        item { GroupLabel("SUPPORT") }
        item { SupportCard(support) }
    }
}

@Composable
private fun SettingsList(content: LazyListScope.() -> Unit) {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        content = content,
    )
}

@Composable
private fun GroupLabel(text: String) {
    Text(
        text,
        style = ExcodeType.caption.copy(color = Excode.subtle),
        modifier = Modifier.padding(top = 10.dp, start = 2.dp, bottom = 2.dp),
    )
}

@Composable
private fun Note(text: String) {
    Text(
        text,
        style = ExcodeType.caption.copy(color = Excode.subtle),
        modifier = Modifier.padding(horizontal = 2.dp, vertical = 4.dp),
    )
}

@Composable
private fun RowShell(content: @Composable () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .clip(ExcodeShape.md)
            .border(1.dp, Excode.lineSoft, ExcodeShape.md)
            .background(Excode.editor)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) { content() }
}

@Composable
private fun ToggleRow(label: String, desc: String, checked: Boolean, onToggle: () -> Unit) {
    RowShell {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                Text(label, style = ExcodeType.label.copy(color = Excode.fg))
                Text(desc, style = ExcodeType.caption.copy(color = Excode.subtle))
            }
            Switch(checked = checked, onToggle = onToggle)
        }
    }
}

@Composable
private fun Switch(checked: Boolean, onToggle: () -> Unit) {
    Row(
        Modifier
            .size(width = 44.dp, height = 26.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(if (checked) Excode.fg else Excode.raised)
            .border(1.dp, if (checked) Excode.fg else Excode.line, RoundedCornerShape(13.dp))
            .clickable(onClick = onToggle)
            .padding(3.dp),
        horizontalArrangement = if (checked) Arrangement.End else Arrangement.Start,
    ) {
        Box(
            Modifier
                .size(18.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(if (checked) Excode.base else Excode.subtle),
        )
    }
}

@Composable
private fun SegmentRow(
    label: String,
    desc: String,
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
) {
    RowShell {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(label, style = ExcodeType.label.copy(color = Excode.fg))
            Text(desc, style = ExcodeType.caption.copy(color = Excode.subtle))
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .border(1.dp, Excode.line, RoundedCornerShape(8.dp)),
            ) {
                options.forEachIndexed { index, option ->
                    val active = index == selected
                    Box(
                        Modifier
                            .weight(1f)
                            .height(36.dp)
                            .background(if (active) Excode.fg else Color.Transparent)
                            .clickable { onSelect(index) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            option,
                            style = ExcodeType.caption.copy(color = if (active) Excode.base else Excode.muted),
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StepperRow(label: String, desc: String, value: String, onStep: (Int) -> Unit) {
    RowShell {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                Text(label, style = ExcodeType.label.copy(color = Excode.fg))
                Text(desc, style = ExcodeType.caption.copy(color = Excode.subtle))
            }
            Row(
                Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .border(1.dp, Excode.line, RoundedCornerShape(8.dp)),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StepButton("\u2212") { onStep(-1) }
                Text(
                    value,
                    style = ExcodeType.codeSmall.copy(color = Excode.fg),
                    modifier = Modifier.padding(horizontal = 10.dp),
                )
                StepButton("+") { onStep(1) }
            }
        }
    }
}

@Composable
private fun StepButton(symbol: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(34.dp)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(symbol, style = ExcodeType.label.copy(color = Excode.muted))
    }
}

@Composable
private fun ValueRow(label: String, desc: String, value: String) {
    RowShell {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.weight(1f)) {
                Text(label, style = ExcodeType.label.copy(color = Excode.fg))
                Text(desc, style = ExcodeType.caption.copy(color = Excode.subtle))
            }
            Pill(value)
        }
    }
}

@Composable
private fun LinkRow(
    glyph: GlyphKind,
    label: String,
    desc: String,
    trailing: String? = null,
    onOpen: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(ExcodeShape.md)
            .border(1.dp, Excode.lineSoft, ExcodeShape.md)
            .background(Excode.editor)
            .clickable(onClick = onOpen)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Excode.raised)
                .border(1.dp, Excode.line, RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center,
        ) { Glyph(glyph, Excode.muted, 16) }
        Column(Modifier.weight(1f)) {
            Text(label, style = ExcodeType.label.copy(color = Excode.fg))
            Text(desc, style = ExcodeType.caption.copy(color = Excode.subtle))
        }
        if (trailing != null) Pill(trailing)
        Glyph(GlyphKind.Chevron, Excode.subtle, 14)
    }
}

@Composable
private fun ProviderRow(name: String, hint: String, needsKey: Boolean, mark: String? = null) {
    var added by remember(name) { mutableStateOf(false) }

    Row(
        Modifier
            .fillMaxWidth()
            .clip(ExcodeShape.md)
            .border(1.dp, Excode.lineSoft, ExcodeShape.md)
            .background(Excode.editor)
            .clickable(enabled = needsKey) { added = true }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        AgentMark(mark, name, 18)
        Column(Modifier.weight(1f)) {
            Text(name, style = ExcodeType.label.copy(color = Excode.fg))
            Text(hint, style = ExcodeType.caption.copy(color = Excode.subtle))
        }
        val state = if (!needsKey) "Local" else if (added) "Key set" else "Add key"
        Box(
            Modifier
                .height(28.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(if (added) Excode.fg else Color.Transparent)
                .border(1.dp, if (added) Excode.fg else Excode.line, RoundedCornerShape(7.dp))
                .padding(horizontal = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                state,
                style = ExcodeType.caption.copy(color = if (added) Excode.base else Excode.muted),
            )
        }
    }
}

@Composable
private fun PackageRow(name: String, meta: String, installed: Boolean, onInstall: () -> Unit) {
    var installing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    Row(
        Modifier
            .fillMaxWidth()
            .clip(ExcodeShape.md)
            .border(1.dp, Excode.lineSoft, ExcodeShape.md)
            .background(Excode.editor)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(name, style = ExcodeType.codeSmall.copy(color = Excode.fg))
            Text(meta, style = ExcodeType.caption.copy(color = Excode.subtle))
        }
        Box(
            Modifier
                .height(30.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(if (installed) Excode.hover else Excode.green.copy(alpha = 0.16f))
                .border(
                    1.dp,
                    if (installed) Color.Transparent else Excode.green.copy(alpha = 0.4f),
                    RoundedCornerShape(7.dp),
                )
                .clickable(enabled = !installed && !installing) {
                    installing = true
                    onInstall()
                    scope.launch {
                        delay(900)
                        installing = false
                    }
                }
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                when {
                    installed -> "Installed"
                    installing -> "Installing…"
                    else -> "Install"
                },
                style = ExcodeType.caption.copy(color = if (installed) Excode.subtle else Excode.green),
            )
        }
    }
}

@Composable
private fun PromptBox(text: String, active: Boolean) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(ExcodeShape.md)
            .border(1.dp, if (active) Excode.line else Excode.lineSoft, ExcodeShape.md)
            .background(Excode.editor)
            .padding(12.dp),
    ) {
        Text(text, style = ExcodeType.caption.copy(color = Excode.muted))
    }
}

@Composable
private fun CodeBlock(label: String, code: String) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(ExcodeShape.md)
            .border(1.dp, Excode.lineSoft, ExcodeShape.md)
            .background(Color(0xFF080808)),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(label, style = ExcodeType.caption.copy(color = Excode.subtle))
            Text("Copy", style = ExcodeType.caption.copy(color = Excode.muted))
        }
        Hairline(Excode.lineSoft)
        Text(
            code,
            style = ExcodeType.codeSmall.copy(color = Excode.fg),
            modifier = Modifier.padding(12.dp),
        )
    }
}

@Composable
private fun SupportCard(channel: SupportChannel?) {
    val openUrl = LocalEnv.current::openUrl

    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, Excode.line, RoundedCornerShape(12.dp))
            .background(Excode.raised)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Glyph(GlyphKind.Heart, Excode.fg, 16)
            Text(
                channel?.label ?: "Support Exelyn Research",
                style = ExcodeType.title.copy(color = Excode.fg),
            )
        }
        Text(
            channel?.blurb?.takeIf { it.isNotEmpty() }
                ?: "The engine, the userspace and the toolchain are built in the open. Support keeps the releases shipping.",
            style = ExcodeType.caption.copy(color = Excode.muted),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .height(36.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Excode.fg)
                    .clickable(enabled = channel != null) {
                        channel?.let { openUrl(it.url) }
                    }
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text("Open tribe", style = ExcodeType.caption.copy(color = Excode.base))
            }
            Text(
                channel?.url?.removePrefix("https://") ?: "sociabuzz.com/exelynresearch/tribe",
                style = ExcodeType.caption.copy(color = Excode.subtle),
            )
        }
    }
}
