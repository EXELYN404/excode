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
import com.exelyn.excode.ui.app.SheetId
import com.exelyn.excode.ui.explorer.FileTypeIcon
import com.exelyn.excode.ui.theme.Excode
import com.exelyn.excode.ui.theme.ExcodeType
import com.exelyn.excode.ui.ux.Glyph
import com.exelyn.excode.ui.ux.Hairline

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

        PrimaryAction("Continue with GitHub") { state.sheet = SheetId.Repo }
        GhostAction(if (tokenOpen) "Hide token field" else "Use an access token instead") { tokenOpen = !tokenOpen }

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
            ExcodeState.repos
                .filter { query.isBlank() || it.name.contains(query, true) || it.owner.contains(query, true) }
                .forEach { item ->
                    RepoRow(
                        owner = item.owner,
                        name = item.name,
                        detail = "${item.branch}${if (item.private) " · private" else ""} · ${item.lang}",
                        active = state.repo == "${item.owner}/${item.name}",
                        onClick = { branchFor = item.name },
                    )
                }
            Text(
                "Shallow clone · depth 1. Commits go to a new branch, then a pull request.",
                style = ExcodeType.caption,
                color = Color(0xFF777777),
                modifier = Modifier.padding(top = 4.dp),
            )
        } else {
            GhostAction("← Back to repositories") { branchFor = null }
            repo.branches.forEach { name ->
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
    val models = (state.models + ExcodeState.providers.flatMap { it.models }).distinct()

    Sheet(
        eyebrow = "MODEL",
        title = "Choose a model",
        subtitle = "Reported by the running agent.",
        onClose = { state.sheet = null },
    ) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color(0x06FFFFFF)).padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(Modifier.size(26.dp).clip(RoundedCornerShape(6.dp)).background(Color(0x14FFFFFF)), contentAlignment = Alignment.Center) {
                Glyph("cpu", Excode.fg, 14)
            }
            Column(Modifier.weight(1f)) {
                Text("On this device", style = ExcodeType.action, color = Excode.fg)
                Text("${state.models.size} model loaded by the engine", style = ExcodeType.caption, color = Color(0xFF777777))
            }
        }
        SearchField(query, "Search models") { query = it }
        models
            .filter { query.isBlank() || it.contains(query, true) }
            .forEach { name ->
                PickRow(
                    title = name,
                    subtitle = if (name in state.models) "local · on this device" else "provider · needs an API key",
                    actionLabel = if (name == state.model) "In use" else "Use",
                    highlighted = name == state.model,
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
fun FolderSheet(state: ExcodeState) {
    Sheet(
        eyebrow = "LOCAL WORKSPACE",
        title = "Project folder",
        subtitle = state.folder,
        onClose = { state.sheet = null },
    ) {
        listOf(
            "android" to "directory",
            "core" to "directory",
            "docs" to "directory",
            "main.lyn" to "file",
            "lyn.json" to "file",
        ).forEach { (name, kind) ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0x05FFFFFF))
                    .border(1.dp, Color(0xFF1E1E1E), RoundedCornerShape(10.dp))
                    .clickable { }
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                FileTypeIcon(name = name, dir = kind == "directory", expanded = false, modifier = Modifier.size(15.dp))
                Text(name, style = ExcodeType.action, color = Excode.fg, maxLines = 1, modifier = Modifier.weight(1f))
                Glyph("chevron-right", Excode.subtle, 13)
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SecondaryAction("Parent folder", Modifier.weight(1f)) {}
            PrimaryAction("Use this folder", Modifier.weight(1f)) { state.sheet = null }
        }
        Box(Modifier.height(6.dp))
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
