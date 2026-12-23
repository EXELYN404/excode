package com.exelyn.excode.ui.explorer

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import com.exelyn.excode.ui.env.LocalEnv

/**
 * Colored file-type glyph used by the tree, mirroring the icon set of the
 * validated design rather than a single generic file mark.
 */
@Composable
fun FileTypeIcon(name: String, dir: Boolean, expanded: Boolean, modifier: Modifier = Modifier) {
    val mark = fileMark(name, dir, expanded)
    val painter = LocalEnv.current.images.painter(mark) ?: return
    Image(
        painter = painter,
        contentDescription = null,
        modifier = modifier,
        contentScale = ContentScale.Fit,
    )
}

/** The mark a tree row wears, named so both builds resolve the same set. */
fun fileMark(name: String, dir: Boolean, expanded: Boolean): String {
    return when {
        dir -> if (expanded) "type_folder_open" else "type_folder"
        else -> when (name.substringAfterLast('.', "").lowercase()) {
            "lyn" -> "type_lyn"
            "tsx" -> "type_react"
            "ts" -> "type_typescript"
            "js" -> "type_javascript"
            "css" -> "type_css"
            "html", "xml" -> "type_html"
            "json", "lynjson" -> "type_json"
            "md", "markdown" -> "type_markdown"
            "rs" -> "type_rust"
            "svg" -> "type_svg"
            "git" -> "type_git"
            else -> "type_file"
        }
    }
}
