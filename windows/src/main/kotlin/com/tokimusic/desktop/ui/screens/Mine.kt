package com.tokimusic.desktop.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tokimusic.desktop.AppState
import com.tokimusic.desktop.Page
import com.tokimusic.desktop.ui.components.CoverImage
import com.tokimusic.desktop.ui.components.SectionTitle
import com.tokimusic.desktop.ui.layout.JoinDates
import com.tokimusic.desktop.ui.layout.LayoutMath
import com.tokimusic.desktop.ui.theme.TokiSpace
import java.time.LocalDate
import kotlin.math.roundToInt

private enum class MineSub { Account, Settings, About }

/**
 * Mine (0136 item 10): on Pad/Wide a SLIDING master-detail — one 360ms progress drives
 * everything: the account column slides out to the left, the entries column moves
 * 6 -> 4 shares, and the sub-page slides into the freed 6 shares. Compact windows use
 * the phone form: entries as a level-1 page, sub-pages as level-2 pages.
 */
@Composable
fun MineScreen(state: AppState) {
    var sub by remember { mutableStateOf<MineSub?>(null) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val windowWidth = maxWidth
        val pad = LayoutMath.isPadLayout(windowWidth.value)
        if (pad) {
            val progress by animateFloatAsState(
                targetValue = if (sub == null) 0f else 1f,
                animationSpec = tween(durationMillis = 360),
                label = "mineSlide",
            )
            val density = LocalDensity.current
            val totalPx = with(density) { maxWidth.toPx() }
            fun tenthsPx(tenths: Float): Int = (totalPx * tenths / 10f).roundToInt()
            Box(Modifier.fillMaxSize()) {
                // Account column (4 shares): slides out to the left.
                Box(
                    Modifier.offset { IntOffset(-tenthsPx(4f * progress), 0) }
                        .width((windowWidth.value * 0.4f).dp).fillMaxHeight()
                        .padding(start = TokiSpace.pageMargin, top = TokiSpace.xl),
                ) { AccountColumn(state) }
                // Entries column: 6 shares at rest -> 4 shares when a sub-page is open.
                Box(
                    Modifier.offset { IntOffset(tenthsPx(4f - 4f * progress), 0) }
                        .width((windowWidth.value * (6f - 2f * progress) / 10f).dp).fillMaxHeight()
                        .padding(top = TokiSpace.xl, end = TokiSpace.lg),
                ) {
                    MineEntries(state, sub) { sub = it }
                }
                // Sub-page: slides in from the right into 6 shares.
                if (progress > 0.01f) {
                    Box(
                        Modifier.offset { IntOffset(tenthsPx(10f - 6f * progress), 0) }
                            .width((windowWidth.value * 0.6f).dp).fillMaxHeight()
                            .padding(top = TokiSpace.xl, end = TokiSpace.pageMargin),
                    ) {
                        sub?.let { MineSubPage(state, it) { sub = null } }
                    }
                }
            }
        } else {
            val current = sub
            if (current == null) {
                LazyColumn(Modifier.fillMaxSize().padding(horizontal = TokiSpace.pageMargin)) {
                    item {
                        Spacer(Modifier.height(TokiSpace.xl))
                        AccountColumn(state)
                        Spacer(Modifier.height(TokiSpace.lg))
                    }
                    item { MineEntries(state, null) { sub = it } }
                    item { Spacer(Modifier.height(120.dp)) }
                }
            } else {
                Column(Modifier.fillMaxSize()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { sub = null }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                        }
                        Text(MineSubPageTitle(current), style = MaterialTheme.typography.titleLarge)
                    }
                    MineSubPage(state, current) { sub = null }
                }
            }
        }
    }
}

@Composable
private fun AccountColumn(state: AppState) {
    Column {
        val p = state.profile
        if (p != null) {
            CoverImage(p.avatarUrl, 72.dp, 36.dp)
            Spacer(Modifier.height(TokiSpace.md))
            Text(p.nickname, style = MaterialTheme.typography.headlineSmall)
            Text(
                "Lv.${p.level} · 关注 ${p.follows} · 粉丝 ${p.followeds}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.secondary,
            )
        } else {
            Text("未登录", style = MaterialTheme.typography.headlineSmall)
            Text(
                "扫码登录网易云账号后，这里显示你的账号信息。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.secondary,
            )
        }
    }
}

@Composable
private fun MineEntries(state: AppState, selected: MineSub?, onSelect: (MineSub?) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(TokiSpace.sm)) {
        Text("我的", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(TokiSpace.sm))
        MineEntryRow("账号", selected == MineSub.Account) { onSelect(MineSub.Account) }
        MineEntryRow("成就") { state.page = Page.Achievements }
        MineEntryRow("设置", selected == MineSub.Settings) { onSelect(MineSub.Settings) }
        MineEntryRow("关于", selected == MineSub.About) { onSelect(MineSub.About) }
    }
}

@Composable
private fun MineEntryRow(label: String, selected: Boolean = false, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 14.dp, horizontal = 4.dp),
    ) {
        Text(
            label,
            style = MaterialTheme.typography.titleMedium,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        )
    }
}

private fun MineSubPageTitle(sub: MineSub): String = when (sub) {
    MineSub.Account -> "账号"
    MineSub.Settings -> "设置"
    MineSub.About -> "关于"
}

@Composable
private fun MineSubPage(state: AppState, sub: MineSub, onClose: () -> Unit) {
    LazyColumn(Modifier.fillMaxSize()) {
        item {
            SectionTitle(MineSubPageTitle(sub), trailing = if (sub == MineSub.Account) "beta" else null)
            Spacer(Modifier.height(TokiSpace.lg))
        }
        when (sub) {
            MineSub.Account -> item {
                val p = state.profile
                Column(verticalArrangement = Arrangement.spacedBy(TokiSpace.md)) {
                    if (p != null) {
                        Text("昵称：${p.nickname}")
                        Text("等级：Lv.${p.level}")
                        Text("累计听歌：${p.listenSongs} 首")
                        Text("已加入网易云：${p.createDays} 天")
                        Text("退出登录", color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.clickable { state.logout() }.padding(vertical = 8.dp))
                    } else {
                        Text("还没有登录。", color = MaterialTheme.colorScheme.secondary)
                        Text("扫码登录", color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.clickable { state.page = Page.Login }.padding(vertical = 8.dp))
                    }
                }
            }
            MineSub.Settings -> item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("深色模式")
                        Text("默认深色；关闭后使用浅色配色（与 Android 端同一套配对色值）。",
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.secondary)
                    }
                    Switch(checked = state.darkTheme, onCheckedChange = { state.darkTheme = it })
                }
            }
            MineSub.About -> item {
                Column(verticalArrangement = Arrangement.spacedBy(TokiSpace.sm)) {
                    Text("TokiMusic for Windows 0.1.0")
                    Text("设计系统：TokiUI（TokiUI for Music 规范，与 Android 端同一套数值）。",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.secondary)
                    Text("数据直连网易云（weapi/eapi），不经过自建服务器。",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.secondary)
                }
            }
        }
        item { Spacer(Modifier.height(120.dp)) }
    }
}

/**
 * Achievements (0136 item 11): beta badge; Pad/Wide 4:6 — left the source list
 * (TokiMusic X / NeteaseMusic Y with join dates), right the detail pane:
 * surfaceContainerHigh, top corners 28dp, colour running to the bottom edge, the
 * source logo at top-left, and bottom-left the source name, 「已加入天数」 and the
 * huge days figure (80sp). Compact: list level-1, detail level-2.
 * Data rules: NetEase days = server createDays (the date is derived, error <= 1 day);
 * TokiMusic days = local first-run timestamp (the desktop analogue of firstLoginMs).
 */
@Composable
fun AchievementsScreen(state: AppState) {
    val nowMs = System.currentTimeMillis()
    val sources = listOf(
        AchievementsSourceData(
            "TokiMusic",
            JoinDates.daysSince(state.settings.firstRunMs, nowMs),
            JoinDates.formatJoinDate(state.settings.firstRunMs),
        ),
        AchievementsSourceData(
            "NeteaseMusic",
            state.profile?.createDays ?: 0,
            state.profile?.let { JoinDates.joinDateFromDays(it.createDays, LocalDate.now()) } ?: "未登录",
        ),
    )
    var selected by remember { mutableStateOf(0) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val windowWidth = maxWidth
        val pad = LayoutMath.isPadLayout(windowWidth.value)
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = TokiSpace.lg, vertical = TokiSpace.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { state.page = Page.Mine }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                }
                Text("成就", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.width(TokiSpace.sm))
                BetaBadge()
            }
            if (pad) {
                val widths = LayoutMath.paneWidths(windowWidth.value - 48f, 24f, 4f, 6f)
                Row(
                    Modifier.fillMaxSize().padding(horizontal = TokiSpace.pageMargin),
                    horizontalArrangement = Arrangement.spacedBy(TokiSpace.xl),
                ) {
                    Column(Modifier.width(widths[0].dp), verticalArrangement = Arrangement.spacedBy(TokiSpace.sm)) {
                        sources.forEachIndexed { i, s ->
                            AchievementSourceRow(s.name, s.joinDate, i == selected) { selected = i }
                        }
                    }
                    AchievementDetail(sources[selected], Modifier.width(widths[1].dp).fillMaxHeight())
                }
            } else {
                Column(Modifier.fillMaxSize().padding(horizontal = TokiSpace.pageMargin)) {
                    sources.forEachIndexed { i, s ->
                        AchievementSourceRow(s.name, s.joinDate, i == selected) { selected = i }
                    }
                    Spacer(Modifier.height(TokiSpace.lg))
                    AchievementDetail(sources[selected], Modifier.fillMaxWidth().weight(1f))
                }
            }
        }
    }
}

@Composable
fun BetaBadge() {
    Box(
        Modifier.clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.primaryContainer)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text("beta", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
    }
}

@Composable
private fun AchievementSourceRow(name: String, joinDate: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 14.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            name, style = MaterialTheme.typography.titleMedium,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.weight(1f))
        Text(joinDate, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.secondary)
    }
}

@Composable
private fun AchievementDetail(s: AchievementsSourceData, modifier: Modifier) {
    Box(
        modifier
            .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(TokiSpace.xl),
    ) {
        Text(s.name.first().toString(), style = MaterialTheme.typography.displayMedium, modifier = Modifier.align(Alignment.TopStart))
        Column(Modifier.align(Alignment.BottomStart)) {
            Text(s.name, style = MaterialTheme.typography.titleMedium)
            Text("已加入天数", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.secondary)
            Row(verticalAlignment = Alignment.Bottom) {
                Text(s.days.toString(), style = MaterialTheme.typography.displayLarge.copy(fontSize = 80.sp))
                Text("天", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(bottom = 10.dp))
            }
        }
    }
}

/** Flat data holder so AchievementDetail stays a plain composable. */
data class AchievementsSourceData(val name: String, val days: Int, val joinDate: String)
