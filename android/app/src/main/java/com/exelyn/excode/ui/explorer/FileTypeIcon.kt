package com.exelyn.excode.ui.explorer

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.exelyn.excode.R

/**
 * Colored file-type glyph used by the tree, mirroring the icon set of the
 * validated design rather than a single generic file mark.
 */
@Composable
fun FileTypeIcon(name: String, dir: Boolean, expanded: Boolean, modifier: Modifier = Modifier) {
    val res = when {
        dir -> if (expanded) R.drawable.type_folder_open else R.drawable.type_folder
        else -> when (name.substringAfterLast('.', "").lowercase()) {
            "lyn" -> R.drawable.type_lyn
            "tsx" -> R.drawable.type_react
            "ts" -> R.drawable.type_typescript
            "js" -> R.drawable.type_javascript
            "css" -> R.drawable.type_css
            "html", "xml" -> R.drawable.type_html
            "json", "lynjson" -> R.drawable.type_json
            "md", "markdown" -> R.drawable.type_markdown
            "rs" -> R.drawable.type_rust
            "svg" -> R.drawable.type_svg
            "git" -> R.drawable.type_git
            else -> R.drawable.type_file
        }
    }
    Image(
        painter = painterResource(res),
        contentDescription = null,
        modifier = modifier,
        contentScale = ContentScale.Fit,
    )
}
