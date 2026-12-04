package com.tokimusic.app.ui.theme

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.tokimusic.app.R

/**
 * Latin is Inter. Chinese is PingFang SC Bold. Japanese is Noto Sans JP Bold.
 * All three files are committed in src/main/res/font (spec 0.2.0-b1, see android/tokiui/SYNC.md).
 * Titles and labels use wght 700. Body and captions use wght 700 as well
 * (user 2026-11-21: global Bold; the TokiUI 0.2.0-b1 body-Regular rule is
 * intentionally not followed here).
 *
 * 0.1.15 第 8 项（日文粗体根因，已实测定位）：CJK 三个文件之前是可变字体，
 * 靠 FontVariation.weight(700) 取粗体——但 Compose 1.12.1 的
 * AndroidFontLoader 加载资源字体只走 ResourcesCompat.getFont(context,
 * resId)，variationSettings 根本不传（对 ui-text AAR 做 javap 确认：
 * AndroidFontLoader_androidKt.load 里只有 getFont 一行）。于是三个文件
 * 全按默认轴渲染：SC / JP / KR 的 fvar 默认都是 wght 100（族名就叫
 * "Noto Sans * Thin"，usWeightClass 100），日文按 Thin 出字、再叠一层
 * 很弱的合成粗体，看起来就是不粗；而 Inter 默认 wght 400（Regular），
 * 合成粗体后看着够粗，用户才只报日文。字体文件本身没问题
 * （fontTools instancer 在 wght 100 与 700 下实例化出的轮廓确实不同）。
 * 修法：三个 CJK 文件改用 fontTools 从可变字体在 wght 700 处实例化出的
 * 静态 Bold（同名替换，SC 17.7MB → 10.6MB、JP 566KB → 335KB、
 * KR 4.6MB → 2.7MB，总体还小了约 9MB；族名已正名为 Noto Sans SC/JP/KR、
 * usWeightClass 700、无 fvar/gvar），声明时不再传 variationSettings——
 * 静态文件不需要它。Inter 仍是可变字体（拉丁文 400 + 合成粗体看着够粗，
 * 用户没报，暂不动）。
 *
 * 0.1.18 第 3 项（用户定全局字体 Inter + PingFangSC + NotoJP，默认 bold）：
 * 中文从思源黑体 SC 换成苹方 SC Bold（pingfang_bold.ttf，10,923,212 B，
 * 从 0.1.16 的 git 历史原样恢复，见 NOTES.md 第 3 项）。fontTools 实测：
 * 族名 "PingFang SC Bold"、42,199 字形、无 fvar/gvar；假名・繁体・辻・凪
 * 都在内，兼容字 FA10 塚 也在内（SC 没有它）；不含谚文、半角片假名、
 * FA6D 与 FAD0/FAD6。注意该文件 OS/2.usWeightClass 写的是 400（族名虽
 * 是 Bold，元数据仍标 Regular）——文件未做任何改动：声明沿用 0.1.15/
 * 0.1.16 歌词字体预设同款 `Font(R.font.pingfang_bold, FontWeight.Bold)`，
 * 用户当时已看过这个文件的渲染效果，沿用即是他要的样子。
 *
 * 日 / 韩 / 繁中回退分工（0.1.18 第 3 项定链，0.1.19 第 3 项换序）：
 * 0.1.18 时链序是苹方 → JP → KR，逐字回退“先中者胜”——假名在苹方里
 * 也有，于是日文假名实际走苹方字形，不是 JP。0.1.19 第 3 项（用户：
 * 日语字体默认且仅用粗体）把 JP 提到第一位：
 * - 假名、半角片假名、F900–FAFF、CJK 兼容字（2F800–2FA1F）——即
 *   noto_sans_jp_bold.ttf 子集的 1,074 字形——默认走 Noto JP Bold。
 * - 一般汉字不在 JP 子集里，仍落苹方 SC Bold：中文不受影响（汉字
 *   照旧苹方形状）；日文文本里的一般汉字同理落苹方，这是子集字库 +
 *   逐字回退机制下能做到的范围（JP 完整版字体不在包内）。
 * - 谚文音节 JP 与苹方都没有，由 noto_sans_kr.ttf 补（排最后）。
 *   注意：者 U+FAD6 与 﨑 U+FAD0 在苹方与全部 Noto 字体里都没有，
 *   这两字仍走系统回退。
 * 三个文件全部保留在包内、且只以 FontWeight.Bold 声明（见
 * cjkBoldFonts）——CJK 全程只有粗体，全仓没有任何常规字重的 JP
 * 字体引用（0.1.19 改前 grep 核实：AppTypeface 之外无 FontFamily
 * 声明、无 noto_sans_jp 的其它引用）。
 *
 * 0.1.21 日语字体修正（用户亲自追加，语气很重）：上面 0.1.19 的
 * “JP 子集排链首”方案有两个实测问题——① 包内 noto_sans_jp_bold.ttf
 * 旧文件只是 652 码位的子集（假名 + 半角片假名 + 兼容字），不含一般
 * 汉字：日文歌名/歌词里的汉字（歌・詞・愛…）逐字回退落到苹方 SC，
 * 以中文字形呈现，日语文本看着仍不对；② 链首 JP 子集对中文文本里
 * 与子集重合的码位（兼容字等）先中者胜，中文有被日文字形污染的
 * 风险。本轮改为“按文本语言选字体”：
 * - noto_sans_jp_bold.ttf 换成真 Noto Sans JP Bold 全量静态文件：
 *   由 Google Fonts 的 NotoSansJP 可变字体（~/workspace/work/
 *   cirro-round6/fonts/NotoSansJP-wght.ttf）在 wght 700 实例化 +
 *   按日语相关码位段子集化，15,369 码位（假名/半角片假名/一般汉字/
 *   兼容字全覆盖），5,558,848 B，usWeightClass 700、无 fvar/gvar、
 *   族名已正名 Noto Sans JP Bold；只带 Bold 一个字重（用户定）。
 *   不是系统 Noto Sans CJK 兜底，文件随包走。
 * - 通用回退链改回苹方第一（cjkFallbackOrder）：纯中文/汉字文本
 *   不再被 JP 抢字形；假名在苹方里也有，但含假名的文本整段走
 *   JpBoldFamily（见 containsKana / fontFamilyForText），不靠逐字
 *   回退碰运气。
 * - 含假名（平假名/片假名/半角片假名/片假名语音扩展）的文本判定
 *   为日语，整段用 JpBoldFamily（JP → 苹方 → KR）；其余文本字体
 *   链完全不动。接入点：SongRow 标题/副标题、PlaylistCard 名、
 *   DetailTitle、歌手页大标题、播放器/迷你播放器歌名歌手名、
 *   队列行、歌词原词行（逐行判定；翻译/罗马音行各自判定）。
 *
 * 本轮（0131）中文粗体/歌手字体根因与修复（用户真机截图：主页
 * 推荐新歌列表里拉丁歌名是粗体、中文歌名却是常规字重，歌手行
 * 字体还与全 App 不一致）：机制与 0.1.17 第 2 项的字节码结论同
 * 一条——AndroidFontListTypeface 对 Bold 请求取族内顺序第一个
 * 精确字重匹配（firstOrNull）作整段原生 Typeface。中文文本经
 * fontFamilyForText 时旧判定落 DEFAULT 返回 null，Text 回落主
 * 题 InterFamily，Inter 条目排在 CJK 之前 → 原生 Typeface 永远
 * 是 Inter（400 + 合成假粗体）；汉字不在 Inter 里，只能走系统
 * 回退（三星系统 CJK，常规字重、字形与苹方明显不同）——小字号
 * 下假粗体几乎看不出（中文歌名显得不粗），歌手行同理且字形差
 * 异更显眼。包内 pingfang_bold.ttf 本来就是真粗体（轮廓即
 * Bold，OS/2 标 400 是该文件元数据旧账，与渲染无关），缺的只
 * 是路由：0.1.17 只给 PlaylistCard 一处传了 CjkBoldFamily 作默
 * 认值，其余接入点全漏。本轮给判定加 CN 分支：含汉字（无假名
 * 无谚文）→ CjkBoldFamily（苹方第一，firstOrNull 正好选中它，
 * 与 PlaylistCard 既有正确路径同路），全部既有 fontFamilyForText
 * 接入点（SongRow 标题/副标题、各详情页标题、播放器/迷你条/
 * 队列/锁屏页、歌词原词行与中文翻译行、更多面板头部等）自动
 * 生效；含少量拉丁文的中文标题整段走苹方（其拉丁字形），与
 * PlaylistCard 0.1.17 起的既有口径一致。纯拉丁文本仍 DEFAULT
 * 走 Inter，不动。主题排版直出的界面文案（节标题/设置行等，
 * 不经 fontFamilyForText）仍是 InterFamily + 系统回退汉字 +
 * 合成粗体——单 FontFamily 在 firstOrNull 机制下只能选出一个
 * 原生 Typeface，没有既保 Inter 拉丁又保苹方汉字的族内排法，
 * 且节标题等大字号下合成粗体读感即为粗体（用户截图的「推荐
 * 新歌」标题未被报），本轮不动，如实记录。
 *
 * 本轮（0132）第 7 + 11 条（续上段）：① 第 7 条把上段留下的主题
 * 文案也收口——共享文本组件 TokiText（ui/components）成为全仓
 * Text 的唯一入口：未显式指定字体时按 textFontKind 路由到包内
 * CJK 族（汉字→苹方 Bold、假名→JP Bold、谚文→KR Bold），主题
 * 文案再无「Inter 原生 Typeface + 系统回退汉字」路径；系统渲
 * 染的表面（Toast、系统弹窗）不在 App 控制内，见 NOTES。
 * ② 第 11 条（用户 21:38 全局口径）推翻 0131 的「中文整段苹方
 * 含其拉丁字形」：数字与标点/符号在任何语言里都走 Inter（见
 * interPreferredCodePoint 的实测覆盖表），文字段仍走语言字体；
 * TokiText 内部按 segmentTextRuns 分段加 SpanStyle 实现，调用
 * 处无感。Inter 真没有的字形（全角/CJK 标点等）留在语言段由
 * 包内 CJK 字体渲染，不落系统字体。
 */
/** CJK 回退链顺序（0.1.21 改回苹方第一，可单测）：苹方 → JP → KR。
 * 0.1.19 曾把 JP 子集排第一让日文假名默认走 JP，但子集不含一般汉字、
 * 且对中文有字形污染风险；0.1.21 起日语文本由 fontFamilyForText
 * 整段选 JpBoldFamily，通用链回到苹方优先（0.1.18 的顺序）。 */
internal val cjkFallbackOrder = listOf(R.font.pingfang_bold, R.font.noto_sans_jp_bold, R.font.noto_sans_kr)

/**
 * 日语文本专用字体族（0.1.21）：内置 Noto Sans JP Bold 在第一位——
 * 含假名的文本整段经它渲染，汉字也取日文字形；JP 仍缺的字（如
 * FAD0/FAD6）才落苹方/KR。只声明 Bold 一个字重，与全局一致。
 */
val JpBoldFamily: FontFamily = FontFamily(
    Font(R.font.noto_sans_jp_bold, weight = FontWeight.Bold),
    Font(R.font.pingfang_bold, weight = FontWeight.Bold),
    Font(R.font.noto_sans_kr, weight = FontWeight.Bold),
)

/** 文本是否含假名（0.1.21，纯函数可单测）：平假名 U+3040–309F、
 * 片假名 U+30A0–30FF、片假名语音扩展 U+31F0–31FF、半角片假名
 * U+FF66–FF9D。含任一假名即按日语文本处理——纯汉字无法区分中日，
 * 按用户口径走中文字体链（不含假名的日文标题同理，属已知边界）。 */
fun containsKana(text: String): Boolean = text.any { ch ->
    val c = ch.code
    c in 0x3040..0x309F || c in 0x30A0..0x30FF || c in 0x31F0..0x31FF || c in 0xFF66..0xFF9D
}

/** 文本是否含谚文（本轮 0128 第 20 条扩展，纯函数可单测）：谚文
 * 音节 U+AC00–D7A3、谚文字母 U+1100–11FF、兼容字母 U+3130–318F、
 * 字母扩展 A U+A960–A97F / B U+D7B0–D7FB、半角字母 U+FFA0–FFDC。
 * 含任一谚文即按韩语文本处理（与假名判日语同口径）。 */
fun containsHangul(text: String): Boolean = text.any { ch ->
    val c = ch.code
    c in 0xAC00..0xD7A3 || c in 0x1100..0x11FF || c in 0x3130..0x318F ||
        c in 0xA960..0xA97F || c in 0xD7B0..0xD7FB || c in 0xFFA0..0xFFDC
}

/** 文本是否含汉字（本轮 0131 新增，纯函数可单测）：汉字统一表意
 * 文字主区 U+4E00–9FFF、扩展 A U+3400–4DBF、兼容表意 U+F900–FAFF，
 * 以及补充平面扩展 B–I U+20000–2EE5F（B/C/D/E/F/G/H/I 八区连续）、
 * G–J U+30000–33479（G 尾段与 H/I/J 连续）。按码位迭代（补充平面
 * 是代理对，逐 Char 会漏）。只作 CN 分支的触发条件：判定顺序里
 * 假名、谚文都在它之前，日语/韩语文本不会被汉字抢走（纯汉字日
 * 语名按 0.1.21 既有口径本就走中文链，已知边界不变）。
 * 本轮（0136）第 1 条补漏：旧区间止于扩展 H 前段（U+3134F），
 * 扩展 H 后段（U+31350–323AF）、扩展 I（U+2EBF0–2EE5F）、扩展 J
 * （U+323B0–33479）的字单独成文时判定落 DEFAULT → InterFamily →
 * 系统回退（三星常规字重），是审计中唯一残留的「汉字可落系统字
 * 体」路径；本轮把两段补成连续区间封口（均为生僻字，属边界补全，
 * 不是用户本条主诉的成因——主诉成因是 0.1.28 不含 0133 修复）。 */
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

/**
 * 韩语文本专用字体族（本轮 0128 第 20 条，与 JpBoldFamily 对称）：
 * 内置 Noto Sans KR（静态 Bold，包内既有文件）第一位——含谚文的
 * 文本整段经它渲染；KR 仍缺的字才落苹方/JP。只声明 Bold。
 */
val KrBoldFamily: FontFamily = FontFamily(
    Font(R.font.noto_sans_kr, weight = FontWeight.Bold),
    Font(R.font.pingfang_bold, weight = FontWeight.Bold),
    Font(R.font.noto_sans_jp_bold, weight = FontWeight.Bold),
)

/** 文本的字体判定结果（纯函数，单测覆盖判定本身，不碰 Font 构造）。 */
enum class TextFontKind { JP, KR, CN, DEFAULT }

/** 按文本判定字体种类：含假名 → JP；否则含谚文 → KR；否则含
 * 汉字 → CN；其余 DEFAULT。假名优先（与 0.1.21 既有口径一致；
 * 同含假名与谚文的文本极罕见）；谚文次之（韩语文本常夹汉字，
 * 不能被 CN 抢）；汉字最后（本轮 0131 新增 CN 分支）。 */
fun textFontKind(text: String): TextFontKind = when {
    containsKana(text) -> TextFontKind.JP
    containsHangul(text) -> TextFontKind.KR
    containsHan(text) -> TextFontKind.CN
    else -> TextFontKind.DEFAULT
}

/** 按文本语言选字体（0.1.21；0128 第 20 条扩韩语；本轮 0131 扩
 * 中文）：含假名 → JpBoldFamily；含谚文 → KrBoldFamily；含汉字
 * → CjkBoldFamily（苹方真粗体，覆盖 [default]——与 JP/KR 分支
 * 同口径，调用处传的 InterFamily 等默认值对 CJK 文本本就解析
 * 不出包内 CJK 文件，见文件头 0131 段）；否则返回 [default]
 * （null = 用调用处原本的主题字体）。渲染歌名/歌手名/歌单名/
 * 歌词原词行时统一经它取值——各语言覆盖自动落在全部既有接入点。 */
fun fontFamilyForText(text: String, default: FontFamily? = null): FontFamily? =
    when (textFontKind(text)) {
        TextFontKind.JP -> JpBoldFamily
        TextFontKind.KR -> KrBoldFamily
        TextFontKind.CN -> CjkBoldFamily
        TextFontKind.DEFAULT -> default
    }

/** CJK 静态粗体（0.1.15 第 8 项）：三个文件本身就是 Bold 字形（Noto 两个
 * usWeightClass 700；PingFang 的 OS/2 写 400 但族名与轮廓都是 Bold，见上），
 * 声明时只给 weight，不传 variationSettings——静态文件没有 fvar 可调，
 * 传了也会被资源字体加载路径忽略。 */
private fun cjkBoldFonts(): List<Font> =
    cjkFallbackOrder.map { Font(it, weight = FontWeight.Bold) }

private fun latinVariableFont(resId: Int, weight: FontWeight): Font {
    val variation = FontVariation.Settings(FontVariation.weight(weight.weight))
    return Font(resId, weight = weight, variationSettings = variation)
}

/**
 * CJK 粗体优先的字体族（0.1.17 第 2 项）：只有三个 CJK 静态 Bold 文件，
 * 不含 Inter——给 CJK 为主的标题用（如推荐歌单卡片标题），绕开
 * AndroidFontListTypeface 的 firstOrNull 匹配（见 NOTES.md 第 2 项：
 * InterFamily 里 Inter 条目排在 CJK 之前，Bold 请求永远解析成 Inter，
 * CJK 静态 Bold 文件从未被选中）。标题里的少量拉丁文走 PingFang SC Bold 的拉丁字形。
 */
val CjkBoldFamily: FontFamily = FontFamily(cjkBoldFonts())

/**
 * 第五轮第 2 项（用户 2026-11-23 定稿“Google Inter 字体”）；0.1.18 第 3 项
 * 用户定全局字体搭配 = Google Inter（Google Fonts 上的 Inter）+ 苹方 SC
 * 粗体 + 思源黑体 JP 粗体。西文全局继续用 Inter，不改用 Google Sans——
 * 歌词字体预设已在 0.1.17 第 8 项删除，其 Bold 字体文件随之删除。
 * 日 / 韩 / 繁中回退链见文件头注释。
 */
val InterFamily: FontFamily = FontFamily(
    listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold)
        .map { latinVariableFont(R.font.inter, it) } +
        // 0.1.15 第 8 项：CJK 只声明一次 Bold（静态文件本身就是 Bold，
        // 任意字重请求都落到它，全局粗体）。
        cjkBoldFonts(),
)

/**
 * 本轮（0133）第 2 条（用户真机 0.1.28 反馈：中文仍不是苹方 Bold，
 * 「全局」）：0132 的 TokiText 只收口了 App 代码直调的 Text（已核实
 * 全仓零裸 Text() 调用），但有三类路径它够不到——① Material3 在
 * 组件内部渲染的文字（OutlinedTextField 的输入/占位/标签、组件
 * 自带 String 槽），它们只经主题 Typography 取字体；② Canvas
 * drawText（统计图 x 轴标签，见 ListeningStatsScreen 的单独处理）；
 * ③ 原生 View（悬浮歌词 TextView，见 FloatingLyrics 的单独处理）。
 * 路径 ① 是「全局」的主漏点：主题 Typography 用 InterFamily，而
 * Compose ui-text 1.12.1 的字体解析是「单 Typeface 制」——本轮对
 * 缓存 AAR 重新 javap 核实：FontMatcher 先按 (字重, 样式) 精确匹
 * 配收集整族（族序不变），AsyncFontListLoader 按序加载、定格在
 * 第一个加载成功的字体上，整段文字只用这一个原生 Typeface；全
 * AAR 无 TypefaceCustomFallbackBuilder，族内没有逐字回退，缺字
 * 只能落 Android 系统字体链（三星 = 其系统 CJK 常规字重）。
 * InterFamily 的 Bold 匹配序是 [Inter, 苹方, JP, KR]，定格 Inter，
 * 汉字必然落系统字体——0131 文件头记的 firstOrNull 结论对
 * 1.12.1 仍成立，这就是主题文案汉字在真机上不是苹方的机制根因。
 *
 * 修法（机制层）：主题 Typography 改用 [ChromeFamily]——族序把
 * 苹方 Bold 放在第一位，「第一个加载成功的字体」即苹方，汉字在
 * 任何经主题取字体的路径上都由包内苹方渲染，结构上不可能落系
 * 统 CJK。代价如实记：Material3 内部渲染的拉丁文（如输入框里输
 * 入的英文）会走苹方的拉丁字形而非 Inter——单 Typeface 制下
 * 「拉丁 Inter + 汉字苹方」在同一段未分段文字里不可兼得，优先
 * 保用户本条要的汉字苹方；App 代码直调的文字不受影响（TokiText
 * 对纯拉丁文本显式用 InterFamily，见 TokiText.tokiBaseFamily
 * 本轮改动）。族只声明 Bold（全局粗体口径）；非 Bold 请求经
 * FontMatcher 的就近字重规则仍落到这组 Bold 字体上，第一位仍
 * 是苹方。JP/KR 排在苹方之后、Inter 之前：仅作苹方加载失败时
 * 的族内兜底顺序（与 cjkFallbackOrder 同序），Inter 垫底。
 */
internal val chromeFontOrder = listOf(
    R.font.pingfang_bold, R.font.noto_sans_jp_bold, R.font.noto_sans_kr, R.font.inter,
)

val ChromeFamily: FontFamily = FontFamily(
    chromeFontOrder.map { res ->
        if (res == R.font.inter) latinVariableFont(res, FontWeight.Bold) else Font(res, weight = FontWeight.Bold)
    },
)

/**
 * 本轮（0133）第 3 条：页名专用展示字体 Fredoka SemiBold（用户截
 * 图点名的圆体字），只用于改名后的页名标签 "Home" / "Library"
 * （悬浮标题栏的页名标题、底部胶囊的长按标签）。来源：Google
 * Fonts 官方仓库 google/fonts 的 ofl/fredoka 可变字体
 * （Fredoka[wdth,wght].ttf，轴 wght 300–700 / wdth 75–125），
 * 用 fontTools instancer 在 wght=600、wdth=100 处实例化为静态
 * 文件 fredoka_semibold.ttf（50,096 B，usWeightClass 600、无
 * fvar），SIL Open Font License 1.1（OFL，可打包分发）。只含
 * 拉丁字形（335 字形）——页名是纯拉丁文，不参与 CJK 路由。
 */
val FredokaFamily: FontFamily = FontFamily(
    Font(R.font.fredoka_semibold, weight = FontWeight.SemiBold),
)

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
