package com.example.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import com.example.ui.theme.DialogueTextColor
import com.example.ui.theme.NarrationTextColor
import com.example.ui.theme.OocBgColor
import com.example.ui.theme.OocTextColor

/**
 * Parses roleplay markdown-like conventions into an AnnotatedString:
 * - ((OOC: ...)) or ((...)) -> Monospace subtle cyan badge style
 * - *action or narration* -> Italic atmospheric slate-lavender prose
 * - "dialogue" -> Bright crisp spoken dialogue with medium/semibold emphasis
 * Also handles unclosed * or " gracefully during live streaming.
 */
fun formatRoleplayText(
    rawText: String,
    defaultColor: Color = NarrationTextColor,
    narrationColor: Color = NarrationTextColor,
    dialogueColor: Color = DialogueTextColor
): AnnotatedString {
    if (rawText.isEmpty()) return AnnotatedString("")

    return buildAnnotatedString {
        var i = 0
        val len = rawText.length
        while (i < len) {
            when {
                // 1. Out-of-character block: (( ... ))
                rawText.startsWith("((", i) -> {
                    val endIdx = rawText.indexOf("))", i + 2)
                    val sliceEnd = if (endIdx != -1) endIdx + 2 else len
                    val segment = rawText.substring(i, sliceEnd)
                    withStyle(
                        SpanStyle(
                            color = OocTextColor,
                            background = OocBgColor,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Medium
                        )
                    ) {
                        append(segment)
                    }
                    i = sliceEnd
                }

                // 2. Bold (**...**) or Narration/Action (*...*)
                rawText[i] == '*' -> {
                    if (i + 1 < len && rawText[i + 1] == '*') {
                        val endIdx = rawText.indexOf("**", i + 2)
                        if (endIdx != -1) {
                            val inner = rawText.substring(i + 2, endIdx)
                            withStyle(
                                SpanStyle(
                                    color = dialogueColor,
                                    fontWeight = FontWeight.Bold
                                )
                            ) {
                                append(inner)
                            }
                            i = endIdx + 2
                        } else {
                            append('*')
                            i++
                        }
                    } else {
                        val endIdx = rawText.indexOf('*', i + 1)
                        val hasClose = endIdx != -1
                        val inner = if (hasClose) {
                            rawText.substring(i + 1, endIdx)
                        } else {
                            rawText.substring(i + 1, len)
                        }
                        withStyle(
                            SpanStyle(
                                color = narrationColor,
                                fontStyle = FontStyle.Italic,
                                fontWeight = FontWeight.Normal
                            )
                        ) {
                            append(inner)
                        }
                        i = if (hasClose) endIdx + 1 else len
                    }
                }

                // 3. Spoken dialogue in quotes ("...") or smart quotes (“...”)
                rawText[i] == '"' || rawText[i] == '“' -> {
                    val closingChar = if (rawText[i] == '“') '”' else '"'
                    val endIdx = rawText.indexOf(closingChar, i + 1)
                    val hasClose = endIdx != -1
                    val segment = if (hasClose) {
                        rawText.substring(i, endIdx + 1)
                    } else {
                        rawText.substring(i, len)
                    }
                    withStyle(
                        SpanStyle(
                            color = dialogueColor,
                            fontWeight = FontWeight.SemiBold
                        )
                    ) {
                        append(segment)
                    }
                    i = if (hasClose) endIdx + 1 else len
                }

                // 4. Plain text until next token
                else -> {
                    var next = i + 1
                    while (next < len) {
                        val c = rawText[next]
                        if (c == '*' || c == '"' || c == '“' || rawText.startsWith("((", next)) {
                            break
                        }
                        next++
                    }
                    withStyle(SpanStyle(color = defaultColor)) {
                        append(rawText.substring(i, next))
                    }
                    i = next
                }
            }
        }
    }
}
