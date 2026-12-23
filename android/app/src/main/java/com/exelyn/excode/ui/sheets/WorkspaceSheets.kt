package com.exelyn.excode.ui.sheets

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.exelyn.excode.ui.models.LocalModelCatalog
import com.exelyn.excode.ui.models.LocalModelsSection
import com.exelyn.excode.ui.models.QuantState
import com.exelyn.excode.ui.app.Provider
import com.exelyn.excode.ui.app.ExcodeState
import com.exelyn.excode.ui.app.SheetId
import com.exelyn.excode.ui.explorer.FileTypeIcon
import com.exelyn.excode.ui.theme.Excode
import com.exelyn.excode.ui.theme.ExcodeType
import com.exelyn.excode.ui.ux.Glyph
import com.exelyn.excode.ui.ux.Hairline

private val Provider.needsKey: Boolean get() = keyLabel == "API Key"

/** Account, project context and pickers that hang off the title bar and home pane. */
@Composable
fun GithubSheet(state: ExcodeState) {
    var tokenOpen by remember { mutableStateOf(false) }
    var token by remember { mutableStateOf("") }

    Sheet(
        eyebrow = "GITHUB / ACCOUNT",
        title = "Connect GitHub",
        subtitle = "Choose a repository, and the agent starts from your project.",
        onClose = { state.sheet = null },
    ) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color(0x06FFFFFF)).padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                Modifier.size(30.dp).clip(RoundedCornerShape(8.dp)).background(Color(0x14FFFFFF)),
                contentAlignment = Alignment.Center,
            ) { Glyph("github", Excode.fg, 16) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("GitHub as your identity", style = ExcodeType.action.copy(fontWeight = FontWeight.SemiBold), color = Excode.fg)
                Text(
                    "No Excode account and no server in the middle: the token lives on this device and the agent works on the repo you pick.",
                    style = ExcodeType.bodySmall,
                    color = Excode.muted,
                )
            }
        }

        listOf(
            "Repository and branch first, then the agent reads the project",
            "Token stays in the device keystore, never in the repo",
            "Public repos by default; private access is a separate grant",
        ).forEach { point ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(5.dp).clip(RoundedCornerShape(percent = 50)).background(Excode.subtle))
                Text(point, style = ExcodeType.bodySmall, color = Excode.muted)
            }
        }

        Text(
            "Open github.com/login/device on any browser",
            style = ExcodeType.bodySmall,
            color = Excode.muted,
        )
        GhostAction("Open github.com/login/device") { state.sheet = SheetId.Repo }
        var checking by remember { mutableStateOf(false) }
        if (checking) {
            Text(
                "If the browser already finished, press Check again and Excode will test the agent directly.",
                style = ExcodeType.caption,
                color = Color(0xFF777777),
            )
        }
        GhostAction(if (checking) "Checking…" else "Check again") { checking = true }
        GhostAction("Try again") { checking = true }

        PrimaryAction("Continue with GitHub") { state.sheet = SheetId.Repo }
        GhostAction(if (tokenOpen) "Hide token field" else "Use an access token instead") { tokenOpen = !tokenOpen }

        Hairline()
        GhostAction("Sign out") { tokenOpen = false }
        GhostAction("Sign out and clear this device") {
            tokenOpen = false
            state.repo = ""
        }

        if (tokenOpen) {
            Row(
                Modifier.fillMaxWidth().padding(top = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Field(
                    label = null,
                    value = token,
                    placeholder = "ghp_… or github_pat_…",
                    monospace = true,
                    modifier = Modifier.weight(1f),
                    onChange = { token = it },
                )
                PrimaryAction("Use this token") { state.sheet = SheetId.Repo }
            }
        }
        Box(Modifier.height(6.dp))
    }
}

@Composable
fun RepoSheet(state: ExcodeState) {
    var branchFor by remember { mutableStateOf(state.repoBranchFor) }
    var query by remember { mutableStateOf("") }

    val repo = com.exelyn.excode.ui.app.ExcodeState.repos.firstOrNull { it.name == branchFor }
    Sheet(
        eyebrow = "PROJECT CONTEXT",
        title = if (repo == null) "Choose a repository" else "${repo.owner}/${repo.name}",
        subtitle = if (repo == null) "The agent receives the repo, its branch and top-level structure." else "Pick the branch the agent works on.",
        onClose = { state.sheet = null },
    ) {
        if (repo == null) {
            SearchField(query, "Search repositories") { query = it }
            val hits = ExcodeState.repos
                .filter { query.isBlank() || it.name.contains(query, true) || it.owner.contains(query, true) }
            if (hits.isEmpty()) {
                Text(
                    "No repository matches that search.",
                    style = ExcodeType.bodySmall,
                    color = Color(0xFF777777),
                    modifier = Modifier.padding(vertical = 6.dp),
                )
            }
            hits.forEach { item ->
                    RepoRow(
                        owner = item.owner,
                        name = item.name,
                        detail = "${item.branch}${if (item.private) " · private" else ""} · ${item.lang}",
                        active = state.repo == "${item.owner}/${item.name}",
                        onClick = { branchFor = item.name },
                    )
                }
            PrimaryAction("Choose repository") {
                val first = ExcodeState.repos.firstOrNull()
                if (first != null) branchFor = first.name
            }
            Text(
                "Preview build · sample repositories. Signing in on the device build lists your own repos.",
                style = ExcodeType.caption,
                color = Color(0xFF777777),
                modifier = Modifier.padding(top = 8.dp),
            )
            Text(
                "Shallow clone · depth 1. Commits go to a new branch, then a pull request.",
                style = ExcodeType.caption,
                color = Color(0xFF777777),
                modifier = Modifier.padding(top = 4.dp),
            )
        } else {
            GhostAction("← Back to repositories") { branchFor = null }
            SearchField(query, "Search branches") { query = it }
            val branches = repo.branches.filter { query.isBlank() || it.contains(query, true) }
            if (branches.isEmpty()) {
                Text(
                    "No branch matches that search.",
                    style = ExcodeType.bodySmall,
                    color = Color(0xFF777777),
                    modifier = Modifier.padding(vertical = 6.dp),
                )
            }
            branches.forEach { name ->
                RepoRow(
                    owner = repo.owner,
                    name = name,
                    detail = if (name == repo.branch) "default branch" else "branch",
                    active = state.repo == "${repo.owner}/${repo.name}" && state.branch == name,
                    onClick = {
                        state.repo = "${repo.owner}/${repo.name}"
                        state.branch = name
                        state.folder = "~/${repo.name}"
                        state.sheet = null
                    },
                )
            }
            Text(
                "Top level: ${repo.tree.joinToString(" ")}",
                style = ExcodeType.caption,
                color = Color(0xFF777777),
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        Box(Modifier.height(6.dp))
    }
}

@Composable
fun ModelSheet(state: ExcodeState) {
    var query by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val models = (LocalModelCatalog.models.map { it.id } + state.models + ExcodeState.providers.flatMap { it.models }).distinct()

    val engineProviders = remember {
        listOf(Provider("exelyn", "Exelyn engine", "", "", emptyList())) + ExcodeState.providers.filter { !it.local } + Provider("ollama", "Ollama", "", "", emptyList())
    }
    val chosen = engineProviders.firstOrNull { it.id == state.engineProvider } ?: engineProviders.first()
    val needsKey = chosen.needsKey && !state.engineHasKey

    Sheet(
        eyebrow = "MODEL",
        title = "Choose a model",
        subtitle = if (needsKey) {
            "Paste a ${chosen.label} key, then pick a model."
        } else {
            "Models served by ${chosen.label}."
        },
        onClose = { state.sheet = null },
    ) {
        LocalModelsSection(
            models = LocalModelCatalog.models,
            usedMb = LocalModelCatalog.installedMb(),
            onInstall = { _, variant ->
                variant.state = QuantState.Downloading
                variant.progress = 0f
                scope.launch {
                    while (variant.progress < 1f && variant.state == QuantState.Downloading) {
                        delay(120)
                        variant.progress = (variant.progress + 0.04f).coerceAtMost(1f)
                    }
                    if (variant.state == QuantState.Downloading) {
                        variant.state = QuantState.Verifying
                        delay(600)
                        variant.state = QuantState.Installed
                    }
                }
            },
            onRun = { model, variant ->
                LocalModelCatalog.models.forEach { other ->
                    other.quants.forEach { q -> if (q.state == QuantState.Running) q.state = QuantState.Installed }
                }
                variant.state = QuantState.Running
                state.selectModel(model.id)
            },
            onStop = { _, variant -> variant.state = QuantState.Installed },
            onRemove = { _, variant ->
                variant.state = QuantState.Missing
                variant.progress = 0f
                variant.rateMbps = 0f
            },
        )

        if (state.engineProvider != "exelyn") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    engineProviders.take(5).forEach { provider ->
                        val on = provider.id == chosen.id
                        Text(
                            provider.label,
                            style = ExcodeType.caption.copy(fontSize = 10.5.sp),
                            color = if (on) Excode.base else Color(0xFFBBBBBB),
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (on) Color(0xFFEDEDED) else Color(0x0FFFFFFF))
                                .border(1.dp, if (on) Color(0xFFEDEDED) else Excode.line, RoundedCornerShape(6.dp))
                                .clickable { state.chooseEngineProvider(provider.id) }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
                if (needsKey) {
                    var key by remember { mutableStateOf("") }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF101010))
                            .border(1.dp, Color(0xFF292929), RoundedCornerShape(8.dp))
                            .padding(horizontal = 9.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        Glyph("key", Excode.subtle, 13)
                        BasicTextField(
                            value = key,
                            onValueChange = { key = it },
                            textStyle = ExcodeType.caption.copy(color = Excode.fg, fontSize = 12.sp),
                            cursorBrush = SolidColor(Excode.fg),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            decorationBox = { inner ->
                                if (key.isEmpty()) {
                                    Text(
                                        "Paste the provider API key",
                                        style = ExcodeType.caption.copy(color = Excode.subtle, fontSize = 11.5.sp),
                                    )
                                }
                                inner()
                            },
                        )
                        Text(
                            "Save",
                            style = ExcodeType.caption.copy(color = Excode.fg),
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0x0FFFFFFF))
                                .clickable { if (key.isNotBlank()) state.saveEngineKey() }
                                .padding(horizontal = 7.dp, vertical = 3.dp),
                        )
                    }
                }
            }
        }

        SearchField(query, "Search models") { query = it }
        val localIds = LocalModelCatalog.models.flatMap { m -> listOf(m.id) + m.quants.map { "${m.id}:${it.quant}" } }
        val list = models
            .filter { it !in localIds }
            .filter { query.isBlank() || it.contains(query, true) }
        if (list.isEmpty()) {
            Text(
                if (models.isEmpty()) "This agent reports no model list." else "No model matches that search.",
                style = ExcodeType.caption,
                color = Color(0xFF777777),
                modifier = Modifier.padding(vertical = 8.dp),
            )
        }
        if (list.isNotEmpty()) {
            Text("REMOTE MODELS", style = ExcodeType.eyebrow, color = Color(0xFF777777))
        }
        list.forEach { name ->
            ModelRow(
                id = name,
                local = name in state.models,
                active = name == state.model,
                onClick = {
                    state.selectModel(name)
                    state.sheet = null
                },
            )
        }
        Box(Modifier.height(6.dp))
    }
}

@Composable
private fun ModelRow(id: String, local: Boolean, active: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (active) Color(0x10FFFFFF) else Color(0x05FFFFFF))
            .border(1.dp, if (active) Color(0xFF2A2A2A) else Color(0xFF1E1E1E), RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                id,
                style = ExcodeType.action.copy(fontWeight = FontWeight.SemiBold),
                color = Excode.fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                if (local) "on this device" else "provider",
                style = ExcodeType.bodySmall,
                color = Excode.muted,
            )
        }
        if (active) Glyph("check", Excode.green, 13)
    }
}

@Composable
fun FolderSheet(state: ExcodeState) {
    val tree = remember {
        mapOf(
            "~" to listOf("excode", "Downloads", "Documents"),
            "~/excode" to listOf("android", "core", "docs"),
            "~/excode/core" to listOf("lyn", "engine"),
            "~/excode/docs" to emptyList<String>(),
        )
    }
    var path by remember { mutableStateOf(state.folder) }
    var loading by remember { mutableStateOf(false) }
    var shown by remember { mutableStateOf(path) }

    LaunchedEffect(path) {
        if (shown == path) return@LaunchedEffect
        loading = true
        delay(140)
        shown = path
        loading = false
    }

    Sheet(
        eyebrow = "LOCAL WORKSPACE",
        title = "Project folder",
        subtitle = if (loading) "loading…" else shown,
        onClose = { state.sheet = null },
    ) {
        val parent = shown.substringBeforeLast('/', "~")
        FolderRow("..", "parent") { path = if (parent == "" ) "~" else parent }
        val dirs = tree[shown].orEmpty()
        dirs.forEach { name ->
            FolderRow(name, "$shown/$name") { path = "$shown/$name" }
        }
        if (dirs.isEmpty()) {
            Text(
                "No subfolders",
                style = ExcodeType.bodySmall,
                color = Color(0xFF777777),
                modifier = Modifier.padding(vertical = 6.dp),
            )
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PrimaryAction("Use this folder", Modifier.weight(1f)) {
                state.folder = shown
                state.sheet = null
            }
        }
        Box(Modifier.height(6.dp))
    }
}

@Composable
private fun FolderRow(name: String, meta: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0x05FFFFFF))
            .border(1.dp, Color(0xFF1E1E1E), RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        FileTypeIcon(name = name, dir = true, expanded = false, modifier = Modifier.size(15.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(name, style = ExcodeType.action, color = Excode.fg, maxLines = 1)
            Text(meta, style = ExcodeType.caption.copy(fontSize = 10.sp), color = Color(0xFF777777), maxLines = 1)
        }
        Glyph("chevron-right", Excode.subtle, 13)
    }
}

@Composable
fun NewFileSheet(state: ExcodeState) {
    var path by remember { mutableStateOf("") }

    Sheet(
        eyebrow = "WORKSPACE",
        title = "New file",
        subtitle = "Created inside ${state.folder}.",
        onClose = { state.sheet = null },
    ) {
        Field(
            label = "PATH",
            value = path,
            placeholder = "src/main.lyn",
            monospace = true,
            onChange = { path = it },
        )
        Row(
            Modifier.fillMaxWidth().padding(top = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SecondaryAction("Cancel", Modifier.weight(1f)) { state.sheet = null }
            PrimaryAction("Create", Modifier.weight(1f)) {
                if (path.isNotBlank()) state.attach(path.trim())
                state.sheet = null
            }
        }
        Box(Modifier.height(6.dp))
    }
}

@Composable
fun Field(
    label: String?,
    value: String,
    placeholder: String,
    monospace: Boolean = false,
    modifier: Modifier = Modifier,
    onChange: (String) -> Unit,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        if (label != null) {
            Text(label, style = ExcodeType.eyebrow.copy(fontSize = 9.sp), color = Color(0xFF777777))
        }
        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0x05FFFFFF))
                .border(1.dp, Color(0xFF242424), RoundedCornerShape(8.dp))
                .padding(horizontal = 10.dp, vertical = 9.dp),
        ) {
            androidx.compose.foundation.text.BasicTextField(
                value = value,
                onValueChange = onChange,
                singleLine = true,
                textStyle = (if (monospace) ExcodeType.codeSmall else ExcodeType.bodySmall).copy(color = Excode.fg),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(Excode.fg),
                modifier = Modifier.fillMaxWidth(),
                decorationBox = { inner ->
                    if (value.isEmpty()) {
                        Text(placeholder, style = (if (monospace) ExcodeType.codeSmall else ExcodeType.bodySmall), color = Color(0xFF666666))
                    }
                    inner()
                },
            )
        }
    }
}

@Composable
fun SearchField(value: String, placeholder: String, onChange: (String) -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0x05FFFFFF))
            .border(1.dp, Color(0xFF242424), RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Glyph("search", Excode.subtle, 13)
            Box(Modifier.weight(1f)) {
                androidx.compose.foundation.text.BasicTextField(
                    value = value,
                    onValueChange = onChange,
                    singleLine = true,
                    textStyle = ExcodeType.bodySmall.copy(color = Excode.fg),
                    cursorBrush = androidx.compose.ui.graphics.SolidColor(Excode.fg),
                    modifier = Modifier.fillMaxWidth(),
                    decorationBox = { inner ->
                        if (value.isEmpty()) Text(placeholder, style = ExcodeType.bodySmall, color = Color(0xFF666666))
                        inner()
                    },
                )
            }
        }
    }
}

@Composable
private fun RepoRow(owner: String, name: String, detail: String, active: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (active) Color(0x10FFFFFF) else Color(0x05FFFFFF))
            .border(1.dp, if (active) Color(0xFF2A2A2A) else Color(0xFF1E1E1E), RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.size(26.dp).clip(RoundedCornerShape(6.dp)).background(Color(0x14FFFFFF)), contentAlignment = Alignment.Center) {
            Glyph("github", Excode.fg, 14)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("$owner/$name", style = ExcodeType.action.copy(fontWeight = FontWeight.SemiBold), color = Excode.fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(detail, style = ExcodeType.caption, color = Excode.muted, maxLines = 1)
        }
        if (active) Glyph("check", Excode.fg, 13)
    }
}

@Composable
fun PrimaryAction(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .height(34.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Excode.fg)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = ExcodeType.action.copy(color = Excode.base), maxLines = 1)
    }
}

@Composable
fun SecondaryAction(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .height(34.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0x0AFFFFFF))
            .border(1.dp, Excode.line, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = ExcodeType.action.copy(color = Excode.fg), maxLines = 1)
    }
}

@Composable
private fun GhostAction(label: String, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().height(32.dp).clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = ExcodeType.caption.copy(color = Excode.muted))
    }
}
