package com.exelyn.excode.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.exelyn.excode.ui.theme.Excode
import com.exelyn.excode.ui.theme.ExcodeType
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Model output, rendered the way the reference does it: one markdown pass, a
 * small tokenizer per language, and no HTML. Fenced blocks become the same card
 * the editor uses for agent patches, so code reads with syntax colour instead
 * of as a wall of monospace.
 */
private val Palette = mapOf(
    "kw" to Color(0xFFF085AD),
    "str" to Color(0xFF7CCF8A),
    "num" to Color(0xFF85B4FF),
    "fn" to Color(0xFFBF9BF7),
    "type" to Color(0xFF7FB6FF),
    "meta" to Color(0xFFD6A3F0),
    "op" to Color(0xFFD78BB4),
    "punc" to Color(0xFF8A8F98),
    "key" to Color(0xFF9DC0FF),
    "com" to Color(0xFF6D737D),
)

private val Plain = Color(0xFFD7DAE0)

private data class Token(val text: String, val cls: String = "")

data class Fence(
    val start: Int,
    val end: Int,
    val lang: String,
    val file: String,
    val code: String,
)

private val FENCE = Regex("^(\\s*)(`{3,}|~{3,})[ \\t]*([^\\n]*)$")
private val KEYWORDS_LYN = Regex("^(fn|let|mut|const|if|else|elif|for|in|while|loop|match|case|return|break|continue|import|from|as|export|module|struct|enum|trait|impl|use|pub|self|true|false|nil|and|or|not|try|catch|throw|spawn|await|yield)$")
private val TYPES_LYN = Regex("^(i8|i16|i32|i64|u8|u16|u32|u64|f32|f64|bool|str|char|byte|void|any|list|map|set|option|result|ptr|Task|Channel)$")
private val META_LYN = Regex("^(async|unsafe|inline|extern|comptime|static)$")
private val KEYWORDS_JS = Regex("^(const|let|var|function|return|if|else|for|while|do|switch|case|break|continue|new|class|extends|super|this|import|export|from|default|async|await|try|catch|finally|throw|typeof|instanceof|in|of|delete|void|yield|static|get|set)$")
private val TYPES_JS = Regex("^(true|false|null|undefined|NaN|Infinity)$")
private val META_JS = Regex("^(window|document|console|Math|JSON|Object|Array|Promise|Map|Set)$")
private val KEYWORDS_PY = Regex("^(def|class|return|if|elif|else|for|while|import|from|as|with|try|except|finally|raise|yield|lambda|pass|break|continue|global|nonlocal|assert|del|in|is|not|and|or|async|await)$")
private val TYPES_PY = Regex("^(True|False|None|int|str|float|bool|list|dict|set|tuple|bytes)$")
private val META_PY = Regex("^(self|cls|print|len|range|open|super)$")
private val KEYWORDS_SH = Regex("^(if|then|else|elif|fi|for|while|do|done|case|esac|function|return|export|local|source|set|unset|read|exit)$")
private val KEYWORDS_SQL = Regex("^(select|from|where|group|order|by|having|limit|offset|join|left|right|inner|outer|full|on|as|and|or|not|null|insert|into|values|update|set|delete|create|table|index|drop|alter|add|column|distinct|case|when|then|else|end|union|all|primary|key|foreign|references|default|asc|desc|conflict|do|nothing|returning)$", RegexOption.IGNORE_CASE)
private val TYPES_SQL = Regex("^(int|integer|bigint|text|varchar|char|boolean|bool|timestamp|date|numeric|serial|uuid|json|jsonb)$", RegexOption.IGNORE_CASE)
private val KEYWORDS_YAML = Regex("^(true|false|null|yes|no|on|off)$", RegexOption.IGNORE_CASE)

private val ALIASES = mapOf(
    "lyn" to "lyn", "javascript" to "js", "js" to "js", "jsx" to "js", "ts" to "js",
    "typescript" to "js", "tsx" to "js", "json" to "json", "jsonc" to "json",
    "python" to "py", "py" to "py", "sh" to "sh", "bash" to "sh", "shell" to "sh",
    "zsh" to "sh", "console" to "sh", "html" to "html", "css" to "css", "diff" to "diff",
    "patch" to "diff", "sql" to "sql", "postgres" to "sql", "postgresql" to "sql",
    "sqlite" to "sql", "mysql" to "sql", "yaml" to "yaml", "yml" to "yaml",
    "toml" to "toml", "ini" to "toml",
)

fun guessLang(code: String): String {
    val text = code.trim()
    if (text.isEmpty()) return ""
    val tests = listOf(
        "json" to Regex("^\\s*\\{\\s*\""),
        "html" to Regex("<(!doctype|html|div|span|head|body|script|style)\\b", RegexOption.IGNORE_CASE),
        "py" to Regex("(?m)^\\s*(def|class)\\s+\\w+|^\\s*(import|from)\\s+[\\w.]+"),
        "lyn" to Regex("\\bfn\\s+\\w+\\s*\\(|\\blet\\s+mut\\b|\\bimport\\s+\\w+::"),
        "js" to Regex("\\b(const|let|var|function)\\s+\\w+|=>|\\bconsole\\."),
        "sql" to Regex("(?im)^\\s*(select|insert into|update|delete from|create table)\\b"),
        "sh" to Regex("(?m)^\\s*(#!\\/|\\$)"),
    )
    return tests.firstOrNull { it.second.containsMatchIn(text) }?.first ?: ""
}

fun scanFences(text: String): List<Fence> {
    val lines = text.split("\n")
    val found = mutableListOf<Fence>()
    var i = 0
    while (i < lines.size) {
        val open = FENCE.find(lines[i])
        if (open == null) {
            i += 1
            continue
        }
        val indent = open.groupValues[1].length
        val marker = open.groupValues[2]
        val close = Regex("^\\s*${Regex.escape(marker[0].toString())}{${marker.length},}\\s*$")
        val start = i
        i += 1
        val body = mutableListOf<String>()
        while (i < lines.size && !close.matches(lines[i])) {
            var strip = 0
            while (strip < indent && lines[i].getOrNull(strip) == ' ') strip += 1
            body += lines[i].drop(strip)
            i += 1
        }
        if (i < lines.size) i += 1
        val parts = open.groupValues[3].trim().split(" ").filter { it.isNotBlank() }
        val file = parts.firstOrNull { it.contains("/") || it.contains(".") || it.contains("\\") } ?: ""
        val lang = parts.firstOrNull { it != file } ?: ""
        found += Fence(start, i, lang, file, body.joinToString("\n"))
    }
    return found
}

private fun tokenize(code: String, rawLang: String): List<Token> {
    val lang = ALIASES[rawLang.lowercase()] ?: ""
    if (lang.isEmpty() || lang == "text") return listOf(Token(code))
    val out = mutableListOf<Token>()
    var i = 0
    fun push(text: String, cls: String = "") {
        if (text.isNotEmpty()) out += Token(text, cls)
    }
    while (i < code.length) {
        val rest = code.substring(i)
        val ch = code[i]
        var m: MatchResult?

        if (lang == "json") {
            m = Regex("^\"[^\"\\n]*\"(?=\\s*:)").find(rest)
            if (m != null) {
                push(m.value, "key"); i += m.value.length; continue
            }
            m = Regex("^\"[^\"\\n]*\"").find(rest)
            if (m != null) {
                push(m.value, "str"); i += m.value.length; continue
            }
            m = Regex("^-?\\d+(\\.\\d+)?([eE][+-]?\\d+)?").find(rest)
            if (m != null) {
                push(m.value, "num"); i += m.value.length; continue
            }
            m = Regex("^(true|false|null)").find(rest)
            if (m != null) {
                push(m.value, "kw"); i += m.value.length; continue
            }
            push(ch.toString(), "punc"); i += 1; continue
        }

        val hashStyle = lang == "sh" || lang == "py" || lang == "yaml" || lang == "toml" || lang == "sql"
        m = Regex("^//[^\\n]*").find(rest)
            ?: (if (hashStyle) Regex("^#[^\\n]*").find(rest) else null)
            ?: (if (lang == "sql") Regex("^--[^\\n]*").find(rest) else null)
        if (m != null) {
            push(m.value, "com"); i += m.value.length; continue
        }
        m = Regex("^/\\*[\\s\\S]*?\\*/").find(rest)
        if (m != null) {
            push(m.value, "com"); i += m.value.length; continue
        }
        if (lang == "html") {
            m = Regex("^<!--[\\s\\S]*?-->").find(rest)
            if (m != null) {
                push(m.value, "com"); i += m.value.length; continue
            }
        }
        m = Regex("^\"(?:[^\"\\\\\\n]|\\\\.)*\"?|^'(?:[^'\\\\\\n]|\\\\.)*'?|^`(?:[^`\\\\]|\\\\.)*`?").find(rest)
        if (m != null) {
            push(m.value, "str"); i += m.value.length; continue
        }
        if (lang == "yaml") {
            m = Regex("^[ \\t]*[\\w.\\/-]+(?=\\s*:)").find(rest)
            if (m != null) {
                push(m.value, "key"); i += m.value.length; continue
            }
        }
        m = Regex("^\\d[\\w.]*(\\.\\d+)?").find(rest)
        if (m != null) {
            push(m.value, "num"); i += m.value.length; continue
        }
        m = Regex("^[A-Za-z_$][\\w$]*").find(rest)
        if (m != null) {
            val word = m.value
            val atCommand = lang == "sh" && Regex("(^|[\\n;|&(])\\s*$").containsMatchIn(code.substring(0, i))
            val cls = when {
                isKeyword(lang, word) -> "kw"
                isType(lang, word) -> "type"
                isMeta(lang, word) -> "meta"
                atCommand -> "fn"
                code.getOrNull(i + word.length) == '(' -> "fn"
                else -> ""
            }
            push(word, cls)
            i += word.length
            continue
        }
        m = Regex("^(=>|->|::|==|!=|<=|>=|&&|\\|\\||\\+=|-=|\\*=|\\/=|\\?\\?|\\?\\.)").find(rest)
        if (m != null) {
            push(m.value, "op"); i += m.value.length; continue
        }
        if ("{}()[];,:=".contains(ch)) {
            push(ch.toString(), "punc"); i += 1; continue
        }
        push(ch.toString()); i += 1
    }
    return out
}

private fun isKeyword(lang: String, word: String): Boolean = when (lang) {
    "lyn" -> KEYWORDS_LYN.matches(word)
    "js" -> KEYWORDS_JS.matches(word)
    "py" -> KEYWORDS_PY.matches(word)
    "sh" -> KEYWORDS_SH.matches(word)
    "sql" -> KEYWORDS_SQL.matches(word)
    "yaml" -> KEYWORDS_YAML.matches(word)
    "toml" -> word == "true" || word == "false"
    else -> false
}

private fun isType(lang: String, word: String): Boolean = when (lang) {
    "lyn" -> TYPES_LYN.matches(word)
    "js" -> TYPES_JS.matches(word)
    "py" -> TYPES_PY.matches(word)
    "sql" -> TYPES_SQL.matches(word)
    "sh" -> Regex("^-{1,2}[a-zA-Z][\\w-]*$").matches(word)
    else -> false
}

private fun isMeta(lang: String, word: String): Boolean = when (lang) {
    "lyn" -> META_LYN.matches(word)
    "js" -> META_JS.matches(word)
    "py" -> META_PY.matches(word)
    else -> false
}

fun highlighted(code: String, lang: String): AnnotatedString = buildAnnotatedString {
    val resolved = ALIASES[lang.lowercase()] ?: guessLang(code)
    if (resolved == "diff") {
        val lines = code.split("\n")
        lines.forEachIndexed { index, line ->
            val colour = when {
                line.startsWith("+") -> Color(0xFF7ECB8F)
                line.startsWith("-") -> Color(0xFFE08A8A)
                line.startsWith("@@") -> Color(0xFF85B4FF)
                else -> Plain
            }
            withStyle(SpanStyle(color = colour)) { append(line.ifEmpty { " " }) }
            if (index < lines.lastIndex) append("\n")
        }
        return@buildAnnotatedString
    }
    tokenize(code, resolved).forEach { token ->
        val colour = Palette[token.cls]
        if (colour == null) append(token.text) else withStyle(SpanStyle(color = colour)) { append(token.text) }
    }
}

private val INLINE = Regex("(`[^`]+`)|(\\*\\*[^*]+\\*\\*)|(\\*[^*\\n]+\\*)|(\\[[^\\]]+\\]\\((https?://[^)\\s]+)\\))|(https?://[^\\s<>)]+)")

fun inlineMarkup(text: String): AnnotatedString = buildAnnotatedString {
    var last = 0
    INLINE.findAll(text).forEach { match ->
        if (match.range.first > last) append(text.substring(last, match.range.first))
        val chunk = match.value
        when {
            match.groupValues[1].isNotEmpty() -> withStyle(
                SpanStyle(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    color = Color(0xFFD6D6D6),
                    background = Color(0xFF171717),
                )
            ) { append(chunk.substring(1, chunk.length - 1)) }
            match.groupValues[2].isNotEmpty() -> withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) {
                append(chunk.substring(2, chunk.length - 2))
            }
            match.groupValues[3].isNotEmpty() -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                append(chunk.substring(1, chunk.length - 1))
            }
            match.groupValues[4].isNotEmpty() -> withStyle(
                SpanStyle(color = Color(0xFF8AB4F8), textDecoration = TextDecoration.Underline)
            ) { append(match.groupValues[4]) }
            else -> withStyle(
                SpanStyle(color = Color(0xFF8AB4F8), textDecoration = TextDecoration.Underline)
            ) { append(chunk) }
        }
        last = match.range.last + 1
    }
    if (last < text.length) append(text.substring(last))
}

private sealed interface Block {
    data class Prose(val text: String) : Block
    data class Code(val lang: String, val file: String, val code: String) : Block
}

private fun splitBlocks(text: String, fences: List<Fence>): List<Block> {
    if (fences.isEmpty()) return listOf(Block.Prose(text.trim()))
    val lines = text.split("\n")
    val byStart = fences.associateBy { it.start }
    val out = mutableListOf<Block>()
    val prose = mutableListOf<String>()
    fun flush() {
        val joined = prose.joinToString("\n").trim()
        if (joined.isNotEmpty()) out += Block.Prose(joined)
        prose.clear()
    }
    var i = 0
    while (i < lines.size) {
        val fence = byStart[i]
        if (fence != null) {
            flush()
            out += Block.Code(fence.lang, fence.file, fence.code.replace(Regex("\\n$"), ""))
            i = fence.end
            continue
        }
        prose += lines[i]
        i += 1
    }
    flush()
    return out
}

/** Full markdown body: fenced code with syntax colour, plus the prose around it. */
@Composable
fun Markdown(text: String, modifier: Modifier = Modifier) {
    val fences = remember(text) { scanFences(text) }
    val blocks = remember(text, fences) { splitBlocks(text, fences) }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        blocks.forEach { block ->
            when (block) {
                is Block.Code -> CodeBlock(block)
                is Block.Prose -> Prose(block.text)
            }
        }
    }
}

@Composable
private fun Prose(text: String) {
    val lines = text.split("\n")
    val heading = Regex("^(#{1,4})\\s+(.*)$")
    val bullet = Regex("^(\\s*)([-*+]|\\d+\\.)\\s+(.*)$")
    val quote = Regex("^>\\s?(.*)$")
    var i = 0
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        while (i < lines.size) {
            val line = lines[i]
            if (line.isBlank()) {
                i += 1
                continue
            }
            val head = heading.find(line)
            if (head != null) {
                Text(
                    inlineMarkup(head.groupValues[2]),
                    style = bodyStyle().copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = if (head.groupValues[1].length <= 2) 15.sp else 13.5.sp,
                    ),
                    color = Excode.fg,
                )
                i += 1
                continue
            }
            if (quote.matches(line)) {
                val body = mutableListOf<String>()
                while (i < lines.size && quote.matches(lines[i])) {
                    body += quote.find(lines[i])!!.groupValues[1]
                    i += 1
                }
                Row(Modifier.fillMaxWidth()) {
                    Box(
                        Modifier
                            .padding(end = 10.dp)
                            .size(width = 2.dp, height = (18 * body.size).dp)
                            .background(Color(0xFF2A2A2A)),
                    )
                    Text(inlineMarkup(body.joinToString("\n")), style = bodyStyle(), color = Excode.muted)
                }
                continue
            }
            if (bullet.matches(line)) {
                val items = mutableListOf<String>()
                val ordered = Regex("^\\s*\\d+\\.\\s+").containsMatchIn(line)
                while (i < lines.size && bullet.matches(lines[i])) {
                    items += bullet.find(lines[i])!!.groupValues[3]
                    i += 1
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    items.forEachIndexed { index, item ->
                        Row(Modifier.fillMaxWidth()) {
                            Text(
                                if (ordered) "${index + 1}." else "\u2022",
                                style = bodyStyle(),
                                color = Excode.muted,
                                modifier = Modifier.padding(end = 7.dp),
                            )
                            Text(inlineMarkup(item), style = bodyStyle(), color = Excode.fg)
                        }
                    }
                }
                continue
            }
            val para = mutableListOf(line)
            i += 1
            while (i < lines.size && lines[i].isNotBlank() && !heading.containsMatchIn(lines[i]) &&
                !quote.matches(lines[i]) && !bullet.matches(lines[i])
            ) {
                para += lines[i]
                i += 1
            }
            Text(inlineMarkup(para.joinToString("\n")), style = bodyStyle(), color = Excode.fg)
        }
    }
}

private fun bodyStyle() = ExcodeType.body.copy(fontSize = 13.5.sp, lineHeight = 22.sp)

@Composable
private fun CodeBlock(block: Block.Code) {
    var copied by remember(block.code) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val lang = (block.lang.ifBlank { guessLang(block.code) }).lowercase()
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF0A0A0A))
            .border(1.dp, Color(0xFF202020), RoundedCornerShape(10.dp)),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .background(Color(0xFF101010))
                .padding(start = 11.dp, end = 8.dp, top = 5.dp, bottom = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                lang.ifBlank { "text" },
                style = ExcodeType.monoText.copy(fontSize = 10.sp, letterSpacing = 0.8.sp),
                color = Excode.subtle,
            )
            Text(
                block.file,
                style = ExcodeType.monoText.copy(fontSize = 10.5.sp),
                color = Color(0xFF8E8E8E),
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )
            Text(
                if (copied) "Copied" else "Copy",
                style = ExcodeType.caption.copy(fontSize = 10.5.sp),
                color = Excode.muted,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFF161616))
                    .border(1.dp, Color(0xFF262626), RoundedCornerShape(6.dp))
                    .clickable {
                        clipboard.setText(AnnotatedString(block.code))
                        copied = true
                        scope.launch {
                            delay(1400)
                            copied = false
                        }
                    }
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF1C1C1C)))
        Box(
            Modifier
                .fillMaxWidth()
                .heightIn(max = 360.dp)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 11.dp),
        ) {
            Text(
                highlighted(block.code, lang),
                style = ExcodeType.monoText.copy(fontSize = 11.5.sp, lineHeight = 18.sp),
                color = Plain,
                softWrap = false,
            )
        }
    }
}
