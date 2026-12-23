package com.exelyn.excode.ui.settings

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.exelyn.excode.ui.agent.presets
import com.exelyn.excode.ui.shell.Glyph
import com.exelyn.excode.ui.shell.GlyphKind
import com.exelyn.excode.ui.shell.Hairline
import com.exelyn.excode.ui.shell.Pill
import com.exelyn.excode.ui.support.SupportChannel
import com.exelyn.excode.ui.support.openSupport
import com.exelyn.excode.ui.theme.Excode
import com.exelyn.excode.ui.theme.ExcodeShape
import com.exelyn.excode.ui.theme.ExcodeType

/** Persisted preference surface. Values survive process death; no engine call is needed. */
class SettingsState(context: Context) {
    private val prefs = context.getSharedPreferences("excode-settings", Context.MODE_PRIVATE)

    val flags = mutableStateMapOf<String, Boolean>().apply {
        flagDefaults.forEach { (key, fallback) -> put(key, prefs.getBoolean(key, fallback)) }
    }
    val numbers = mutableStateMapOf<String, Int>().apply {
        numberDefaults.forEach { (key, fallback) -> put(key, prefs.getInt(key, fallback)) }
    }
    val installed = mutableStateMapOf<String, Boolean>().apply {
        packageDefaults.forEach { (key, fallback) -> put(key, prefs.getBoolean("pkg.$key", fallback)) }
    }

    fun flag(key: String): Boolean = flags[key] ?: flagDefaults[key] ?: false

    fun toggle(key: String) {
        val next = !flag(key)
        flags[key] = next
        prefs.edit().putBoolean(key, next).apply()
    }

    fun number(key: String): Int = numbers[key] ?: numberDefaults[key] ?: 0

    fun setNumber(key: String, value: Int) {
        numbers[key] = value
        prefs.edit().putInt(key, value).apply()
    }

    fun isInstalled(key: String): Boolean = installed[key] ?: packageDefaults[key] ?: false

    fun install(key: String) {
        installed[key] = true
        prefs.edit().putBoolean("pkg.$key", true).apply()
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

private data class Provider(val name: String, val hint: String, val needsKey: Boolean)

private val providers = listOf(
    Provider("Anthropic", "Claude Sonnet 4.6 \u00B7 Opus 4.8", true),
    Provider("OpenAI", "GPT-4o \u00B7 o3-mini", true),
    Provider("Gemini", "2.5 Pro \u00B7 2.5 Flash", true),
    Provider("OpenRouter", "any routed model", true),
    Provider("Groq", "Llama 3.3 70B \u00B7 Kimi K2", true),
    Provider("DeepSeek", "Chat \u00B7 Reasoner", true),
    Provider("Mistral", "Large \u00B7 Small", true),
    Provider("xAI", "Grok 3 \u00B7 Grok 3 Mini", true),
    Provider("Ollama", "127.0.0.1:11434/v1", false),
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
    General("General", "Startup, sessions, updates", GlyphKind.Sliders),
    Appearance("Appearance", "Theme, density, type", GlyphKind.Palette),
    Editor("Editor", "Lyn language, completion", GlyphKind.Code),
    Snippets("Lyn snippets", "Bundled templates", GlyphKind.Sparkle),
    Shell("Exelyn Shell", "PTY, shell, integration", GlyphKind.Terminal),
    Agent("Agent", "Providers, keys, approval", GlyphKind.Agent),
    Presets("Agent presets", "One-tap templates", GlyphKind.Sparkle),
    Prompts("Prompts", "Agent, ask and plan", GlyphKind.Comment),
    Userspace("Userspace", "Packages and toolchain", GlyphKind.Package),
    Storage("Storage", "Workspace and cache", GlyphKind.File),
    About("About", "Version, engine, support", GlyphKind.Info),
}

@Composable
fun SettingsSurface(
    store: SettingsState,
    support: SupportChannel?,
    onDismiss: () -> Unit,
    initialPage: SettingsPage? = null,
) {
    var page by remember { mutableStateOf(initialPage) }

    Column(
        Modifier
            .fillMaxSize()
            .background(Excode.base)
            .navigationBarsPadding(),
    ) {
        SettingsHeader(page = page, onBack = { page = null }, onClose = onDismiss)
        Hairline()
        when (page) {
            null -> SettingsIndex(onOpen = { page = it })
            SettingsPage.General -> GeneralPage(store)
            SettingsPage.Appearance -> AppearancePage(store)
            SettingsPage.Editor -> EditorPage(store, onSnippets = { page = SettingsPage.Snippets })
            SettingsPage.Snippets -> SnippetsPage()
            SettingsPage.Shell -> ShellPage(store)
            SettingsPage.Agent -> AgentPage(store, onPresets = { page = SettingsPage.Presets })
            SettingsPage.Presets -> PresetsPage()
            SettingsPage.Prompts -> PromptsPage(store)
            SettingsPage.Userspace -> UserspacePage(store)
            SettingsPage.Storage -> StoragePage()
            SettingsPage.About -> AboutPage(support)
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
                page?.summary ?: "excode 1.1.0 \u00B7 local workspace \u00B7 Lyn 1.3.0",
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
private fun SettingsIndex(onOpen: (SettingsPage) -> Unit) {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        item { GroupLabel("PREFERENCES") }
        items(SettingsPage.entries.take(6).size) { index ->
            val page = SettingsPage.entries[index]
            LinkRow(page.glyph, page.title, page.summary, onOpen = { onOpen(page) })
        }
        item { GroupLabel("SYSTEM") }
        items(SettingsPage.entries.drop(8).size) { index ->
            val page = SettingsPage.entries[8 + index]
            LinkRow(page.glyph, page.title, page.summary, onOpen = { onOpen(page) })
        }
    }
}

@Composable
private fun GeneralPage(store: SettingsState) {
    SettingsList {
        item { GroupLabel("SESSION") }
        item {
            ToggleRow("Restore last workspace", "Reopen the folder you had open when the app closed.", store.flag("restore")) {
                store.toggle("restore")
            }
        }
        item {
            ToggleRow("Reopen editors", "Bring back the tabs from the previous session.", store.flag("reopen")) {
                store.toggle("reopen")
            }
        }
        item {
            ToggleRow("Confirm before delete", "Ask before removing a file or a folder.", store.flag("confirmDelete")) {
                store.toggle("confirmDelete")
            }
        }
        item { GroupLabel("FILES") }
        item {
            SegmentRow("Auto-save", "Write buffer changes to disk.", listOf("Off", "On focus", "Delay"), store.number("autosave")) {
                store.setNumber("autosave", it)
            }
        }
        item { GroupLabel("UPDATES") }
        item {
            SegmentRow("Update channel", "Release stream for the app and the Lyn toolchain.", listOf("Stable", "Beta"), store.number("channel")) {
                store.setNumber("channel", it)
            }
        }
        item { Note("Updates install from signed packages. The engine never contacts a network host unless an agent you configured does.") }
    }
}

@Composable
private fun AppearancePage(store: SettingsState) {
    SettingsList {
        item { GroupLabel("THEME") }
        item {
            SegmentRow("Colour scheme", "Dark is the default on every device.", listOf("System", "Dark", "Light"), store.number("theme")) {
                store.setNumber("theme", it)
            }
        }
        item {
            SegmentRow("Density", "Row height across lists and panes.", listOf("Compact", "Comfortable"), store.number("density")) {
                store.setNumber("density", it)
            }
        }
        item {
            StepperRow("Interface scale", "Scales text and controls together.", "${store.number("uiScale")}%") {
                store.setNumber("uiScale", (store.number("uiScale") + it * 5).coerceIn(85, 115))
            }
        }
        item { GroupLabel("EDITOR TYPE") }
        item {
            StepperRow("Font size", "Monospace size in the editor and the shell.", "${store.number("editorSize")} px") {
                store.setNumber("editorSize", (store.number("editorSize") + it).coerceIn(11, 20))
            }
        }
        item {
            SegmentRow("Line height", "Vertical rhythm of code lines.", listOf("1.4", "1.6", "1.8"), store.number("lineHeight")) {
                store.setNumber("lineHeight", it)
            }
        }
        item {
            ToggleRow("Line numbers", "Show the gutter with absolute line numbers.", store.flag("lineNumbers")) {
                store.toggle("lineNumbers")
            }
        }
    }
}

@Composable
private fun EditorPage(store: SettingsState, onSnippets: () -> Unit) {
    SettingsList {
        item { GroupLabel("LANGUAGE") }
        item { Note("Lyn is registered for .lyn files and lyn.json manifests: file icon, keyword, type and operator classes, snippets and completion.") }
        item {
            ToggleRow("Inline completions", "Ghost text while you type \u2014 Tab accepts, Esc dismisses.", store.flag("completions")) {
                store.toggle("completions")
            }
        }
        item {
            StepperRow("Ghost text delay", "Wait time after typing stops.", "${store.number("ghostDelay")} ms") {
                store.setNumber("ghostDelay", (store.number("ghostDelay") + it * 100).coerceIn(100, 1200))
            }
        }
        item {
            SegmentRow("Tab size", "Indent width for Tab and auto-indent.", listOf("2", "4", "8"), store.number("tabSize")) {
                store.setNumber("tabSize", it)
            }
        }
        item { GroupLabel("BEHAVIOUR") }
        item {
            ToggleRow("Auto-close brackets", "Pair (), [], {} and quotes as you type.", store.flag("brackets")) {
                store.toggle("brackets")
            }
        }
        item {
            ToggleRow("Word wrap", "Wrap long lines at the viewport edge.", store.flag("wordWrap")) {
                store.toggle("wordWrap")
            }
        }
        item {
            ToggleRow("Format on save", "Run the Lyn formatter before writing.", store.flag("formatOnSave")) {
                store.toggle("formatOnSave")
            }
        }
        item { GroupLabel("SNIPPETS") }
        item { LinkRow(GlyphKind.Sparkle, "Lyn snippets", "fn \u00B7 mod \u00B7 struct \u00B7 match \u00B7 test", onOpen = onSnippets) }
    }
}

@Composable
private fun SnippetsPage() {
    SettingsList {
        snippets.forEach { (label, code) ->
            item { GroupLabel(label.uppercase()) }
            item { CodeBlock(label, code) }
        }
    }
}

@Composable
private fun ShellPage(store: SettingsState) {
    SettingsList {
        item { GroupLabel("SESSION") }
        item {
            SegmentRow("Login shell", "Runs inside the Exelyn userspace, not the host.", listOf("ash", "mksh", "dash"), store.number("shell")) {
                store.setNumber("shell", it)
            }
        }
        item {
            StepperRow("Terminal font size", "Monospace size in the shell pane.", "${store.number("shellSize")} px") {
                store.setNumber("shellSize", (store.number("shellSize") + it).coerceIn(10, 18))
            }
        }
        item {
            SegmentRow("Scrollback", "Lines kept in memory per session.", listOf("2k", "5k", "10k"), store.number("scrollback")) {
                store.setNumber("scrollback", it)
            }
        }
        item {
            SegmentRow("Cursor", "Shape drawn at the prompt.", listOf("Block", "Bar", "Underline"), store.number("cursor")) {
                store.setNumber("cursor", it)
            }
        }
        item { GroupLabel("INPUT") }
        item {
            ToggleRow("Extra keys bar", "Tab, Ctrl, Esc, arrows and code symbols above the keyboard.", store.flag("extraKeys")) {
                store.toggle("extraKeys")
            }
        }
        item { GroupLabel("INTEGRATION") }
        item { Note("Paste the snippet into ~/.profile, then reopen the session. Tabs then show a live directory and a status dot.") }
        item { CodeBlock("ash", shellSnippet) }
    }
}

@Composable
private fun AgentPage(store: SettingsState, onPresets: () -> Unit) {
    SettingsList {
        item { GroupLabel("DEFAULT") }
        item { ValueRow("Active agent", "Switch agents from the Agent tab.", "Exelyn Agent") }
        item {
            ToggleRow("Require approval", "Every write waits for Accept in the diff sheet.", store.flag("approvals")) {
                store.toggle("approvals")
            }
        }
        item {
            ToggleRow("Stream responses", "Render tokens as they arrive.", store.flag("streaming")) {
                store.toggle("streaming")
            }
        }
        item {
            StepperRow("Turn timeout", "Cancel a turn that stops responding.", "${store.number("timeout")} s") {
                store.setNumber("timeout", (store.number("timeout") + it * 30).coerceIn(30, 600))
            }
        }
        item { GroupLabel("PROVIDER KEYS") }
        item { Note("Keys stay in the encrypted workspace store on this device. Nothing is uploaded by the app itself.") }
        providers.forEach { provider ->
            item { ProviderRow(provider.name, provider.hint, provider.needsKey) }
        }
        item { LinkRow(GlyphKind.Sparkle, "Agent presets", "One-tap templates for CLI, REST, socket", onOpen = onPresets) }
    }
}

@Composable
private fun PresetsPage() {
    SettingsList {
        presets.forEach { preset ->
            item {
                LinkRow(GlyphKind.Agent, preset.name, preset.summary, trailing = preset.transport.label, onOpen = {})
            }
        }
        item { Note("A preset is a JSON descriptor. Commit it to .excode/agents.json to share it with a workspace.") }
    }
}

@Composable
private fun PromptsPage(store: SettingsState) {
    SettingsList {
        item {
            SegmentRow("Mode", "Each mode keeps its own system prompt.", prompts.keys.toList(), store.number("promptTab")) {
                store.setNumber("promptTab", it)
            }
        }
        prompts.entries.forEachIndexed { index, (mode, text) ->
            item { GroupLabel(mode.uppercase()) }
            item { PromptBox(text, active = index == store.number("promptTab")) }
        }
    }
}

@Composable
private fun UserspacePage(store: SettingsState) {
    SettingsList {
        item { GroupLabel("RUNTIME") }
        item { ValueRow("Exelyn userspace", "ash 1.36 \u00B7 coreutils static", "aarch64 \u00B7 34 MB") }
        item { ValueRow("Lyn toolchain", "compiler \u00B7 formatter \u00B7 test runner", "1.3.0") }
        item { GroupLabel("PACKAGES") }
        catalogue.forEach { pkg ->
            item {
                PackageRow(
                    name = pkg.key,
                    meta = "${pkg.version} \u00B7 ${pkg.group} \u00B7 ${pkg.size}",
                    installed = store.isInstalled(pkg.key),
                ) { store.install(pkg.key) }
            }
        }
    }
}

@Composable
private fun StoragePage() {
    SettingsList {
        item { GroupLabel("WORKSPACE") }
        item { ValueRow("Location", "internal storage", "/files/workspace") }
        item { ValueRow("Project data", "source, index and session logs", "18.4 MB") }
        item { ValueRow("Engine", "excode-core, statically linked", "412 KB") }
        item { GroupLabel("MAINTENANCE") }
        item { LinkRow(GlyphKind.Rotate, "Clear caches", "Index, thumbnails and stale sockets", onOpen = {}) }
        item { LinkRow(GlyphKind.Download, "Export workspace", "Write a .tar of the open project", onOpen = {}) }
    }
}

@Composable
private fun AboutPage(support: SupportChannel?) {
    SettingsList {
        item { GroupLabel("EXCODE") }
        item { ValueRow("Version", "arm64-v8a \u00B7 API 35", "1.1.0") }
        item { ValueRow("Lyn engine", "ahead-of-time, explicit allocation", "1.3.0") }
        item { ValueRow("Backend", "no remote control, no hosted service", "local") }
        item { GroupLabel("RESOURCES") }
        item { LinkRow(GlyphKind.File, "Documentation", "docs/lyn-language.md", onOpen = {}) }
        item { LinkRow(GlyphKind.Globe, "Release notes", "github.com/EXELYN404/excode", onOpen = {}) }
        item { GroupLabel("SUPPORT") }
        item { SupportCard(support) }
    }
}

/* ── Rows ─────────────────────────────────────────────────────────────────── */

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
private fun ProviderRow(name: String, hint: String, needsKey: Boolean) {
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
                .clickable(enabled = !installed, onClick = onInstall)
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                if (installed) "Installed" else "Install",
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
    val context = LocalContext.current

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
                        channel?.let { openSupport(context, it.url) }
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
