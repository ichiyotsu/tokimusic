package com.tokimusic.desktop.ui.components

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import com.tokimusic.desktop.ui.theme.CjkBoldFamily
import com.tokimusic.desktop.ui.theme.InterFamily
import com.tokimusic.desktop.ui.theme.JpBoldFamily
import com.tokimusic.desktop.ui.theme.KrBoldFamily
import com.tokimusic.desktop.ui.theme.TextFontKind
import com.tokimusic.desktop.ui.theme.segmentTextRuns
import com.tokimusic.desktop.ui.theme.textFontKind
import com.tokimusic.desktop.ui.theme.withInterRuns

/**
 * The single text entry point, ported from Android ui/components/TokiText.kt
 * (0141 port; same rules — see Android 0132 items 7 + 11, 0133 item 2,
 * 0136 item 2):
 * 1. When no font family is given (or InterFamily is given), the base family
 *    is routed by content language: kana -> JpBoldFamily, hangul ->
 *    KrBoldFamily, han -> CjkBoldFamily, otherwise InterFamily.
 * 2. When the base family is not Inter, digit/punctuation/symbol/Latin runs
 *    get an InterFamily span (segmentTextRuns); codepoints Inter lacks stay
 *    in the language family.
 * Explicit non-Inter families are respected; segmentation still applies.
 */
@Composable
fun TokiText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontStyle: FontStyle? = null,
    fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    textDecoration: TextDecoration? = null,
    textAlign: TextAlign? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    maxLines: Int = Int.MAX_VALUE,
    minLines: Int = 1,
    onTextLayout: ((TextLayoutResult) -> Unit)? = null,
    style: TextStyle = LocalTextStyle.current,
) {
    val base = tokiBaseFamily(text, fontFamily)
    if (base == InterFamily || segmentTextRuns(text).none { it.inter }) {
        Text(text = text, modifier = modifier, color = color, fontSize = fontSize, fontStyle = fontStyle, fontWeight = fontWeight, fontFamily = base, letterSpacing = letterSpacing, textDecoration = textDecoration, textAlign = textAlign, lineHeight = lineHeight, overflow = overflow, softWrap = softWrap, maxLines = maxLines, minLines = minLines, onTextLayout = onTextLayout ?: {}, style = style)
    } else {
        Text(text = AnnotatedString(text).withInterRuns(), modifier = modifier, color = color, fontSize = fontSize, fontStyle = fontStyle, fontWeight = fontWeight, fontFamily = base, letterSpacing = letterSpacing, textDecoration = textDecoration, textAlign = textAlign, lineHeight = lineHeight, overflow = overflow, softWrap = softWrap, maxLines = maxLines, minLines = minLines, onTextLayout = onTextLayout ?: {}, style = style)
    }
}

@Composable
fun TokiText(
    text: AnnotatedString,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontStyle: FontStyle? = null,
    fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    textDecoration: TextDecoration? = null,
    textAlign: TextAlign? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    maxLines: Int = Int.MAX_VALUE,
    minLines: Int = 1,
    onTextLayout: ((TextLayoutResult) -> Unit)? = null,
    style: TextStyle = LocalTextStyle.current,
) {
    val base = tokiBaseFamily(text.text, fontFamily)
    val rendered = if (base == InterFamily) text else text.withInterRuns()
    Text(text = rendered, modifier = modifier, color = color, fontSize = fontSize, fontStyle = fontStyle, fontWeight = fontWeight, fontFamily = base, letterSpacing = letterSpacing, textDecoration = textDecoration, textAlign = textAlign, lineHeight = lineHeight, overflow = overflow, softWrap = softWrap, maxLines = maxLines, minLines = minLines, onTextLayout = onTextLayout ?: {}, style = style)
}

/** Base-family decision (Android tokiBaseFamily): a language family takes over
 *  only when the caller gave no family or gave InterFamily; pure-Latin text is
 *  pinned to InterFamily explicitly (never the theme's ChromeFamily). */
private fun tokiBaseFamily(text: String, explicit: FontFamily?): FontFamily? {
    val language = when (textFontKind(text)) {
        TextFontKind.JP -> JpBoldFamily
        TextFontKind.KR -> KrBoldFamily
        TextFontKind.CN -> CjkBoldFamily
        TextFontKind.DEFAULT -> null
    }
    return when {
        language != null && (explicit == null || explicit == InterFamily) -> language
        explicit != null -> explicit
        else -> InterFamily
    }
}
