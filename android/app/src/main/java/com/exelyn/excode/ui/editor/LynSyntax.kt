package com.exelyn.excode.ui.editor

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import com.exelyn.excode.ui.theme.Excode

/** Token model shared by the highlighter and the completion index. */
enum class LynToken { Keyword, Type, Function, Constant, String, Number, Comment, Attribute, Operator, Plain }

data class Span(val start: Int, val end: Int, val token: LynToken)

object LynSyntax {
    val keywords = setOf(
        "mod", "use", "pub", "fn", "let", "mut", "struct", "enum", "impl", "trait",
        "match", "if", "else", "while", "for", "in", "return", "break", "continue",
        "defer", "async", "await", "type", "const", "extern", "unsafe", "as", "loop",
    )

    val types = setOf(
        "i8", "i16", "i32", "i64", "isize", "u8", "u16", "u32", "u64", "usize",
        "f32", "f64", "bool", "str", "bytes", "void", "Result", "Option", "Vec",
        "Map", "Slice", "Region", "Self", "Ok", "Err", "Some", "None", "true", "false",
    )

    val constants = setOf("self", "Self", "MAX_FRAME", "READ_CHUNK", "VERSION")

    fun colorOf(token: LynToken): Color = when (token) {
        LynToken.Keyword -> Excode.keyword
        LynToken.Type -> Excode.type
        LynToken.Function -> Excode.function
        LynToken.Constant -> Excode.constant
        LynToken.String -> Excode.string
        LynToken.Number -> Excode.number
        LynToken.Comment -> Excode.comment
        LynToken.Attribute -> Excode.attribute
        LynToken.Operator -> Excode.operator
        LynToken.Plain -> Excode.fg
    }

    fun tokenize(source: String): List<Span> {
        val spans = ArrayList<Span>(source.length / 5)
        var i = 0
        while (i < source.length) {
            val c = source[i]
            when {
                c == '/' && i + 1 < source.length && source[i + 1] == '/' -> {
                    var end = source.indexOf('\n', i).let { if (it < 0) source.length else it }
                    spans += Span(i, end, LynToken.Comment)
                    i = end
                }
                c == '"' -> {
                    var end = i + 1
                    while (end < source.length && source[end] != '"') {
                        if (source[end] == '\\') end++
                        end++
                    }
                    end = (end + 1).coerceAtMost(source.length)
                    spans += Span(i, end, LynToken.String)
                    i = end
                }
                c == '@' -> {
                    var end = i + 1
                    while (end < source.length && (source[end].isLetterOrDigit() || source[end] == '_')) end++
                    spans += Span(i, end, LynToken.Attribute)
                    i = end
                }
                c.isDigit() -> {
                    var end = i
                    while (end < source.length && (source[end].isLetterOrDigit() || source[end] == '_' || source[end] == '.')) end++
                    spans += Span(i, end, LynToken.Number)
                    i = end
                }
                c.isLetter() || c == '_' -> {
                    var end = i
                    while (end < source.length && (source[end].isLetterOrDigit() || source[end] == '_')) end++
                    val word = source.substring(i, end)
                    val next = source.getOrNull(end)?.let { skipSpaces(source, end) }
                    val token = when {
                        word in keywords -> LynToken.Keyword
                        word in types -> LynToken.Type
                        word in constants -> LynToken.Constant
                        next == '(' -> LynToken.Function
                        word.first().isUpperCase() -> LynToken.Type
                        else -> LynToken.Plain
                    }
                    spans += Span(i, end, token)
                    i = end
                }
                c in "=+-*/%<>!&|?:." -> {
                    var end = i + 1
                    while (end < source.length && source[end] in "=+-*/%<>!&|?:.") end++
                    spans += Span(i, end, LynToken.Operator)
                    i = end
                }
                else -> i++
            }
        }
        return spans
    }

    private fun skipSpaces(source: String, from: Int): Char? {
        var i = from
        while (i < source.length && source[i] == ' ') i++
        return source.getOrNull(i)
    }

    fun highlight(source: String): AnnotatedString = buildAnnotatedString {
        append(source)
        for (span in tokenize(source)) {
            if (span.token == LynToken.Plain) continue
            val style = SpanStyle(
                color = colorOf(span.token),
                fontWeight = if (span.token == LynToken.Keyword) FontWeight.Medium else null,
            )
            addStyle(style, span.start, span.end)
        }
    }
}

data class Completion(val label: String, val detail: String, val insert: String, val kind: LynToken)

object LynCompletions {
    val snippets = listOf(
        Completion("fn", "function", "fn name(args) -> void {\n    \n}", LynToken.Keyword),
        Completion("pub fn", "public function", "pub fn name(args) -> Result<(), Error> {\n    \n}", LynToken.Keyword),
        Completion("struct", "struct definition", "pub struct Name {\n    pub field: i32,\n}", LynToken.Keyword),
        Completion("impl", "impl block", "impl Type {\n    \n}", LynToken.Keyword),
        Completion("match", "match expression", "match value {\n    Pattern => ,\n    _ => {},\n}", LynToken.Keyword),
        Completion("mod", "module", "mod name\n", LynToken.Keyword),
        Completion("use", "import", "use core::mem\n", LynToken.Keyword),
        Completion("for", "for loop", "for item in list {\n    \n}", LynToken.Keyword),
        Completion("defer", "deferred block", "defer {  }", LynToken.Keyword),
    )

    private val keywords = LynSyntax.keywords.map { Completion(it, "keyword", it, LynToken.Keyword) }
    private val types = LynSyntax.types.map { Completion(it, "type", it, LynToken.Type) }

    val all: List<Completion> = snippets + keywords + types

    fun forPrefix(prefix: String): List<Completion> {
        if (prefix.isEmpty()) return snippets
        return all.filter { it.label.startsWith(prefix, ignoreCase = false) }.take(8)
    }
}
