package com.tokimusic.desktop.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tokimusic.desktop.AppState
import com.tokimusic.desktop.ui.components.TokiText
import com.tokimusic.desktop.ui.components.daysSince

/**
 * 成就页数据与呈现（Android ui/settings/SettingsScreen.kt 的
 * JoinedDayEntry / joinedDaysEntries / achievementDetail /
 * achievementsSection / AchievementSourceRow / AchievementDetailPane
 * 逐值移植，0141 节点 4）：结构 = 来源列表 + 来源详情，Pad 与紧凑
 * 形态同构、只是呈现方式不同——
 * - Pad：本 section 在「我的」主从布局的右区（6）内再分 4:6：左（4）
 *   来源文本列表（源名 + 加入日期），右（6）选中来源的详情区（底色
 *   延展到区底）。选中缺省 = 第一项（主从惯例恒有选中），点行切换。
 * - 紧凑：一级 = 来源文本列表（整页），点一行进二级详情页（同款
 *   详情区整页呈现），返回先关详情（壳标题栏钮承担，见 Mine）。
 * 未登录任何源时列表侧显示空态。QQMusic 不显示（接口不返回注册时间）。
 * 桌面图标差异：Android 用打包矢量（应用图标 / 网易云源标）；桌面
 * TokiMusic 用打包的 icon.png，NeteaseMusic 品牌矢量未打包，用品牌色
 * #FF5757 的 MusicNote 形替代（与设置源行同口径，见 0141 差异清单）。
 */

/** 加入天数的一行（label + 天数；days 为 null 时显示「—」）。
 *  joinedDateText = 加入日期数字文本（yyyy-MM-dd），列表的 X/Y 位显示它。 */
data class JoinedDayEntry(val label: String, val days: Int?, val joinedDateText: String? = null)

/** 加入日期的数字格式（Android formatJoinDate 逐字移植，纯函数）：
 *  yyyy-MM-dd、UTC（固定时区，设备时区不影响日期）。 */
fun formatJoinDate(epochMs: Long): String {
    val fmt = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
    fmt.timeZone = java.util.TimeZone.getTimeZone("UTC")
    return fmt.format(java.util.Date(epochMs))
}

/**
 * 成就页的加入天数行（Android joinedDaysEntries 逐字移植，纯函数）——
 * TokiMusic（首次登录时间起算，需 > 0 才出现）、NeteaseMusic
 * （createDays，< 0 时 days 为 null）。QQMusic 不显示。未登录的源不显示。
 * joinedDateText 口径：TokiMusic 是本地 firstLoginMs 的真实日期；
 * NeteaseMusic 网易云不给可用注册时间戳（createTime 恒 -1），日期只能
 * 由服务端 createDays 反推（now − createDays 天），误差至多一天；
 * 详情区的大数字用 createDays 原值、不经反推。
 */
fun joinedDaysEntries(
    firstLoginMs: Long,
    neteaseCreateDays: Int?,
    nowMs: Long,
): List<JoinedDayEntry> {
    val entries = mutableListOf<JoinedDayEntry>()
    if (firstLoginMs > 0L) {
        entries += JoinedDayEntry(
            "TokiMusic",
            daysSince(firstLoginMs, nowMs).toInt(),
            joinedDateText = formatJoinDate(firstLoginMs),
        )
    }
    if (neteaseCreateDays != null) {
        entries += JoinedDayEntry(
            "NeteaseMusic",
            if (neteaseCreateDays >= 0) neteaseCreateDays else null,
            joinedDateText = if (neteaseCreateDays >= 0) formatJoinDate(nowMs - neteaseCreateDays * 86_400_000L) else null,
        )
    }
    return entries
}

/** 成就详情（Android AchievementDetail / AchievementLabels 逐字移植，
 *  纯函数）：名称、说明、进度/解锁状态。文案为简体中文定值（桌面文案
 *  写死口径，与 Android 默认标签一致）。 */
data class AchievementDetail(
    val title: String,
    val description: String,
    val progressText: String,
    val statusText: String,
)

data class AchievementLabels(
    val tokiTitle: String = "TokiMusic 陪伴",
    val tokiDesc: String = "从第一次在 TokiMusic 登录起计算的陪伴天数。",
    val neteaseTitle: String = "NeteaseMusic 陪伴",
    val neteaseDesc: String = "NeteaseMusic 账号的注册天数，由 NeteaseMusic 返回。",
    val joinedDaysTemplate: String = "已加入 %1\$d 天",
    val joinedDaysUnknown: String = "已加入 — 天",
    val achieved: String = "已达成",
    val achievedDaysUnknown: String = "已达成（天数未知）",
)

fun achievementDetail(entry: JoinedDayEntry, labels: AchievementLabels = AchievementLabels()): AchievementDetail = when (entry.label) {
    "TokiMusic" -> AchievementDetail(
        title = labels.tokiTitle,
        description = labels.tokiDesc,
        progressText = entry.days?.let { labels.joinedDaysTemplate.format(it) } ?: labels.joinedDaysUnknown,
        statusText = labels.achieved,
    )
    "NeteaseMusic" -> AchievementDetail(
        title = labels.neteaseTitle,
        description = labels.neteaseDesc,
        progressText = entry.days?.let { labels.joinedDaysTemplate.format(it) } ?: labels.joinedDaysUnknown,
        statusText = if (entry.days != null) labels.achieved else labels.achievedDaysUnknown,
    )
    else -> AchievementDetail(
        title = entry.label,
        description = "",
        progressText = entry.days?.let { labels.joinedDaysTemplate.format(it) } ?: labels.joinedDaysUnknown,
        statusText = labels.achieved,
    )
}

/**
 * 成就 section（Android achievementsSection）：作为「我的」二级页的
 * LazyListScope 内容。Pad 分支是一个满高 item（左列表 4 + 右详情 6）；
 * 紧凑分支 detail 打开时只发一个满高详情 item，否则标题/行/尾注逐项。
 */
fun LazyListScope.achievementsSection(
    state: AppState,
    pad: Boolean = false,
    detailLabel: String? = null,
    onOpenDetail: (String) -> Unit = {},
) {
    val entries = joinedDaysEntries(
        state.settings.firstLoginMs,
        state.profile?.createDays,
        System.currentTimeMillis(),
    )
    if (pad) {
        item {
            if (entries.isEmpty()) {
                TokiText(
                    "登录后查看加入天数",
                    Modifier.padding(horizontal = 4.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            } else {
                val selected = entries.firstOrNull { it.label == detailLabel } ?: entries.first()
                Row(Modifier.fillMaxWidth().fillParentMaxHeight()) {
                    Column(Modifier.weight(4f).fillMaxHeight().padding(end = 16.dp)) {
                        TokiText("加入天数", Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(12.dp))
                        for (entry in entries) {
                            AchievementSourceRow(entry, selected = entry.label == selected.label) { onOpenDetail(entry.label) }
                        }
                        Spacer(Modifier.height(12.dp))
                        TokiText(
                            "更多成就即将到来",
                            Modifier.padding(horizontal = 4.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    AchievementDetailPane(selected, Modifier.weight(6f).fillMaxHeight())
                }
            }
        }
        return
    }
    val detail = entries.firstOrNull { it.label == detailLabel }
    if (detail != null) {
        item {
            AchievementDetailPane(detail, Modifier.fillMaxWidth().fillParentMaxHeight())
        }
        return
    }
    item {
        // 标题不自带上下边距——组间 12dp 由列的 spacedBy 给。
        TokiText("加入天数", Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.titleMedium)
    }
    if (entries.isEmpty()) {
        item {
            TokiText(
                "登录后查看加入天数",
                Modifier.padding(horizontal = 4.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    } else {
        items(entries.size) { i ->
            val entry = entries[i]
            AchievementSourceRow(entry, selected = false) { onOpenDetail(entry.label) }
        }
    }
    item {
        TokiText(
            "更多成就即将到来",
            Modifier.padding(horizontal = 4.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

/** 成就来源列表的一行：源名 + 加入日期两行文本；Pad 上选中行走
 *  primaryContainer 选中态，紧凑形态行无选中态（点按即进二级页）。 */
@Composable
private fun AchievementSourceRow(entry: JoinedDayEntry, selected: Boolean, onClick: () -> Unit) {
    Column(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        TokiText(
            entry.label,
            style = MaterialTheme.typography.titleMedium,
            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else Color.Unspecified,
        )
        entry.joinedDateText?.let { date ->
            TokiText(
                date,
                style = MaterialTheme.typography.bodyMedium,
                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * 成就来源详情区（Android AchievementDetailPane，Pad「6」区与紧凑
 * 二级页共用）：surfaceContainerHigh 底色区，上两角 28dp 圆角、下边
 * 不封口（区高由调用方给满，底色直延到区域底边）；内容居左——左上
 * 来源标（72dp），其下成就内容（标题/说明/状态），左下是「源名 /
 * 已加入天数 / 80sp 天数数字 + 天」块（weight 弹簧压到底部）。
 * 天数未知时数字位显示「—」。
 */
@Composable
private fun AchievementDetailPane(entry: JoinedDayEntry, modifier: Modifier = Modifier) {
    val detail = achievementDetail(entry)
    Box(
        modifier
            .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        ) {
            AchievementSourceMark(entry.label)
            Spacer(Modifier.height(20.dp))
            TokiText(detail.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            if (detail.description.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                TokiText(detail.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(12.dp))
            TokiText("状态：${detail.statusText}", style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.weight(1f))
            Spacer(Modifier.height(24.dp))
            TokiText(entry.label, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            TokiText("已加入天数", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(verticalAlignment = Alignment.Bottom) {
                TokiText(
                    entry.days?.toString() ?: "—",
                    style = TextStyle(fontSize = 80.sp, fontWeight = FontWeight.Bold),
                )
                Spacer(Modifier.width(8.dp))
                TokiText(
                    "天",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(bottom = 14.dp),
                )
            }
        }
    }
}

/** 来源标（72dp）：TokiMusic = 打包应用图标；NeteaseMusic 品牌矢量
 *  未打包，用品牌色 #FF5757 的 MusicNote 形替代（差异清单第 8/25 条）。 */
@Composable
private fun AchievementSourceMark(label: String) {
    if (label == "TokiMusic") {
        Image(
            painterResource("icon.png"),
            contentDescription = null,
            modifier = Modifier.size(72.dp),
        )
    } else {
        Icon(
            Icons.Rounded.MusicNote,
            contentDescription = null,
            tint = Color(0xFFFF5757),
            modifier = Modifier.size(72.dp),
        )
    }
}
