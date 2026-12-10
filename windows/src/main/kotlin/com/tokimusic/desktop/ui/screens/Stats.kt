package com.tokimusic.desktop.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tokimusic.desktop.AppState
import com.tokimusic.desktop.data.RecordItem
import com.tokimusic.desktop.data.Song
import com.tokimusic.desktop.player.PlayEventLog
import com.tokimusic.desktop.player.Retrospective
import com.tokimusic.desktop.ui.components.SectionTitle
import com.tokimusic.desktop.ui.components.SongRow
import com.tokimusic.desktop.ui.components.TokiPillGroup
import com.tokimusic.desktop.ui.components.TokiText
import com.tokimusic.desktop.ui.components.formatHours
import java.time.LocalDate
import java.time.ZoneId

/** 时长文本（Android formatLongDuration 同口径）：满 1 小时用 h 格式，不足 1 小时写「X 分钟」。 */
fun formatLongDuration(ms: Long): String {
    val minutes = ms / 60_000
    return if (minutes >= 60) formatHours(minutes) else "$minutes 分钟"
}

private fun dayStartMs(date: LocalDate): Long =
    date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

// ---------------------------------------------------------------------------
// 听歌统计（本地数据）
// ---------------------------------------------------------------------------

private enum class StatsGranularity(val label: String) { Day("日"), Month("月"), Year("年") }

/** 一个统计周期：标题 + [起， 止）毫秒 + 柱状图分桶（标签 to 毫秒）。 */
private data class StatsPeriod(
    val label: String,
    val startMs: Long,
    val endMs: Long,
    val buckets: List<Pair<String, Long>>,
)

private fun statsPeriod(state: AppState, granularity: StatsGranularity, offset: Int): StatsPeriod {
    val store = state.statsStore
    val today = LocalDate.now()
    return when (granularity) {
        StatsGranularity.Day -> {
            // 日粒度 = 以选中日结尾的 30 天逐日（日级数据只有
            // PlaybackStatsStore 的日桶，永不瘦身、口径精确）。
            val end = today.plusDays(offset.toLong() * 30)
            val days = (29 downTo 0).map { back ->
                val d = end.minusDays(back.toLong())
                (if (back % 7 == 0) "${d.monthValue}/${d.dayOfMonth}" else "") to store.dayMillis(d)
            }
            StatsPeriod(
                label = "${end.minusDays(29)} – $end",
                startMs = dayStartMs(end.minusDays(29)),
                endMs = dayStartMs(end.plusDays(1)),
                buckets = days,
            )
        }
        StatsGranularity.Month -> {
            val base = today.withDayOfMonth(1).plusMonths(offset.toLong())
            val days = store.monthDays(base.year, base.monthValue)
                .map { (d, ms) -> (if (d.dayOfMonth % 5 == 1) "${d.dayOfMonth}" else "") to ms }
            StatsPeriod(
                label = "${base.year} 年 ${base.monthValue} 月",
                startMs = dayStartMs(base),
                endMs = dayStartMs(base.plusMonths(1)),
                buckets = days,
            )
        }
        StatsGranularity.Year -> {
            val year = today.year + offset
            val months = store.yearMonths(year).map { (m, ms) -> "${m}月" to ms }
            StatsPeriod(
                label = "$year 年",
                startMs = dayStartMs(LocalDate.of(year, 1, 1)),
                endMs = dayStartMs(LocalDate.of(year + 1, 1, 1)),
                buckets = months,
            )
        }
    }
}

/**
 * 听歌统计页（0148 任务 3 ③；Android ui/stats/ListeningStatsScreen 的
 * 桌面移植核心形态）：粒度（日/月/年）+ 周期前后翻 + 周期总时长 +
 * 分桶柱状图 + 区间内最常听歌曲 / 歌手。数据全部来自本机：
 * 时长走 PlaybackStatsStore 的日桶（永不瘦身），歌曲/歌手走
 * PlayEventLog 原始事件 + 月度聚合（Retrospective.topSongsInRange
 * 的合并口径，过去月份靠聚合保真）。没有数据就如实空态。
 */
@Composable
fun ListeningStatsScreen(
    state: AppState,
    topPadding: Dp,
    bottomPadding: Dp,
) {
    var granularity by remember { mutableStateOf(StatsGranularity.Month) }
    var offset by remember { mutableIntStateOf(0) }
    val period = remember(granularity, offset, state.localStats) { statsPeriod(state, granularity, offset) }
    val totalMs = period.buckets.sumOf { it.second }

    var topSongs by remember { mutableStateOf<List<Song>>(emptyList()) }
    var topArtists by remember { mutableStateOf<List<Pair<String, Long>>>(emptyList()) }
    LaunchedEffect(period.startMs, period.endMs) {
        val events = state.playEventLog.recentEvents(PlayEventLog.MAX_RAW_EVENTS)
        val songAggs = state.playEventLog.monthlySongAggregates()
        val counts = Retrospective.topSongsInRange(events, songAggs, period.startMs, period.endMs, limit = 10)
        val byKey = state.songCache.all()
        topSongs = counts.mapNotNull { byKey[it.source to it.songId] }
        // 歌手榜：原始事件逐条计 + 整月落在区间内的月度歌手聚合
        // （与 topSongsInRange 同一合并规则，不重复计数）。
        val artistMs = HashMap<String, Long>()
        for (e in events) {
            if (e.playedAtMs in period.startMs until period.endMs) {
                for (name in e.artistNames) artistMs[name] = (artistMs[name] ?: 0L) + e.playedSeconds * 1000
            }
        }
        for (agg in state.playEventLog.monthlyArtistAggregates()) {
            val monthStart = Retrospective.monthStartMs(agg.monthKey)
            val monthEnd = Retrospective.monthStartMs(agg.monthKey + 1)
            if (monthStart >= period.startMs && monthEnd <= period.endMs) {
                artistMs[agg.artistName] = (artistMs[agg.artistName] ?: 0L) + agg.seconds * 1000
            }
        }
        topArtists = artistMs.entries.sortedByDescending { it.value }.take(10).map { it.key to it.value }
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = topPadding + 8.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            TokiPillGroup(
                options = StatsGranularity.entries.map { it.label },
                selectedIndex = StatsGranularity.entries.indexOf(granularity),
                onSelect = {
                    granularity = StatsGranularity.entries[it]
                    offset = 0
                },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
            )
        }
        item {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TokiText(period.label, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                Box(
                    Modifier.size(36.dp).clickable { offset -= 1 },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.ChevronLeft, contentDescription = "上一周期") }
                Box(
                    Modifier.size(36.dp).clickable(enabled = offset < 0) { offset += 1 },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.ChevronRight,
                        contentDescription = "下一周期",
                        tint = if (offset < 0) MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                    )
                }
            }
        }
        item {
            Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp)) {
                TokiText(formatLongDuration(totalMs), style = MaterialTheme.typography.headlineLarge)
                TokiText(
                    "本机记录的实际播放时长",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        item {
            val barColor = MaterialTheme.colorScheme.primary
            val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
            Canvas(
                Modifier.fillMaxWidth().padding(horizontal = 24.dp).height(120.dp),
            ) {
                val max = period.buckets.maxOfOrNull { it.second } ?: 0L
                if (period.buckets.isEmpty()) return@Canvas
                val slot = size.width / period.buckets.size
                val barWidth = (slot * 0.62f).coerceAtLeast(2f)
                period.buckets.forEachIndexed { i, (_, ms) ->
                    val x = slot * i + (slot - barWidth) / 2
                    drawRoundRect(
                        color = trackColor,
                        topLeft = Offset(x, 0f),
                        size = Size(barWidth, size.height),
                        cornerRadius = CornerRadius(barWidth / 2, barWidth / 2),
                    )
                    if (max > 0 && ms > 0) {
                        val h = (size.height * (ms.toFloat() / max)).coerceAtLeast(4f)
                        drawRoundRect(
                            color = barColor,
                            topLeft = Offset(x, size.height - h),
                            size = Size(barWidth, h),
                            cornerRadius = CornerRadius(barWidth / 2, barWidth / 2),
                        )
                    }
                }
            }
        }
        if (topSongs.isEmpty() && topArtists.isEmpty()) {
            item {
                TokiText(
                    "这段时间还没有播放记录",
                    Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            if (topSongs.isNotEmpty()) {
                item { SectionTitle("最常听的歌曲") }
                itemsIndexed(topSongs) { i, song ->
                    SongRow(song, onLongPress = { state.openSongActions(it) }) {
                        state.playSongs(topSongs, i)
                    }
                }
            }
            if (topArtists.isNotEmpty()) {
                item { SectionTitle("最常听的歌手") }
                items(topArtists) { (name, ms) ->
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TokiText(name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                        TokiText(
                            formatLongDuration(ms),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        item { Spacer(Modifier.height(8.dp)) }
    }
}

// ---------------------------------------------------------------------------
// 网易云收听报告
// ---------------------------------------------------------------------------

private enum class ReportRange(val label: String) { Week("周"), Year("年") }

/**
 * 网易云收听报告页（0148 任务 3 ③；Android ui/stats/
 * NeteaseReportScreen.kt 逐口径移植）：周 = 本周榜单（user/record
 * type=1）、年 = 累计榜单（type=0）——网易云接口只提供这两档，没有
 * 按月切片（月档位在 Android 已删除，桌面不复活）。时长是榜单内
 * Σ（单曲时长 × 播放次数）的估算（带「估算」标注）；年档当累计
 * 听歌首数大于榜单返回条数时明示覆盖缺口，不伪造总数。
 */
@Composable
fun NeteaseReportScreen(
    state: AppState,
    topPadding: Dp,
    bottomPadding: Dp,
) {
    var range by remember { mutableStateOf(ReportRange.Week) }
    LaunchedEffect(Unit) { state.loadWeeklyRecord() }
    val records: List<RecordItem> = when (range) {
        ReportRange.Week -> state.weeklyRecord
        ReportRange.Year -> state.record
    }
    val totalMs = records.sumOf { it.song.durationMs * it.playCount }
    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = topPadding + 8.dp, bottom = bottomPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                TokiPillGroup(
                    options = ReportRange.entries.map { it.label },
                    selectedIndex = ReportRange.entries.indexOf(range),
                    onSelect = { range = ReportRange.entries[it] },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                )
            }
            item {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    TokiText(formatLongDuration(totalMs), style = MaterialTheme.typography.headlineLarge)
                    TokiText(
                        if (range == ReportRange.Week) "本周听歌时长（估算）" else "累计听歌时长（估算）",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    TokiText(
                        "按榜单内歌曲的播放次数 × 时长估算，网易云没有权威总时长字段",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    val listenSongs = state.profile?.listenSongs ?: -1
                    if (range == ReportRange.Year && listenSongs > records.size) {
                        TokiText(
                            "榜单只返回 ${records.size} 首，账号累计听歌 ${listenSongs} 首，榜外部分未计入上面的估算",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            if (records.isEmpty()) {
                item {
                    TokiText(
                        "还没有听歌记录",
                        Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                itemsIndexed(records) { i, r ->
                    SongRow(
                        r.song,
                        index = i,
                        trailingText = "${r.playCount} 次",
                        onOpenArtist = { id -> state.openArtist(id) },
                        onLongPress = { state.openSongActions(it) },
                    ) { state.playSongs(records.map { it.song }, i) }
                }
            }
        }
    }
}
