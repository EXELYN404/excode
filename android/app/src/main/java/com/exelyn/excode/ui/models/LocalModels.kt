package com.exelyn.excode.ui.models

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
import com.exelyn.excode.ui.theme.Excode
import com.exelyn.excode.ui.theme.ExcodeType
import com.exelyn.excode.ui.ux.Glyph

enum class QuantState { Missing, Downloading, Verifying, Installed, Running, Paused }

class LocalQuant(
    val quant: String,
    val sizeMb: Int,
    state: QuantState,
    progress: Float = 0f,
    rateMbps: Float = 0f,
) {
    var state by mutableStateOf(state)
    var progress by mutableStateOf(progress)
    var rateMbps by mutableStateOf(rateMbps)

    val sizeLabel: String get() = formatMb(sizeMb)
}

class LocalModel(
    val id: String,
    val name: String,
    val vendor: String,
    val params: String,
    val contextK: Int,
    val license: String,
    val note: String = "",
    val quants: List<LocalQuant>,
) {
    var selectedQuant by mutableStateOf(quants.first().quant)

    fun variant(): LocalQuant = quants.firstOrNull { it.quant == selectedQuant } ?: quants.first()
    val sizeMb: Int get() = variant().sizeMb
}

/** Models the engine serves from this device, with the state of each build. */
object LocalModelCatalog {
    const val runtimePort = 11434

    val models = listOf(
        LocalModel(
            id = "qwen2.5-0.5b",
            name = "Qwen2.5 0.5B Instruct",
            vendor = "Qwen",
            params = "0.5B",
            contextK = 32,
            license = "Apache-2.0",
            note = "Quickest replies. Short edits, explanations and shell commands.",
            quants = listOf(
                LocalQuant("Q4_K_M", 469, QuantState.Missing),
                LocalQuant("Q8_0", 644, QuantState.Missing),
            ),
        ),
        LocalModel(
            id = "qwen3-0.6b",
            name = "Qwen3 0.6B",
            vendor = "Qwen",
            params = "0.6B",
            contextK = 32,
            license = "Apache-2.0",
            note = "Small and quick. Fits short edits, explanations and shell help.",
            quants = listOf(
                LocalQuant("Q4_K_M", 378, QuantState.Missing),
                LocalQuant("Q8_0", 610, QuantState.Missing),
            ),
        ),
        LocalModel(
            id = "lfm2.5-1.2b",
            name = "LFM2.5 1.2B Instruct",
            vendor = "Liquid AI",
            params = "1.2B",
            contextK = 32,
            license = "LFM Open License v1.0",
            note = "Stronger reasoning for multi-file work. Non-commercial terms apply.",
            quants = listOf(
                LocalQuant("Q4_K_M", 697, QuantState.Missing),
                LocalQuant("Q8_0", 1189, QuantState.Missing),
            ),
        ),
        LocalModel(
            id = "qwen2.5-1.5b",
            name = "Qwen2.5 1.5B Instruct",
            vendor = "Qwen",
            params = "1.5B",
            contextK = 32,
            license = "Apache-2.0",
            note = "Balanced reasoning across a few files at a time.",
            quants = listOf(
                LocalQuant("Q4_K_M", 1066, QuantState.Installed),
                LocalQuant("Q8_0", 1807, QuantState.Missing),
            ),
        ),
        LocalModel(
            id = "qwen3-1.7b",
            name = "Qwen3 1.7B",
            vendor = "Qwen",
            params = "1.7B",
            contextK = 32,
            license = "Apache-2.0",
            note = "Multi-step edits with a visible reasoning pass.",
            quants = listOf(
                LocalQuant("Q4_K_M", 1056, QuantState.Downloading, progress = 0.62f, rateMbps = 12.4f),
                LocalQuant("Q8_0", 1750, QuantState.Missing),
            ),
        ),
    )

    fun installedMb(): Int = models.sumOf { model ->
        model.quants.filter { it.state == QuantState.Installed || it.state == QuantState.Running }
            .sumOf { it.sizeMb }
    }

    fun running(): LocalModel? = models.firstOrNull { model -> model.quants.any { it.state == QuantState.Running } }
}

fun formatMb(mb: Int): String =
    if (mb >= 1024) "${oneDecimal(mb / 1024f)} GB" else "$mb MB"

fun oneDecimal(value: Float): String {
    val scaled = kotlin.math.round(value * 10f).toInt()
    return "${scaled / 10}.${scaled % 10}"
}

@Composable
fun LocalModelsSection(
    models: List<LocalModel>,
    usedMb: Int,
    onInstall: (LocalModel, LocalQuant) -> Unit,
    onRun: (LocalModel, LocalQuant) -> Unit,
    onStop: (LocalModel, LocalQuant) -> Unit,
    onRemove: (LocalModel, LocalQuant) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("ON THIS DEVICE", style = ExcodeType.eyebrow, color = Color(0xFF777777), modifier = Modifier.weight(1f))
            Text("${formatMb(usedMb)} on disk", style = ExcodeType.monoText.copy(fontSize = 9.sp), color = Color(0xFF5C5C5C))
        }
        models.forEach { model -> LocalModelCard(model, onInstall, onRun, onStop, onRemove) }
        if (models.any { model -> model.quants.any { it.state == QuantState.Running } }) {
            Row(
                Modifier.fillMaxWidth().padding(top = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(Modifier.size(5.dp).clip(RoundedCornerShape(percent = 50)).background(Excode.green))
                Text(
                    "Local runtime on port ${LocalModelCatalog.runtimePort}",
                    style = ExcodeType.caption.copy(fontSize = 10.5.sp),
                    color = Color(0xFF8A8A8A),
                )
            }
        }
    }
}

@Composable
private fun LocalModelCard(
    model: LocalModel,
    onInstall: (LocalModel, LocalQuant) -> Unit,
    onRun: (LocalModel, LocalQuant) -> Unit,
    onStop: (LocalModel, LocalQuant) -> Unit,
    onRemove: (LocalModel, LocalQuant) -> Unit,
) {
    val variant = model.variant()
    var open by remember(model.id) { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0x06FFFFFF))
            .border(1.dp, Color(0xFF1E1E1E), RoundedCornerShape(10.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            Box(
                Modifier.size(24.dp).clip(RoundedCornerShape(6.dp)).background(Color(0x14FFFFFF)),
                contentAlignment = Alignment.Center,
            ) { Glyph("cpu", Excode.fg, 13) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        model.name,
                        style = ExcodeType.action.copy(fontWeight = FontWeight.SemiBold, fontSize = 12.sp),
                        color = Excode.fg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Text(model.vendor, style = ExcodeType.monoText.copy(fontSize = 9.sp), color = Color(0xFF5C5C5C))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(model.params, "${model.contextK}k ctx", variant.sizeLabel, model.license).forEach { stat ->
                        Text(stat, style = ExcodeType.monoText.copy(fontSize = 9.sp), color = Color(0xFF777777))
                    }
                }
            }
            if (model.quants.size > 1) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    model.quants.forEach { q ->
                        val on = q.quant == model.selectedQuant
                        Text(
                            q.quant,
                            style = ExcodeType.monoText.copy(fontSize = 9.sp),
                            color = if (on) Excode.base else Color(0xFFBBBBBB),
                            modifier = Modifier
                                .clip(RoundedCornerShape(5.dp))
                                .background(if (on) Color(0xFFEDEDED) else Color(0x0FFFFFFF))
                                .clickable { model.selectedQuant = q.quant }
                                .padding(horizontal = 5.dp, vertical = 2.dp),
                        )
                    }
                }
            } else {
                Text(variant.quant, style = ExcodeType.monoText.copy(fontSize = 9.sp), color = Color(0xFF777777))
            }
        }

        if (model.note.isNotEmpty()) {
            Text(model.note, style = ExcodeType.caption.copy(fontSize = 10.5.sp), color = Color(0xFF777777))
        }

        val active = variant.state == QuantState.Downloading || variant.state == QuantState.Verifying
        if (active || variant.state == QuantState.Paused) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)).background(Color(0xFF262626))) {
                    Box(
                        Modifier
                            .fillMaxWidth(if (variant.state == QuantState.Verifying) 1f else variant.progress.coerceIn(0f, 1f))
                            .height(3.dp)
                            .background(if (active) Excode.fg else Color(0xFF5C5C5C)),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (variant.state == QuantState.Verifying) {
                        Text("Verifying checksum", style = ExcodeType.monoText.copy(fontSize = 9.5.sp), color = Excode.fg)
                    } else {
                        Text("${(variant.progress * 100).toInt()}%", style = ExcodeType.monoText.copy(fontSize = 9.5.sp), color = Excode.fg)
                        Text(
                            "${formatMb((variant.sizeMb * variant.progress).toInt())} of ${variant.sizeLabel}",
                            style = ExcodeType.monoText.copy(fontSize = 9.5.sp),
                            color = Color(0xFF777777),
                        )
                        if (variant.rateMbps > 0f) {
                            Text(
                                "${oneDecimal(variant.rateMbps)} MB/s",
                                style = ExcodeType.monoText.copy(fontSize = 9.5.sp),
                                color = Color(0xFF777777),
                            )
                            val left = ((1f - variant.progress) * variant.sizeMb / variant.rateMbps).toInt()
                            if (left > 0) {
                                Text(
                                    "${left}s left",
                                    style = ExcodeType.monoText.copy(fontSize = 9.5.sp),
                                    color = Color(0xFF777777),
                                )
                            }
                        }
                    }
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (variant.state == QuantState.Running) {
                Text(
                    "In use",
                    style = ExcodeType.caption.copy(fontSize = 9.5.sp),
                    color = Excode.green,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(Excode.green.copy(alpha = 0.14f))
                        .padding(horizontal = 5.dp, vertical = 1.dp),
                )
            }
            Text(
                when (variant.state) {
                    QuantState.Installed -> "Installed \u00B7 loads on demand"
                    QuantState.Running -> "Serving on port ${LocalModelCatalog.runtimePort}"
                    QuantState.Downloading -> "Downloads in the background"
                    QuantState.Paused -> "Paused \u00B7 resume anytime"
                    QuantState.Verifying -> "Verifying the file byte for byte"
                    QuantState.Missing -> "Downloads once, then runs offline"
                },
                style = ExcodeType.caption.copy(fontSize = 10.sp),
                color = Color(0xFF777777),
                modifier = Modifier.weight(1f),
            )
            when (variant.state) {
                QuantState.Installed -> SmallButton("Run", primary = true) { onRun(model, variant) }
                QuantState.Running -> SmallButton("Stop", primary = false) { onStop(model, variant) }
                QuantState.Downloading -> SmallButton("Pause", primary = false) { variant.state = QuantState.Paused }
                QuantState.Paused -> SmallButton("Resume", primary = true) { variant.state = QuantState.Downloading }
                QuantState.Verifying -> Unit
                QuantState.Missing -> SmallButton("Install", primary = true) { onInstall(model, variant) }
            }
            Box(
                Modifier.size(24.dp).clip(RoundedCornerShape(6.dp)).clickable { open = !open },
                contentAlignment = Alignment.Center,
            ) { Text("\u22EF", style = ExcodeType.action, color = Color(0xFFBBBBBB)) }
        }

        if (open) {
            Text(
                if (variant.state == QuantState.Installed || variant.state == QuantState.Running) {
                    "Remove \u00B7 frees ${variant.sizeLabel}"
                } else {
                    "Remove from queue"
                },
                style = ExcodeType.caption.copy(fontSize = 10.5.sp),
                color = Color(0xFFE06C6C),
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable {
                        onRemove(model, variant)
                        open = false
                    }
                    .padding(horizontal = 6.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun SmallButton(label: String, primary: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .height(26.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(if (primary) Color(0xFFEDEDED) else Color(0x0FFFFFFF))
            .border(1.dp, if (primary) Color(0xFFEDEDED) else Excode.line, RoundedCornerShape(7.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = ExcodeType.caption.copy(fontSize = 10.5.sp, color = if (primary) Excode.base else Excode.fg))
    }
}
