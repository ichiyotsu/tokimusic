package com.tokimusic.desktop.ui.theme

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font

/**
 * Font system ported 1:1 from Android ui/theme/AppTypeface.kt (0141 port).
 *
 * Routing rules (Android 0.1.21 / 0128 / 0131 / 0132 / 0133 / 0136, unchanged):
 * - Text containing kana -> JP family; hangul -> KR; han -> CN (CJK bold chain);
 *   anything else -> Inter.
 * - Digits / punctuation / symbols AND Latin letters always render in Inter
 *   (segmentTextRuns + withInterRuns below, tables measured from the bundled
 *   inter.ttf cmap on Android — copied verbatim).
 * - Theme Typography uses ChromeFamily (PingFang first) so Material3-internal
 *   text can never fall back to a system CJK font.
 * - Fredoka SemiBold is only for first-level page names (Home / Library).
 *
 * Desktop difference (recorded in 0141 NOTES): fonts load from classpath
 * resources (same five files as Android res/font). Compose Desktop has no
 * FontVariation API for classpath fonts, so Inter registers at Normal/Bold
 * only; the variable file renders its default instance with Skia's weight
 * matching — the same practical result Android gets (its resource loader
 * ignores variationSettings too, see the Android file header).
 */

private fun font(resource: String, weight: FontWeight) =
    Font(resource, weight, FontStyle.Normal)

/** Japanese text family (Android JpBoldFamily): Noto JP Bold -> PingFang -> KR. */
val JpBoldFamily: FontFamily = FontFamily(
    font("fonts/noto_sans_jp_bold.ttf", FontWeight.Bold),
    font("fonts/pingfang_bold.ttf", FontWeight.Bold),
    font("fonts/noto_sans_kr.ttf", FontWeight.Bold),
)

/** Korean text family (Android KrBoldFamily): Noto KR Bold -> PingFang -> JP. */
val KrBoldFamily: FontFamily = FontFamily(
    font("fonts/noto_sans_kr.ttf", FontWeight.Bold),
    font("fonts/pingfang_bold.ttf", FontWeight.Bold),
    font("fonts/noto_sans_jp_bold.ttf", FontWeight.Bold),
)

/** CJK bold chain, PingFang first (Android CjkBoldFamily / cjkFallbackOrder). */
val CjkBoldFamily: FontFamily = FontFamily(
    font("fonts/pingfang_bold.ttf", FontWeight.Bold),
    font("fonts/noto_sans_jp_bold.ttf", FontWeight.Bold),
    font("fonts/noto_sans_kr.ttf", FontWeight.Bold),
)

/** Inter first, CJK bold files as in-family fallback (Android InterFamily). */
val InterFamily: FontFamily = FontFamily(
    font("fonts/inter.ttf", FontWeight.Normal),
    font("fonts/inter.ttf", FontWeight.Bold),
    font("fonts/pingfang_bold.ttf", FontWeight.Bold),
    font("fonts/noto_sans_jp_bold.ttf", FontWeight.Bold),
    font("fonts/noto_sans_kr.ttf", FontWeight.Bold),
)

/** Theme family (Android ChromeFamily): PingFang -> JP -> KR -> Inter, Bold only. */
val ChromeFamily: FontFamily = FontFamily(
    font("fonts/pingfang_bold.ttf", FontWeight.Bold),
    font("fonts/noto_sans_jp_bold.ttf", FontWeight.Bold),
    font("fonts/noto_sans_kr.ttf", FontWeight.Bold),
    font("fonts/inter.ttf", FontWeight.Bold),
)

/** Page-name display font (Android FredokaFamily): Fredoka SemiBold, Latin only. */
val FredokaFamily: FontFamily = FontFamily(
    font("fonts/fredoka_semibold.ttf", FontWeight.SemiBold),
)

fun containsKana(text: String): Boolean = text.any { ch ->
    val c = ch.code
    c in 0x3040..0x309F || c in 0x30A0..0x30FF || c in 0x31F0..0x31FF || c in 0xFF66..0xFF9D
}

fun containsHangul(text: String): Boolean = text.any { ch ->
    val c = ch.code
    c in 0xAC00..0xD7A3 || c in 0x1100..0x11FF || c in 0x3130..0x318F ||
        c in 0xA960..0xA97F || c in 0xD7B0..0xD7FB || c in 0xFFA0..0xFFDC
}

fun containsHan(text: String): Boolean {
    var i = 0
    while (i < text.length) {
        val cp = Character.codePointAt(text, i)
        if (cp in 0x3400..0x4DBF || cp in 0x4E00..0x9FFF || cp in 0xF900..0xFAFF ||
            cp in 0x20000..0x2EE5F || cp in 0x30000..0x33479
        ) return true
        i += Character.charCount(cp)
    }
    return false
}

enum class TextFontKind { JP, KR, CN, DEFAULT }

fun textFontKind(text: String): TextFontKind = when {
    containsKana(text) -> TextFontKind.JP
    containsHangul(text) -> TextFontKind.KR
    containsHan(text) -> TextFontKind.CN
    else -> TextFontKind.DEFAULT
}

fun fontFamilyForText(text: String, default: FontFamily? = null): FontFamily? =
    when (textFontKind(text)) {
        TextFontKind.JP -> JpBoldFamily
        TextFontKind.KR -> KrBoldFamily
        TextFontKind.CN -> CjkBoldFamily
        TextFontKind.DEFAULT -> default
    }

/**
 * 本轮（0132）第 11 条（用户 21:38 全局口径，覆盖 0131 的「中文整段
 * 苹方含其拉丁字形」）：所有语言的文本里，**数字与标点/符号一律走
 * Inter**，文字（汉字/假名/谚文/拉丁字母）走对应语言字体。判定表
 * [interPreferredCodePoint] 不是拍脑袋定的：用 fontTools 读包内
 * res/font/inter.ttf 的真实 cmap（2,849 码位），取其中 Unicode
 * 类别为数字/标点/符号（N/P/S）且 < U+3000 的覆盖区间（排除希腊
 * 区、修饰字母、带圈字符等无关段）机器生成——Inter 有的才走
 * Inter；Inter 没有的字形（全角标点 U+FF01–FF5E、CJK 标点
 * U+3001–300F、・U+30FB、ーU+30FC、♪U+266A、全角数字等，
 * 实测全不在 cmap 内）留在语言段里由包内 CJK 字体渲染，绝不落
 * 系统字体。接入点是共享文本组件 TokiText（第 7 条）：它按
 * [segmentTextRuns] 给 Inter 段加 InterFamily 的 SpanStyle，
 * 底字体仍是语言字体族——不是逐页补丁。
 */
fun interPreferredCodePoint(cp: Int): Boolean = when (cp) {
    in 0x0021..0x0040 -> true
    in 0x005B..0x0060 -> true
    in 0x007B..0x007E -> true
    in 0x00A1..0x00A9 -> true
    in 0x00AB..0x00AC -> true
    in 0x00AE..0x00B4 -> true
    in 0x00B6..0x00B9 -> true
    in 0x00BB..0x00BF -> true
    0x00D7 -> true
    0x00F7 -> true
    0x0E3F -> true
    in 0x2010..0x2027 -> true
    in 0x2030..0x2055 -> true
    0x2057 -> true
    0x2070 -> true
    in 0x2074..0x207E -> true
    in 0x2080..0x208E -> true
    in 0x20A0..0x20AF -> true
    in 0x20B1..0x20B5 -> true
    in 0x20B8..0x20BA -> true
    in 0x20BC..0x20BF -> true
    in 0x2100..0x2101 -> true
    0x2103 -> true
    in 0x2105..0x2106 -> true
    0x2109 -> true
    in 0x2116..0x2117 -> true
    in 0x211E..0x2122 -> true
    0x212E -> true
    0x213B -> true
    0x214D -> true
    in 0x2150..0x217F -> true
    in 0x2185..0x2186 -> true
    0x2189 -> true
    in 0x2190..0x2199 -> true
    in 0x21A9..0x21AA -> true
    in 0x21B0..0x21B1 -> true
    in 0x21B3..0x21B5 -> true
    in 0x21BA..0x21BB -> true
    0x21D0 -> true
    0x21D2 -> true
    0x21D4 -> true
    in 0x21DE..0x21DF -> true
    in 0x21E4..0x21E5 -> true
    0x21E7 -> true
    0x21EA -> true
    0x2202 -> true
    in 0x2205..0x2206 -> true
    0x220F -> true
    in 0x2211..0x2212 -> true
    0x221A -> true
    0x221E -> true
    0x222B -> true
    0x2236 -> true
    0x2248 -> true
    0x2260 -> true
    in 0x2264..0x2265 -> true
    in 0x2295..0x2298 -> true
    in 0x2303..0x2305 -> true
    0x2318 -> true
    in 0x2325..0x2327 -> true
    0x232B -> true
    0x2380 -> true
    0x2387 -> true
    0x238B -> true
    in 0x23CE..0x23CF -> true
    in 0x25A0..0x25A2 -> true
    0x25AA -> true
    in 0x25B2..0x25B3 -> true
    in 0x25B6..0x25B7 -> true
    in 0x25BA..0x25BD -> true
    in 0x25C0..0x25C1 -> true
    in 0x25C4..0x25C7 -> true
    in 0x25CA..0x25CB -> true
    0x25CF -> true
    0x25E6 -> true
    0x25EF -> true
    0x2600 -> true
    in 0x2605..0x2606 -> true
    0x263C -> true
    0x2661 -> true
    0x2665 -> true
    0x26A0 -> true
    0x2713 -> true
    0x2717 -> true
    0x2756 -> true
    0x2764 -> true
    in 0x2780..0x2788 -> true
    0x27EF -> true
    in 0x27F5..0x27FA -> true
    0x2913 -> true
    0x2A38 -> true
    0x2B06 -> true
    in 0x2B12..0x2B13 -> true
    0x2B1C -> true
    0x2B24 -> true
    0x2E18 -> true
    else -> false
}

/**
 * 本轮（0136）第 2 条（用户真机：中英混排时英文被拖进苹方 Bold 的
 * 拉丁字形、按中文的字重出字——歌词页与更新页点名，全局同病）：
 * 拉丁字母也进 Inter 段。0132 第 11 条只把数字/标点/符号切给
 * Inter，字母留在语言段——混排文本的底字体是苹方 Bold，英文单词
 * 遂以苹方拉丁字形 + 苹方字重呈现，与纯英文文本（Inter）观感不
 * 一。本轮把分段谓词扩到拉丁字母：范围同样按 fontTools 实测包内
 * inter.ttf 的 cmap 定界（字母类码位）——基本拉丁 A–Z/a–z 全有；
 * Latin-1 字母 ªµº 与 À–ÿ 全有（×÷ 已在标点表内）；Latin
 * Extended-A U+0100–017F 仅缺 ŉ U+0149；Extended-B U+0180–024F
 * 仅缺 Ǆ U+01C4；Latin Extended Additional U+1E00–1E9F 仅缺
 * U+1E9C。Inter 没有的段（U+2C60 起的 Extended-C、꜠ 起的
 * Extended-D 等）不切，留在语言段由包内 CJK 字体渲染，不落系统
 * 字体——与 0132 第 11 条同口径。组合附加符（U+0300–036F）不切：
 * 歌单/歌名元数据里的带调字母以预组形式为常态，游离组合符留在
 * 语言段跟随其基字。全角字母/数字不在 Inter cmap 内，本就不切。
 * 注意 [interPreferredCodePoint] 本身不动（0132 的数字/标点表与
 * 其单测口径不变），字母走并集谓词 [interRunCodePoint]。
 */
fun interLatinLetterCodePoint(cp: Int): Boolean = when (cp) {
    in 0x0041..0x005A -> true
    in 0x0061..0x007A -> true
    0x00AA -> true
    0x00B5 -> true
    0x00BA -> true
    in 0x00C0..0x00FF -> true
    in 0x0100..0x017F -> cp != 0x0149
    in 0x0180..0x024F -> cp != 0x01C4
    in 0x1E00..0x1E9F -> cp != 0x1E9C
    else -> false
}

/** 分段谓词（本轮 0136 第 2 条）：数字/标点/符号（0132 表）与拉丁
 * 字母（本轮表）的并集——命中即该段走 Inter。 */
fun interRunCodePoint(cp: Int): Boolean =
    interPreferredCodePoint(cp) || interLatinLetterCodePoint(cp)

/** 文本分段（本轮 0132 第 11 条，纯函数可单测；本轮 0136 第 2 条
 * 谓词扩到拉丁字母）：[start, end) 是 UTF-16 下标区间，[inter] =
 * 该段走 Inter（数字/标点/符号/拉丁字母且 Inter 有字形），否则走
 * 语言字体。相邻同类段已合并；空文本返回空列表。 */
data class TextRun(val start: Int, val end: Int, val inter: Boolean)

fun segmentTextRuns(text: String): List<TextRun> {
    if (text.isEmpty()) return emptyList()
    val runs = ArrayList<TextRun>()
    var i = 0
    var runStart = 0
    var runInter = interRunCodePoint(Character.codePointAt(text, 0))
    while (i < text.length) {
        val cp = Character.codePointAt(text, i)
        val inter = interRunCodePoint(cp)
        if (inter != runInter) {
            runs.add(TextRun(runStart, i, runInter))
            runStart = i
            runInter = inter
        }
        i += Character.charCount(cp)
    }
    runs.add(TextRun(runStart, text.length, runInter))
    return runs
}

/** 给已有 AnnotatedString 的 Inter 段（数字/标点/符号/拉丁字母，
 * 本轮 0136 第 2 条扩字母）叠 Inter 字体 span（本轮 0132 第 11
 * 条）：原有 span（字重/颜色/注解）保留，新增 span 只覆盖
 * fontFamily——字重仍由段落请求值决定，拉丁段即以请求字重的
 * Inter 出字。无 Inter 段时原样返回。TokiText 与 SongRow 的
 * ClickableText 副标题共用。 */
fun androidx.compose.ui.text.AnnotatedString.withInterRuns(): androidx.compose.ui.text.AnnotatedString {
    val runs = segmentTextRuns(text)
    if (runs.none { it.inter }) return this
    val builder = androidx.compose.ui.text.AnnotatedString.Builder(this)
    for (run in runs) {
        if (run.inter) {
            builder.addStyle(
                androidx.compose.ui.text.SpanStyle(fontFamily = InterFamily),
                run.start, run.end,
            )
        }
    }
    return builder.toAnnotatedString()
}
