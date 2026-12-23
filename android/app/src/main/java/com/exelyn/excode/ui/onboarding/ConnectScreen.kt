package com.exelyn.excode.ui.onboarding

import androidx.compose.foundation.Image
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.exelyn.excode.R
import com.exelyn.excode.ui.app.ExcodeState
import com.exelyn.excode.ui.app.Provider
import com.exelyn.excode.ui.app.Template
import com.exelyn.excode.ui.theme.Excode
import com.exelyn.excode.ui.theme.ExcodeType
import com.exelyn.excode.ui.ux.Dot
import com.exelyn.excode.ui.ux.Glyph
import com.exelyn.excode.ui.ux.PanelHeading

private val brandDrawables = mapOf(
    "exelyn" to R.drawable.excode_app_icon,
    "opencode" to R.drawable.brand_opencode,
    "claude" to R.drawable.brand_claude,
    "gemini" to R.drawable.brand_gemini,
    "anthropic" to R.drawable.brand_anthropic,
    "openai" to R.drawable.brand_openai,
    "openrouter" to R.drawable.brand_openrouter,
    "deepseek" to R.drawable.brand_deepseek,
    "groq" to R.drawable.brand_groq,
    "mistral" to R.drawable.brand_mistral,
    "xai" to R.drawable.brand_xai,
    "nvidia" to R.drawable.brand_nvidia,
    "cohere" to R.drawable.brand_cohere,
    "ollama" to R.drawable.brand_ollama,
    "lmstudio" to R.drawable.brand_lmstudio,
    "vllm" to R.drawable.brand_vllm,
)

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
                ProviderPanel(state)
            }
        }
        Footer(state = state, onBack = onBack, onDone = onDone)
    }
}

@Composable
private fun Heading(step: Int) {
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
                if (step == 1) "Choose Agent Template" else "Select Provider & API Key",
                style = ExcodeType.heading,
                color = Color(0xFFF2F2F2),
                modifier = Modifier.padding(top = 8.dp),
            )
            Text(
                if (step == 1) {
                    "Pick the agent you want to run, then connect it to a provider or an existing CLI session."
                } else {
                    "Use a hosted key, a local endpoint, or an existing CLI session."
                },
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
    Column(
        Modifier
            .fillMaxWidth()
            .clip(ExcodeShape11)
            .background(Excode.panel)
            .border(1.dp, Color(0xFF252525), ExcodeShape11),
    ) {
        PanelHeading("01", "AGENT TEMPLATE", "${ExcodeState.templates.size} TEMPLATES")
        Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF252525)))
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(10.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
            modifier = Modifier.height(250.dp),
        ) {
            items(ExcodeState.templates) { template ->
                TemplateCard(
                    template = template,
                    selected = state.template == template.id,
                    onClick = { state.template = template.id },
                )
            }
        }
    }
}

@Composable
private fun TemplateCard(template: Template, selected: Boolean, onClick: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(ExcodeShape11)
            .background(Excode.card)
            .border(1.dp, if (selected) Color(0xFF3A3A3A) else Color(0xFF292929), ExcodeShape11)
            .clickable(onClick = onClick)
            .padding(start = 11.dp, end = 11.dp, top = 11.dp, bottom = 9.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        BrandMark(template.id, 26)
        Text(
            template.name,
            style = ExcodeType.label.copy(fontSize = 13.sp),
            color = Excode.fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp),
        )
        Text(
            template.desc.uppercase(),
            style = ExcodeType.monoText.copy(fontSize = 9.5.sp, letterSpacing = 0.5.sp),
            color = Color(0xFF777777),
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
            Text("Use existing CLI session", style = ExcodeType.action, color = Excode.fg)
            Text(
                "Skip API key · already signed in on the local Exelyn Shell",
                style = ExcodeType.caption,
                color = Excode.muted,
            )
        }
        Glyph("chevron-right", Excode.subtle, 14)
    }
}

@Composable
private fun ProviderPanel(state: ExcodeState) {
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
        PanelHeading("02", "SELECT PROVIDER & API KEY", "${providers.size} AVAILABLE")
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
                        Text("Search providers...", style = ExcodeType.caption.copy(fontSize = 11.5.sp), color = Excode.subtle)
                    }
                    inner()
                },
            )
            Text("/", style = ExcodeType.monoText.copy(fontSize = 10.sp), color = Color(0xFF5C5C5C))
        }
        Column(Modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, bottom = 10.dp)) {
            providers.forEach { provider ->
                ProviderRow(provider, state.provider == provider.id) {
                    state.provider = if (state.provider == provider.id) null else provider.id
                }
            }
        }
    }
}

@Composable
private fun ProviderRow(provider: Provider, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 1.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) Color(0x10FFFFFF) else Color.Transparent)
            .border(1.dp, if (selected) Color(0xFF2E2E2E) else Color(0x0DFFFFFF), RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        BrandMark(provider.id, 20)
        Text(
            provider.label,
            style = ExcodeType.action,
            color = if (selected) Excode.fg else Color(0xFFD6D6D6),
            modifier = Modifier.weight(1f),
            maxLines = 1,
        )
        Text(
            if (provider.local) "LOCAL" else "API",
            style = ExcodeType.monoText.copy(fontSize = 8.sp, letterSpacing = 0.5.sp),
            color = Color(0xFF5C5C5C),
        )
        if (selected) Glyph("check", Excode.green, 13)
    }
}

@Composable
private fun Footer(state: ExcodeState, onBack: () -> Unit, onDone: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            "Skip for now",
            style = ExcodeType.caption,
            color = Excode.muted,
            modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onDone).padding(6.dp),
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NavButton(
                label = "Back",
                primary = false,
                leading = "arrow-left",
                onClick = {
                    if (state.step == 2) state.step = 1 else onBack()
                },
            )
            NavButton(
                label = "Enter ExCode",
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

@Composable
private fun BrandMark(id: String, size: Int) {
    val res = brandDrawables[id]
    if (res != null) {
        Image(
            painter = painterResource(res),
            contentDescription = null,
            modifier = Modifier.size(size.dp),
        )
    } else {
        Box(Modifier.size(size.dp), contentAlignment = Alignment.Center) { Glyph("cpu", Excode.muted, size) }
    }
}

private val ExcodeShape11 = RoundedCornerShape(11.dp)
