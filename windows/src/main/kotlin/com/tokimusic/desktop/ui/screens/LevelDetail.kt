package com.tokimusic.desktop.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.tokimusic.desktop.AppState
import com.tokimusic.desktop.player.formatPointCount
import com.tokimusic.desktop.player.levelEarningRows
import com.tokimusic.desktop.ui.components.TokiText
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * 进度条数值标签的水平偏移（px，Android LevelDetailScreen 同名纯函数
 * 逐字移植）：标签中心锚在填充前缘（progress × 条宽），再钳制到
 * [留白， 条宽 − 标签宽 − 留白]——标签整体始终留在条内、两端不贴边；
 * 条太窄时留白对称收缩（留白 ≤ 可用行程的一半）。
 */
fun levelProgressLabelOffsetPx(barWidthPx: Int, labelWidthPx: Int, progress: Float, insetPx: Int = 0): Int {
    if (barWidthPx <= 0 || labelWidthPx <= 0) return 0
    val travel = max(0, barWidthPx - labelWidthPx)
    val inset = min(insetPx.coerceAtLeast(0), travel / 2)
    val fillEdge = (barWidthPx * progress.coerceIn(0f, 1f)).roundToInt()
    return (fillEdge - labelWidthPx / 2).coerceIn(inset, travel - inset)
}

/**
 * 音乐等级详情页（Android ui/library/LevelDetailScreen.kt 逐值移植）：
 * 从资料库等级块点入的二级页。内容：大字号当前等级 → 本级进度条
 * （当前总积分标签跟随填充前缘、条下左本级下限 / 右下一级门槛）→
 * 「达成条件」+ 今日总积分 → 达成条件逐行（听歌时长 / 整首听完奖励，
 * 各带今日进度条）。数字全部来自 MusicLevel 纯函数与 MusicLevelStore
 * 快照（AppState.musicLevelSnapshot），不另算。标题栏的 beta 徽章由
 * 壳承担（与 Android 同口径）。
 */
@Composable
fun LevelDetailScreen(
    state: AppState,
    topPadding: Dp,
    bottomPadding: Dp,
) {
    val snapshot = remember { state.musicLevelSnapshot() }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = topPadding + 8.dp, bottom = bottomPadding),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(16.dp),
    ) {
        item {
            TokiText(
                if (snapshot.isMaxLevel) "Lv.${snapshot.level} · 满级" else "Lv.${snapshot.level}",
                Modifier.padding(horizontal = 24.dp),
                style = MaterialTheme.typography.displayMedium,
                fontWeight = FontWeight.Bold,
            )
        }
        item {
            Column(Modifier.padding(horizontal = 24.dp)) {
                BoxWithConstraints(
                    Modifier.fillMaxWidth().height(28.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                ) {
                    val density = LocalDensity.current
                    val barWidthPx = with(density) { maxWidth.roundToPx() }
                    val labelInsetPx = with(density) { 6.dp.roundToPx() }
                    var labelWidthPx by remember { mutableStateOf(0) }
                    androidx.compose.foundation.layout.Box(
                        Modifier.fillMaxWidth(snapshot.progress)
                            .height(28.dp)
                            .background(MaterialTheme.colorScheme.primary),
                    )
                    androidx.compose.foundation.layout.Box(
                        Modifier.align(Alignment.CenterStart)
                            .offset {
                                IntOffset(
                                    levelProgressLabelOffsetPx(barWidthPx, labelWidthPx, snapshot.progress, labelInsetPx),
                                    0,
                                )
                            }
                            .onSizeChanged { labelWidthPx = it.width }
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                        TokiText(
                            formatPointCount(snapshot.totalPoints),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth()) {
                    TokiText(
                        formatPointCount(snapshot.levelFloor),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.weight(1f))
                    TokiText(
                        if (snapshot.isMaxLevel) "满级" else formatPointCount(snapshot.nextLevelFloor ?: snapshot.levelFloor),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        item {
            Column(Modifier.padding(horizontal = 24.dp)) {
                TokiText("达成条件", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                TokiText(
                    "今日总积分 ${snapshot.todayPoints} / ${snapshot.dailyCap} 分（每日上限）",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        for (row in levelEarningRows(snapshot)) {
            item(key = row.title) {
                Column(Modifier.padding(horizontal = 24.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            TokiText(row.title, style = MaterialTheme.typography.titleMedium)
                            TokiText(
                                row.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TokiText(row.progressText, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { row.fraction },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                    )
                }
            }
        }
    }
}
