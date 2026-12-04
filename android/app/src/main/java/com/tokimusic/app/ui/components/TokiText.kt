package com.tokimusic.app.ui.components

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
import com.tokimusic.app.ui.theme.CjkBoldFamily
import com.tokimusic.app.ui.theme.InterFamily
import com.tokimusic.app.ui.theme.JpBoldFamily
import com.tokimusic.app.ui.theme.KrBoldFamily
import com.tokimusic.app.ui.theme.TextFontKind
import com.tokimusic.app.ui.theme.segmentTextRuns
import com.tokimusic.app.ui.theme.textFontKind
import com.tokimusic.app.ui.theme.withInterRuns

/**
 * 本轮（0132）第 7 + 11 条：全仓 Text 的唯一入口（签名与 Material3
 * Text 一一对应，调用处只换名字）。它做两件共享机制的事：
 *
 * 1.（第 7 条）字体路由收口：未显式指定 fontFamily（或显式传了
 * InterFamily）时，按文本语言把底字体路由到包内字体族——汉字 →
 * 苹方 Bold（CjkBoldFamily）、假名 → Noto JP Bold、谚文 → Noto
 * KR Bold、其余 → 主题字体（Inter）。0131 只修了经
 * fontFamilyForText 的内容文本；主题排版直出的界面文案（节标题、
 * 设置行、按钮、弹窗）此前仍是 Inter 原生 Typeface + 汉字系统
 * 回退，现在同一路径收口，App 内不再有汉字落系统字体的 Text。
 *
 * 2.（第 11 条）数字/标点分段：底字体不是 Inter 时，按
 * segmentTextRuns 把数字与标点/符号段叠上 Inter 的 SpanStyle
 * （Inter 实测覆盖表见 AppTypeface.interPreferredCodePoint）；
 * Inter 没有的字形（全角/CJK 标点等）留在语言段，由包内 CJK
 * 字体渲染，不落系统字体。底字体本就是 Inter 时整段直出。
 *
 * 显式传入的非 Inter 字体族一律尊重（如歌词行、CjkBoldFamily
 * 标题），只叠加第 2 条的分段。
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
    val base = tokiBaseFamily(text, fontFamily, style)
    if (base == InterFamily || segmentTextRuns(text).none { it.inter }) {
        Text(text = text, modifier = modifier, color = color, fontSize = fontSize, fontStyle = fontStyle, fontWeight = fontWeight, fontFamily = base, letterSpacing = letterSpacing, textDecoration = textDecoration, textAlign = textAlign, lineHeight = lineHeight, overflow = overflow, softWrap = softWrap, maxLines = maxLines, minLines = minLines, onTextLayout = onTextLayout ?: {}, style = style)
    } else {
        Text(text = text.withInterRunsBase(), modifier = modifier, color = color, fontSize = fontSize, fontStyle = fontStyle, fontWeight = fontWeight, fontFamily = base, letterSpacing = letterSpacing, textDecoration = textDecoration, textAlign = textAlign, lineHeight = lineHeight, overflow = overflow, softWrap = softWrap, maxLines = maxLines, minLines = minLines, onTextLayout = onTextLayout ?: {}, style = style)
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
    val base = tokiBaseFamily(text.text, fontFamily, style)
    val rendered = if (base == InterFamily) text else text.withInterRuns()
    Text(text = rendered, modifier = modifier, color = color, fontSize = fontSize, fontStyle = fontStyle, fontWeight = fontWeight, fontFamily = base, letterSpacing = letterSpacing, textDecoration = textDecoration, textAlign = textAlign, lineHeight = lineHeight, overflow = overflow, softWrap = softWrap, maxLines = maxLines, minLines = minLines, onTextLayout = onTextLayout ?: {}, style = style)
}

/** 底字体判定（与 TokiText 同规则）：语言字体只在调用处没指定、
 * 或指定的是 InterFamily（= 没路由）时接管；其余显式字体尊重。
 * 本轮（0133）第 2 条：DEFAULT（纯拉丁/数字文本）不再回落
 * style.fontFamily——主题 Typography 本轮改用 ChromeFamily
 * （苹方居首，服务 Material3 内部文字），若 TokiText 继续从
 * style 取字体，App 代码的纯拉丁文会被苹方拉丁字形接管。
 * 改为显式 InterFamily：拉丁归 Inter 的口径在 TokiText 层锁死，
 * 与主题族的选择互不影响。 */
private fun tokiBaseFamily(text: String, explicit: FontFamily?, style: TextStyle): FontFamily? {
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

/** String 版分段：把纯文本包成带 Inter 段 span 的 AnnotatedString。 */
private fun String.withInterRunsBase(): AnnotatedString = AnnotatedString(this).withInterRuns()
