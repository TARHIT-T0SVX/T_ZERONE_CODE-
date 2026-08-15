package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*

@Composable
fun CodeEditorView(
    fileContent: String,
    fileName: String,
    extension: String,
    isReadOnly: Boolean,
    onContentChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var textFieldValue by remember(fileName) {
        mutableStateOf(TextFieldValue(fileContent))
    }

    // Keep state in sync with external updates
    LaunchedEffect(fileContent) {
        if (textFieldValue.text != fileContent) {
            textFieldValue = textFieldValue.copy(text = fileContent)
        }
    }

    val placeholderText = when (extension.lowercase()) {
        "html", "htm" -> "Paste or type HTML code here..."
        "css" -> "Paste or type CSS rules here..."
        "js", "ts" -> "Paste or type JavaScript logic here..."
        "json" -> "Paste structured JSON configuration..."
        else -> "Enter code or file content here..."
    }

    val verticalScroll = rememberScrollState()
    val horizontalScroll = rememberScrollState()
    val lineCount = remember(textFieldValue.text) {
        maxOf(1, textFieldValue.text.count { it == '\n' } + 1)
    }
    val gutterText = remember(lineCount) {
        (1..lineCount).joinToString("\n")
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(TZeronBgDark)
            .testTag("code_editor_container")
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(verticalScroll)
        ) {
            // Line Number Gutter (Ultra-fast single Text rendering for 120 FPS performance)
            Box(
                modifier = Modifier
                    .width(44.dp)
                    .background(TZeronSurfaceCard)
                    .border(0.5.dp, TZeronBorderSubtle)
                    .padding(vertical = 12.dp, horizontal = 6.dp),
                contentAlignment = Alignment.TopEnd
            ) {
                Text(
                    text = gutterText,
                    color = TZeronTextMuted,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.Normal,
                    textAlign = androidx.compose.ui.text.style.TextAlign.End
                )
            }

            // Editor Text Area
            Box(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(horizontalScroll)
                    .padding(vertical = 12.dp, horizontal = 12.dp)
            ) {
                if (textFieldValue.text.isEmpty()) {
                    Text(
                        text = placeholderText,
                        color = TZeronTextMuted.copy(alpha = 0.6f),
                        fontSize = 13.sp,
                        fontFamily = FontFamily.Monospace,
                        lineHeight = 20.sp
                    )
                }

                BasicTextField(
                    value = textFieldValue,
                    onValueChange = {
                        if (!isReadOnly) {
                            textFieldValue = it
                            onContentChange(it.text)
                        }
                    },
                    readOnly = isReadOnly,
                    textStyle = TextStyle(
                        color = TZeronTextPrimary,
                        fontSize = 13.sp,
                        fontFamily = FontFamily.Monospace,
                        lineHeight = 20.sp
                    ),
                    cursorBrush = SolidColor(if (isReadOnly) Color.Transparent else TZeronTextPrimary),
                    visualTransformation = SyntaxHighlightVisualTransformation(extension),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("code_text_field")
                )
            }
        }

        // Minimalist Read-only indicator banner
        if (isReadOnly) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .background(TZeronSurface, shape = MaterialTheme.shapes.extraSmall)
                    .border(0.5.dp, TZeronBorder, shape = MaterialTheme.shapes.extraSmall)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = TZeronIcons.Lock,
                        contentDescription = "Read-only mode active",
                        tint = TZeronTextSecondary,
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "READ-ONLY",
                        color = TZeronTextSecondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }
    }
}

class SyntaxHighlightVisualTransformation(private val extension: String) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        val builder = AnnotatedString.Builder(raw)

        when (extension.lowercase()) {
            "html", "htm" -> highlightHtml(raw, builder)
            "css" -> highlightCss(raw, builder)
            "js", "ts", "json" -> highlightJs(raw, builder)
            else -> {
                // Default clean text
            }
        }

        return TransformedText(builder.toAnnotatedString(), OffsetMapping.Identity)
    }

    private fun highlightHtml(text: String, builder: AnnotatedString.Builder) {
        // Tag names
        Regex("""</?([a-zA-Z0-9\-]+)""").findAll(text).forEach { m ->
            val range = m.groups[1]?.range ?: return@forEach
            builder.addStyle(SpanStyle(color = SyntaxTag, fontWeight = FontWeight.SemiBold), range.first, range.last + 1)
        }
        // Attributes
        Regex("""\s+([a-zA-Z0-9\-]+)(?==)""").findAll(text).forEach { m ->
            val range = m.groups[1]?.range ?: return@forEach
            builder.addStyle(SpanStyle(color = SyntaxAttr), range.first, range.last + 1)
        }
        // Strings
        Regex(""""([^"]*)"""").findAll(text).forEach { m ->
            builder.addStyle(SpanStyle(color = SyntaxString), m.range.first, m.range.last + 1)
        }
        // Comments
        Regex("""<!--[\s\S]*?-->""").findAll(text).forEach { m ->
            builder.addStyle(SpanStyle(color = SyntaxComment), m.range.first, m.range.last + 1)
        }
    }

    private fun highlightCss(text: String, builder: AnnotatedString.Builder) {
        // Selectors
        Regex("""(^|\n|\})\s*([^{\n]+)\s*\{""").findAll(text).forEach { m ->
            val range = m.groups[2]?.range ?: return@forEach
            builder.addStyle(SpanStyle(color = SyntaxTag, fontWeight = FontWeight.Bold), range.first, range.last + 1)
        }
        // Properties
        Regex("""([a-zA-Z\-]+)\s*:""").findAll(text).forEach { m ->
            val range = m.groups[1]?.range ?: return@forEach
            builder.addStyle(SpanStyle(color = SyntaxAttr), range.first, range.last + 1)
        }
        // Values & Units
        Regex(""":\s*([^;\}]+)""").findAll(text).forEach { m ->
            val range = m.groups[1]?.range ?: return@forEach
            builder.addStyle(SpanStyle(color = SyntaxString), range.first, range.last + 1)
        }
        // Comments
        Regex("""/\*[\s\S]*?\*/""").findAll(text).forEach { m ->
            builder.addStyle(SpanStyle(color = SyntaxComment), m.range.first, m.range.last + 1)
        }
    }

    private fun highlightJs(text: String, builder: AnnotatedString.Builder) {
        val keywords = setOf(
            "const", "let", "var", "function", "return", "if", "else", "for", "while",
            "switch", "case", "break", "import", "export", "default", "from", "class",
            "async", "await", "try", "catch", "finally", "new", "this", "typeof", "null", "undefined", "true", "false"
        )
        Regex("""\b([a-zA-Z_][a-zA-Z0-9_]*)\b""").findAll(text).forEach { m ->
            val word = m.value
            if (keywords.contains(word)) {
                builder.addStyle(SpanStyle(color = SyntaxKeyword, fontWeight = FontWeight.Bold), m.range.first, m.range.last + 1)
            }
        }
        // Strings
        Regex("""'([^']*)'|"([^"]*)"|`([^`]*)`""").findAll(text).forEach { m ->
            builder.addStyle(SpanStyle(color = SyntaxString), m.range.first, m.range.last + 1)
        }
        // Numbers
        Regex("""\b(\d+(\.\d+)?)\b""").findAll(text).forEach { m ->
            builder.addStyle(SpanStyle(color = SyntaxNumber), m.range.first, m.range.last + 1)
        }
        // Comments
        Regex("""//.*|/\*[\s\S]*?\*/""").findAll(text).forEach { m ->
            builder.addStyle(SpanStyle(color = SyntaxComment), m.range.first, m.range.last + 1)
        }
    }
}
