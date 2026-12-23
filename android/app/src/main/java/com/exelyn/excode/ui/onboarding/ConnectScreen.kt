package com.exelyn.excode.ui.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.exelyn.excode.ui.app.ExcodeState
import com.exelyn.excode.ui.app.Provider
import com.exelyn.excode.ui.app.Template
import com.exelyn.excode.ui.theme.Excode
import com.exelyn.excode.ui.theme.ExcodeType
import com.exelyn.excode.ui.ux.Dot
import com.exelyn.excode.ui.ux.Glyph
import com.exelyn.excode.ui.ux.PanelHeading
import com.exelyn.excode.ui.agent.BrandGlyph
import com.exelyn.excode.ui.agent.BrandTile
import com.exelyn.excode.ui.copy.LocalCopy

@Composable
fun ConnectScreen(state: ExcodeState, onBack: () -> Unit, onDone: () -> Unit) {
    Column(Modifier.fillMaxSize().background(Excode.surface)) {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(11.dp),
        ) {
            Heading(state.step)
            if (state.step == 1) {
                TemplatePanel(state)
            } else {
                SetupBar(state)
                SkipSessionCard()
                ProviderPanel(state, onDone)
            }
        }
        Footer(state = state, onBack = onBack, onDone = onDone)
    }
}

@Composable
private fun Heading(step: Int) {
    val copy = LocalCopy.current
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Dot(Color(0xFFB4B4B4), 4.dp)
                Text("INITIAL SETUP / AI CONFIGURATION", style = ExcodeType.eyebrow, color = Color(0xFF777777))
            }
            Text(
                if (step == 1) copy.tplTitle else copy.provTitle,
                style = ExcodeType.heading,
                color = Color(0xFFF2F2F2),
                modifier = Modifier.padding(top = 8.dp),
            )
            Text(
                if (step == 1) copy.tplSub else copy.provSub,
                style = ExcodeType.caption.copy(lineHeight = 17.6.sp),
                color = Color(0xFF777777),
                modifier = Modifier.widthIn(max = 306.dp).padding(top = 6.dp),
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                "0$step",
                style = ExcodeType.monoText.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
                color = Color(0xFFEEEEEE),
            )
            Text("/ 02", style = ExcodeType.monoText.copy(fontSize = 11.sp), color = Color(0xFF5C5C5C))
        }
    }
}

@Composable
private fun TemplatePanel(state: ExcodeState) {
    val copy = LocalCopy.current
    Column(
        Modifier
            .fillMaxWidth()
            .clip(ExcodeShape11)
            .background(Excode.panel)
            .border(1.dp, Color(0xFF252525), ExcodeShape11),
    ) {
        PanelHeading("01", copy.panelTpl, "${ExcodeState.templates.size} TEMPLATES")
        Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF252525)))
        Column(
            Modifier.fillMaxWidth().padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            val templates = ExcodeState.templates
            templates.dropLast(1).chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    row.forEach { template ->
                        Box(Modifier.weight(1f)) {
                            TemplateCard(
                                template = template,
                                selected = state.template == template.id,
                                onClick = { state.template = template.id },
                            )
                        }
                    }
                    if (row.size == 1) Box(Modifier.weight(1f))
                }
            }
            templates.lastOrNull()?.let { template ->
                WideTemplateCard(
                    template = template,
                    selected = state.template == template.id,
                    onClick = { state.template = template.id },
                )
            }
        }
        if (ExcodeState.templates.firstOrNull { it.id == state.template }?.command == "exelyn") {
            EngineCard()
        }
    }
}

/** What the built-in engine exposes inside Exelyn Shell. */
@Composable
private fun EngineCard() {
    val copy = LocalCopy.current
    val env = com.exelyn.excode.ui.env.LocalEnv.current
    val transports = listOf(
        Triple("ACP stdio", "exelyn acp", "JSON-RPC 2.0 over stdio \u00B7 sessions, tool calls, permission gate"),
        Triple("Headless NDJSON", "exelyn run \"<task>\" --json", "One task per invocation \u00B7 newline-delimited event stream"),
        Triple("Remote server", "exelyn serve", "HTTP + NDJSON on 127.0.0.1:4096 \u00B7 attach and approval endpoints"),
    )

    Column(
        Modifier
            .fillMaxWidth()
            .clip(ExcodeShape11)
            .background(Excode.card)
            .border(1.dp, Color(0xFF292929), ExcodeShape11)
            .padding(start = 11.dp, end = 11.dp, top = 10.dp, bottom = 11.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BrandGlyph("exelyn", "Exelyn Agent", 20)
            Text("Exelyn Agent", style = ExcodeType.action.copy(fontWeight = FontWeight.SemiBold), color = Excode.fg)
            Box(Modifier.weight(1f))
            Text(copy.oneTapReady, style = ExcodeType.monoText.copy(fontSize = 9.sp), color = Excode.green)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(copy.engBinary, style = ExcodeType.caption, color = Color(0xFF777777))
            Text("exelyn", style = ExcodeType.monoText.copy(fontSize = 11.sp), color = Excode.fg)
            Text("\u00B7 exelyn-babu", style = ExcodeType.monoText.copy(fontSize = 11.sp), color = Color(0xFF777777))
            Box(Modifier.weight(1f))
            Box(
                Modifier
                    .clip(RoundedCornerShape(5.dp))
                    .background(Color(0x1A3DDC84))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            ) {
                Text(copy.engOnPath, style = ExcodeType.monoText.copy(fontSize = 8.5.sp), color = Excode.green)
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF1C1C1C)))
        Text(copy.engTransport.uppercase(), style = ExcodeType.eyebrow, color = Color(0xFF777777))
        transports.forEach { (label, cmd, desc) ->
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(label, style = ExcodeType.action, color = Excode.fg)
                Text(cmd, style = ExcodeType.monoText.copy(fontSize = 10.5.sp), color = Excode.cyan)
                Text(desc, style = ExcodeType.caption.copy(fontSize = 10.5.sp), color = Color(0xFF777777))
            }
        }
        Text(
            copy.engineNote("Exelyn Agent", "exelyn --setup"),
            style = ExcodeType.caption.copy(fontSize = 10.5.sp),
            color = Color(0xFF777777),
        )
        Row(
            Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0x0FFFFFFF))
                .border(1.dp, Excode.line, RoundedCornerShape(8.dp))
                .clickable { env.openUrl("https://github.com/EXELYN404/excode") }
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Glyph("terminal", Excode.fg, 13)
            Text(copy.runShell, style = ExcodeType.caption.copy(color = Excode.fg))
        }
    }
}

@Composable
private fun TemplateCard(template: Template, selected: Boolean, onClick: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(ExcodeShape11)
            .background(if (selected) Color(0xFF1C1C1C) else Color(0xFF111111))
            .border(1.dp, if (selected) Color(0xFFEEEEEE) else Color(0xFF292929), ExcodeShape11)
            .clickable(onClick = onClick)
            .padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Box(Modifier.height(30.dp), contentAlignment = Alignment.CenterStart) {
            BrandGlyph(template.id, template.name, 26)
        }
        Text(
            template.name,
            style = ExcodeType.label.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.1).sp),
            color = if (selected) Color.White else Color(0xFFE6E6E6),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp),
        )
        Text(
            template.desc.uppercase(),
            style = ExcodeType.monoText.copy(fontSize = 8.sp, letterSpacing = 0.9.sp),
            color = Color(0xFF5F5F5F),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun WideTemplateCard(template: Template, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(ExcodeShape11)
            .background(if (selected) Color(0xFF1C1C1C) else Color(0xFF111111))
            .border(1.dp, if (selected) Color(0xFFEEEEEE) else Color(0xFF292929), ExcodeShape11)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        BrandGlyph(template.id, template.name, 26)
        Text(
            template.name,
            style = ExcodeType.label.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.1).sp),
            color = if (selected) Color.White else Color(0xFFE6E6E6),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Box(Modifier.weight(1f))
        Text(
            template.desc.uppercase(),
            style = ExcodeType.monoText.copy(fontSize = 8.sp, letterSpacing = 0.9.sp),
            color = Color(0xFF5F5F5F),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SetupBar(state: ExcodeState) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable { state.step = 1 }
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Glyph("arrow-left", Excode.muted, 14)
            Text("Back", style = ExcodeType.caption, color = Excode.muted)
        }
        Box(
            Modifier
                .clip(RoundedCornerShape(percent = 50))
                .border(1.dp, Excode.line, RoundedCornerShape(percent = 50))
                .padding(horizontal = 9.dp, vertical = 3.dp),
        ) {
            Text(
                ExcodeState.templates.first { it.id == state.template }.name,
                style = ExcodeType.monoText.copy(fontSize = 10.sp),
                color = Excode.muted,
            )
        }
    }
}

@Composable
private fun SkipSessionCard() {
    val copy = LocalCopy.current
    Row(
        Modifier
            .fillMaxWidth()
            .clip(ExcodeShape11)
            .background(Color(0x05FFFFFF))
            .border(1.dp, Color(0xFF1E1E1E), ExcodeShape11)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier.size(26.dp).clip(RoundedCornerShape(7.dp)).background(Color(0x14FFFFFF)),
            contentAlignment = Alignment.Center,
        ) { Glyph("terminal", Excode.fg, 14) }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(copy.skipCli, style = ExcodeType.action, color = Excode.fg)
            Text(
                copy.skipCliBody,
                style = ExcodeType.caption,
                color = Excode.muted,
            )
        }
        Glyph("chevron-right", Excode.subtle, 14)
    }
}

@Composable
private fun ProviderPanel(state: ExcodeState, onDone: () -> Unit) {
    val copy = LocalCopy.current
    var query by remember { mutableStateOf("") }
    val providers: List<Provider> = remember(query) {
        if (query.isBlank()) ExcodeState.providers
        else ExcodeState.providers.filter { it.label.contains(query, ignoreCase = true) }
    }

    Column(
        Modifier
            .fillMaxWidth()
            .clip(ExcodeShape11)
            .background(Excode.panel)
            .border(1.dp, Color(0xFF252525), ExcodeShape11),
    ) {
        PanelHeading("02", copy.panelProv, "${providers.size} ${copy.available}")
        Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF252525)))
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0x0AFFFFFF))
                .padding(horizontal = 9.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Glyph("search", Excode.subtle, 15)
            BasicTextField(
                value = query,
                onValueChange = { query = it },
                textStyle = ExcodeType.caption.copy(color = Excode.fg, fontSize = 11.5.sp),
                cursorBrush = SolidColor(Excode.fg),
                modifier = Modifier.weight(1f),
                decorationBox = { inner ->
                    if (query.isEmpty()) {
                        Text(copy.searchProviders, style = ExcodeType.caption.copy(fontSize = 11.5.sp), color = Excode.subtle)
                    }
                    inner()
                },
            )
            Text("/", style = ExcodeType.monoText.copy(fontSize = 10.sp), color = Color(0xFF5C5C5C))
        }
        Column(Modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, bottom = 10.dp)) {
            if (providers.isEmpty()) {
                Text(
                    copy.noProvider,
                    style = ExcodeType.caption,
                    color = Color(0xFF777777),
                    modifier = Modifier.padding(vertical = 10.dp),
                )
            }
            providers.forEach { provider ->
                val selected = state.provider == provider.id
                ProviderRow(provider, selected) {
                    state.provider = if (selected) null else provider.id
                }
                if (selected) ProviderInline(state, provider, onConnect = onDone)
            }
        }
    }
}


@Composable
private fun ProviderInline(state: ExcodeState, provider: Provider, onConnect: () -> Unit) {
    val copy = LocalCopy.current
    val env = com.exelyn.excode.ui.env.LocalEnv.current
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current

    var key by remember(provider.id) { mutableStateOf("") }
    var revealed by remember(provider.id) { mutableStateOf(false) }
    var pasted by remember(provider.id) { mutableStateOf(false) }
    var model by remember(provider.id) { mutableStateOf(provider.models.firstOrNull() ?: "") }
    var modelMenu by remember(provider.id) { mutableStateOf(false) }
    val masked = !provider.local

    Column(
        Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(if (masked) copy.apiKey else copy.baseUrl, style = ExcodeType.caption, color = Color(0xFF777777))
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF101010))
                    .border(1.dp, Color(0xFF292929), RoundedCornerShape(8.dp))
                    .padding(horizontal = 9.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Glyph(if (masked) "key" else "globe", Excode.subtle, 14)
                BasicTextField(
                    value = key,
                    onValueChange = { key = it },
                    textStyle = ExcodeType.caption.copy(color = Excode.fg, fontSize = 12.sp),
                    cursorBrush = SolidColor(Excode.fg),
                    singleLine = true,
                    visualTransformation = if (masked && !revealed) {
                        androidx.compose.ui.text.input.PasswordVisualTransformation()
                    } else {
                        androidx.compose.ui.text.input.VisualTransformation.None
                    },
                    modifier = Modifier.weight(1f).padding(vertical = 9.dp),
                    decorationBox = { inner ->
                        if (key.isEmpty()) {
                            Text(
                                if (masked) "\u2022\u2022\u2022\u2022\u2022\u2022\u2022\u2022\u2022\u2022\u2022\u2022" else provider.placeholder,
                                style = ExcodeType.caption.copy(color = Excode.subtle, fontSize = 12.sp),
                            )
                        }
                        inner()
                    },
                )
                if (masked) {
                    Text(
                        if (pasted) copy.pasted else copy.paste,
                        style = ExcodeType.caption.copy(color = Excode.fg),
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable {
                                clipboard.getText()?.text?.trim()?.takeIf { it.isNotEmpty() }?.let {
                                    key = it
                                    pasted = true
                                }
                            }
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                    )
                    Box(
                        Modifier.size(26.dp).clip(RoundedCornerShape(6.dp)).clickable { revealed = !revealed },
                        contentAlignment = Alignment.Center,
                    ) { Glyph(if (revealed) "eye-off" else "eye", Excode.muted, 14) }
                }
            }
            provider.docs?.let { docs ->
                Row(
                    Modifier.clickable { env.openUrl(docs) },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(copy.apiHelp, style = ExcodeType.caption.copy(fontSize = 11.sp), color = Excode.cyan)
                    Glyph("arrow-right", Excode.cyan, 11)
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(copy.modelLabel, style = ExcodeType.caption, color = Color(0xFF777777))
            if (provider.models.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF101010))
                            .border(1.dp, Color(0xFF292929), RoundedCornerShape(8.dp))
                            .clickable { modelMenu = !modelMenu }
                            .padding(horizontal = 11.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            model.ifEmpty { provider.models.first() },
                            style = ExcodeType.caption.copy(color = Excode.fg, fontSize = 12.sp),
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Glyph("chevron-down", Excode.subtle, 13)
                    }
                    if (modelMenu) {
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF171717))
                                .border(1.dp, Color(0xFF333333), RoundedCornerShape(8.dp))
                                .padding(5.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            provider.models.forEach { option ->
                                Text(
                                    option,
                                    style = ExcodeType.caption.copy(fontSize = 12.sp),
                                    color = if (option == model) Excode.fg else Color(0xFFBBBBBB),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (option == model) Color(0xFF242424) else Color.Transparent)
                                        .clickable {
                                            model = option
                                            modelMenu = false
                                            state.selectModel(option)
                                        }
                                        .padding(horizontal = 9.dp, vertical = 8.dp),
                                )
                            }
                        }
                    }
                }
            } else {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF101010))
                        .border(1.dp, Color(0xFF292929), RoundedCornerShape(8.dp))
                        .padding(horizontal = 9.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BasicTextField(
                        value = model,
                        onValueChange = { model = it },
                        textStyle = ExcodeType.caption.copy(color = Excode.fg, fontSize = 12.sp),
                        cursorBrush = SolidColor(Excode.fg),
                        singleLine = true,
                        modifier = Modifier.weight(1f).padding(vertical = 9.dp),
                        decorationBox = { inner ->
                            if (model.isEmpty()) {
                                Text(
                                    if (provider.local) "llama3.2, mistral\u2026" else "Model name",
                                    style = ExcodeType.caption.copy(color = Excode.subtle, fontSize = 12.sp),
                                )
                            }
                            inner()
                        },
                    )
                }
            }
        }

        Row(
            Modifier
                .height(32.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFFEDEDED))
                .border(1.dp, Color(0xFFEDEDED), RoundedCornerShape(8.dp))
                .clickable {
                    if (model.isNotEmpty()) state.selectModel(model)
                    onConnect()
                }
                .padding(horizontal = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Text(copy.connectEnter, style = ExcodeType.action, color = Excode.base)
            Glyph("arrow-right", Excode.base, 14)
        }
    }
}

@Composable
private fun ProviderRow(provider: Provider, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(if (selected) Color(0xFF202020) else Color(0xFF111111))
            .border(1.dp, if (selected) Color(0xFFEEEEEE) else Color(0xFF292929), RoundedCornerShape(9.dp))
            .clickable(onClick = onClick)
            .padding(start = 12.dp, end = 12.dp, top = 11.dp, bottom = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(11.dp),
    ) {
        BrandTile(provider.id, provider.label)
        Text(
            provider.label,
            style = ExcodeType.caption.copy(
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            ),
            color = if (selected) Excode.fg else Color(0xFFAAAAAA),
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (selected) Glyph("check", Excode.fg, 14)
    }
}

@Composable
private fun Footer(state: ExcodeState, onBack: () -> Unit, onDone: () -> Unit) {
    val copy = LocalCopy.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            copy.footerSkip,
            style = ExcodeType.caption,
            color = Excode.muted,
            modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onDone).padding(6.dp),
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NavButton(
                label = copy.footerBack,
                primary = false,
                leading = "arrow-left",
                onClick = {
                    if (state.step == 2) state.step = 1 else onBack()
                },
            )
            NavButton(
                label = copy.footerNext,
                primary = true,
                trailing = "arrow-right",
                onClick = {
                    if (state.step == 1) state.step = 2 else onDone()
                },
            )
        }
    }
}

@Composable
private fun NavButton(label: String, primary: Boolean, leading: String? = null, trailing: String? = null, onClick: () -> Unit) {
    Row(
        Modifier
            .height(32.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (primary) Color(0xFFEDEDED) else Color.Transparent)
            .border(1.dp, if (primary) Color(0xFFEDEDED) else Excode.line, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (leading != null) Glyph(leading, if (primary) Excode.base else Excode.muted, 15)
        Text(
            label,
            style = ExcodeType.action,
            color = if (primary) Excode.base else Excode.muted,
            textAlign = TextAlign.Center,
        )
        if (trailing != null) Glyph(trailing, if (primary) Excode.base else Excode.muted, 15)
    }
}

private val ExcodeShape11 = RoundedCornerShape(11.dp)
