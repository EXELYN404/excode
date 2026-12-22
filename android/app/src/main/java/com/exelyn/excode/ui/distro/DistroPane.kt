package com.exelyn.excode.ui.distro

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.unit.dp
import com.exelyn.excode.core.CoreBridge
import com.exelyn.excode.ui.shell.Glyph
import com.exelyn.excode.ui.shell.GlyphKind
import com.exelyn.excode.ui.shell.Hairline
import com.exelyn.excode.ui.theme.Excode
import com.exelyn.excode.ui.theme.ExcodeType

private data class Pkg(val name: String, val version: String, val group: String, val size: String, var installed: Boolean)

private val catalogue = listOf(
    Pkg("ash", "1.36", "runtime", "112 KB", true),
    Pkg("coreutils-static", "9.5", "runtime", "1.4 MB", true),
    Pkg("busybox-extras", "1.37", "runtime", "620 KB", true),
    Pkg("lyn", "0.1.0", "toolchain", "8.2 MB", true),
    Pkg("lyn-lsp", "0.1.0", "toolchain", "3.1 MB", false),
    Pkg("git", "2.47", "util", "6.8 MB", false),
    Pkg("ripgrep", "14.1", "util", "1.2 MB", false),
    Pkg("fd", "10.2", "util", "890 KB", false),
)

@Composable
fun DistroPane(core: CoreBridge, onDismiss: () -> Unit) {
    var packages by remember { mutableStateOf(catalogue) }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.6f))
            .clickable(onClick = onDismiss),
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .padding(top = 56.dp)
                .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                .background(Excode.base)
                .navigationBarsPadding()
                .clickable(enabled = false) {},
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Glyph(GlyphKind.Package, Excode.purple, 17)
                Column(Modifier.weight(1f)) {
                    Text("Exelyn Userspace", style = ExcodeType.title.copy(color = Excode.fg))
                    Text("aarch64 \u00B7 34 MB \u00B7 ash 1.36", style = ExcodeType.caption.copy(color = Excode.subtle))
                }
                Text(
                    "Close",
                    style = ExcodeType.caption.copy(color = Excode.muted),
                    modifier = Modifier.clickable(onClick = onDismiss).padding(6.dp),
                )
            }
            Hairline()
            LazyColumn(Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 8.dp)) {
                items(packages) { pkg ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Column(Modifier.weight(1f)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(pkg.name, style = ExcodeType.codeSmall.copy(color = Excode.fg))
                                Text(pkg.version, style = ExcodeType.caption.copy(color = Excode.subtle))
                            }
                            Text("${pkg.group} \u00B7 ${pkg.size}", style = ExcodeType.caption.copy(color = Excode.subtle))
                        }
                        val bg = if (pkg.installed) Excode.hover else Excode.green.copy(alpha = 0.16f)
                        val fg = if (pkg.installed) Excode.subtle else Excode.green
                        Box(
                            Modifier
                                .height(30.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .background(bg)
                                .border(1.dp, if (pkg.installed) Color.Transparent else Excode.green.copy(alpha = 0.4f), RoundedCornerShape(7.dp))
                                .clickable {
                                    packages = packages.map { if (it.name == pkg.name) it.copy(installed = true) else it }
                                }
                                .padding(horizontal = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(if (pkg.installed) "Installed" else "Install", style = ExcodeType.caption.copy(color = fg))
                        }
                    }
                    Hairline(Excode.lineSoft)
                }
            }
        }
    }
}
