package com.tokimusic.desktop.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tokimusic.desktop.AppState
import com.tokimusic.desktop.Page
import com.tokimusic.desktop.ui.components.Avatar
import com.tokimusic.desktop.ui.components.OverlayTitleHeader
import com.tokimusic.desktop.ui.components.SegmentPosition
import com.tokimusic.desktop.ui.components.SettingsRow
import com.tokimusic.desktop.ui.components.TokiDialog
import com.tokimusic.desktop.ui.components.TokiGlassIconButton
import com.tokimusic.desktop.ui.components.TokiSettingsCard
import com.tokimusic.desktop.ui.components.TokiText
import com.tokimusic.desktop.ui.components.positionOf
import com.tokimusic.desktop.ui.components.rememberCoverColors
import com.tokimusic.desktop.ui.components.segmentedCorners
import com.tokimusic.desktop.ui.layout.LayoutMath
import com.tokimusic.desktop.ui.theme.TokiLogoutRed
import com.tokimusic.desktop.ui.theme.settingsSheetGlassFallback
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import kotlin.math.roundToInt

/** 「我的」二级页（Android SettingsSub；显示名 0127 第 6 条定版）。 */
private enum class SettingsSub(val title: String) {
    General("通用"), Storage("存储"), Personalize("设计"), Audio("音频"),
    Lyrics("歌词"), Achievements("成就"), Account("账号"),
}

/** 源开关 / 退出登录的二次确认（Android SourceConfirm）。 */
private sealed interface SourceConfirm {
    data class Toggle(val enable: Boolean) : SourceConfirm
    data object Logout : SourceConfirm
}

/** 与 windows/build.gradle.kts 的 version 同步（关于 / 检查更新用）。 */
private const val APP_VERSION = "0.1.30-beta1"
private const val TOKIUI_VERSION = "0.2.0-beta1"

/** Android components/NeteaseBadgeBackground（源图标品牌色 #FF5757）。 */
private val NeteaseBrand = Color(0xFFFF5757)

/**
 * 「我的」页（Android ui/settings/SettingsScreen.kt 的 SettingsOverlay
 * 逐值移植，0141 节点 3）：全屏覆盖页——统一悬浮标题栏（标题随二级
 * 页切换、账号页带 beta 徽章、右上玻璃关闭/返回钮）+ 内容区（横
 * padding 24）。底色：有当前歌曲时走 settingsSheet 玻璃 veil 的桌面
 * 合成色，无当前歌曲回退 surfaceContainerLow（Android 同口径）。
 * Pad = 滑动主从（PadSettingsSlidingLayout）；Compact = 整页切换。
 *
 * 桌面差异（见 0141 NOTES）：登录走扫码弹窗（0141 节点 4 起与
 * Android 同形态）；成就作设置内 sub（节点 4 起，含 Pad 4:6 与紧凑
 * 两级形态）；源行只有 NeteaseMusic 一行（Single 分段），品牌图标未打包、用
 * MusicNote 形 + 品牌色替代；过期提示卡无 AuthState 概念不出现；
 * 歌词页只剩翻译/罗马音两行（实时/锁屏/悬浮歌词桌面无对应功能）；
 * 设计页无语言行（桌面无 i18n 基础设施）；通用页无崩溃日志行
 * （桌面无崩溃记录设施）。
 */
@Composable
fun MineScreen(state: AppState, pad: Boolean) {
    var sub by remember { mutableStateOf<SettingsSub?>(null) }
    val shownGroups = remember { mutableSetOf<String>() }
    val listStates = remember { mutableMapOf<SettingsSub?, LazyListState>() }
    var sourceConfirm by remember { mutableStateOf<SourceConfirm?>(null) }
    var algoNotice by remember { mutableStateOf(false) }
    var updateResult by remember { mutableStateOf<String?>(null) }
    // 扫码登录弹窗（Android SettingsScreen 的 showLogin，0141 节点 4 起
    // 与 Android 同形态，不再走整页）。
    var showLogin by remember { mutableStateOf(false) }
    // 成就详情的选中来源（Android achievementSource）：Pad 时是右区
    // 详情的选中项、紧凑形态非空即二级详情打开；离开成就页时清空
    // （Android LaunchedEffect(sub) 同口径）。
    var achievementSource by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(sub) { if (sub != SettingsSub.Achievements) achievementSource = null }
    val scope = rememberCoroutineScope()

    val currentSong = state.engine.current
    val coverColors = rememberCoverColors(currentSong?.picUrl ?: "")
    val lightMode = !state.darkTheme
    val sheetBg = (if (currentSong != null) settingsSheetGlassFallback(coverColors, lightMode) else null)
        ?: MaterialTheme.colorScheme.surfaceContainerLow

    fun openSub(target: SettingsSub) {
        sub = target
    }

    Box(
        Modifier.fillMaxSize().background(sheetBg),
    ) {
        Column(Modifier.fillMaxSize()) {
            OverlayTitleHeader(
                title = sub?.title ?: "我的",
                onBack = null,
                onHeightMeasured = {},
                strong = true,
                titleBadge = if (sub == SettingsSub.Account || sub == SettingsSub.Achievements) "beta" else null,
                trailing = {
                    TokiGlassIconButton(
                        icon = Icons.Rounded.Close,
                        label = if (sub == null) "关闭" else "返回",
                        strong = true,
                        onClick = {
                            // 成就详情打开时返回先关详情（Android
                            // SettingsOverlay 标题栏钮同口径）。
                            if (sub == SettingsSub.Achievements && achievementSource != null) {
                                achievementSource = null
                            } else if (sub != null) {
                                sub = null
                            } else {
                                state.closeMine()
                            }
                        },
                    )
                },
            )
            Box(Modifier.weight(1f).padding(horizontal = 24.dp)) {
                val subContent: LazyListScope.(SettingsSub) -> Unit = { target ->
                    when (target) {
                        SettingsSub.General -> generalSection(
                            state,
                            onAlgoNotice = { algoNotice = true },
                            onCheckUpdate = { onDone ->
                                scope.launch {
                                    val latest = fetchLatestReleaseVersion()
                                    onDone()
                                    updateResult = when {
                                        latest == null -> "检查失败，请稍后重试"
                                        latest == APP_VERSION -> "已是最新版本"
                                        else -> "发现新版本 $latest"
                                    }
                                }
                            },
                        )
                        SettingsSub.Storage -> storageSection(state)
                        SettingsSub.Personalize -> personalizeSection(state)
                        SettingsSub.Audio -> audioSection(state)
                        SettingsSub.Lyrics -> lyricsSection(state)
                        SettingsSub.Account -> accountSection()
                        SettingsSub.Achievements -> achievementsSection(
                            state,
                            pad = pad,
                            detailLabel = achievementSource,
                        ) { achievementSource = it }
                    }
                }
                if (pad) {
                    PadSettingsSlidingLayout(
                        sheetBg = sheetBg,
                        sub = sub,
                        reduceMotion = state.reduceMotion,
                        accountContent = {
                            mainAccountSections(state, shownGroups, { sourceConfirm = it }, onLogin = { showLogin = true })
                        },
                        entryContent = {
                            mainEntrySections(shownGroups, selectedSub = sub) { openSub(it) }
                        },
                        subListState = { target -> listStates.getOrPut(target) { LazyListState() } },
                        subContent = subContent,
                    )
                } else {
                    AnimatedContent(
                        targetState = sub,
                        transitionSpec = {
                            // Android 手机走 motionScheme 空间规格；桌面
                            // M3 无对应，落等值 tween（动效类差异，见
                            // 0141 差异清单第 5 条）。
                            if (targetState != null) {
                                (slideInHorizontally(tween(360, easing = FastOutSlowInEasing)) { it } + fadeIn(tween(360))) togetherWith
                                    (slideOutHorizontally(tween(360, easing = FastOutSlowInEasing)) { -it } + fadeOut(tween(360)))
                            } else {
                                (slideInHorizontally(tween(360, easing = FastOutSlowInEasing)) { -it } + fadeIn(tween(360))) togetherWith
                                    (slideOutHorizontally(tween(360, easing = FastOutSlowInEasing)) { it } + fadeOut(tween(360)))
                            }
                        },
                        label = "settings-sub-page",
                        modifier = Modifier.fillMaxSize(),
                    ) { targetSub ->
                        val listState = remember(targetSub) { listStates.getOrPut(targetSub) { LazyListState() } }
                        Box(Modifier.fillMaxSize()) {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                if (targetSub == null) {
                                    mainAccountSections(state, shownGroups, { sourceConfirm = it }, onLogin = { showLogin = true })
                                    mainEntrySections(shownGroups, selectedSub = null) { openSub(it) }
                                } else {
                                    subContent(targetSub)
                                }
                            }
                            SettingsColumnFades(listState, sheetBg)
                        }
                    }
                }
            }
        }
        sourceConfirm?.let { confirm ->
            SourceConfirmDialog(
                confirm = confirm,
                onDismiss = { sourceConfirm = null },
                onConfirm = {
                    when (confirm) {
                        is SourceConfirm.Toggle -> state.neteaseEnabled = confirm.enable
                        SourceConfirm.Logout -> state.logout()
                    }
                    sourceConfirm = null
                },
            )
        }
        if (algoNotice) {
            TokiDialog(
                icon = Icons.Rounded.Info,
                title = "算法推荐",
                onDismiss = { algoNotice = false },
            ) {
                TokiText("算法推荐暂不可用", style = MaterialTheme.typography.bodyMedium)
            }
        }
        updateResult?.let { result ->
            TokiDialog(
                icon = Icons.Rounded.Info,
                title = "检查更新",
                onDismiss = { updateResult = null },
            ) {
                TokiText(result, style = MaterialTheme.typography.bodyMedium)
            }
        }
        if (showLogin) {
            LoginDialog(state) { showLogin = false }
        }
    }
}

/**
 * 「我的」Pad 滑动主从布局（Android PadSettingsSlidingLayout 逐值
 * 移植）：一级态 = 账号区（4) + 入口列（6)；点入口后账号区整体向左
 * 滑出、入口列左移到「4」位落成主栏（宽 6→4)，二级页从右缘滑入
 * 「6」区；返回同一进度反向播放。进度 = animateFloatAsState 360ms
 * FastOutSlowIn，三列位移全走 offset 布局 lambda；滑动面无 haze
 * （桌面玻璃本就是定色合成，天然满足）。退场期间 shownSub 保留将
 * 退出的二级页，进度归零才卸载；主从态点另一入口直接换内容。
 * gap = 16；accountW = (W − gap) × 0.4；entriesW = (W − gap) × 0.6。
 * 减少动效开启时动画时长归零（设计页开关的真实作用点）。
 */
@Composable
private fun PadSettingsSlidingLayout(
    sheetBg: Color,
    sub: SettingsSub?,
    reduceMotion: Boolean,
    accountContent: LazyListScope.() -> Unit,
    entryContent: LazyListScope.() -> Unit,
    subListState: (SettingsSub) -> LazyListState,
    subContent: LazyListScope.(SettingsSub) -> Unit,
) {
    var shownSub by remember { mutableStateOf<SettingsSub?>(null) }
    LaunchedEffect(sub) { if (sub != null) shownSub = sub }
    val progress by animateFloatAsState(
        targetValue = if (sub != null) 1f else 0f,
        animationSpec = if (reduceMotion) tween(0) else tween(durationMillis = 360, easing = FastOutSlowInEasing),
        label = "settings-pad-master-detail",
    )
    LaunchedEffect(progress) { if (progress == 0f && sub == null) shownSub = null }
    BoxWithConstraints(Modifier.fillMaxSize().clipToBounds()) {
        val gap = 16.dp
        val accountW = (maxWidth - gap) * 0.4f
        val entriesW = (maxWidth - gap) * 0.6f
        val density = LocalDensity.current
        val accountShiftPx = with(density) { (accountW + gap).toPx() }
        val gapPx = with(density) { gap.toPx() }
        if (progress < 1f) {
            PadSettingsColumn(
                Modifier.width(accountW).offset { IntOffset(-(progress * accountShiftPx).roundToInt(), 0) },
                sheetBg, accountContent,
            )
        }
        PadSettingsColumn(
            Modifier
                .width(entriesW + (accountW - entriesW) * progress)
                .offset { IntOffset(((1f - progress) * accountShiftPx).roundToInt(), 0) },
            sheetBg, entryContent,
        )
        val currentSub = shownSub
        if (currentSub != null) {
            val detailState = remember(currentSub) { subListState(currentSub) }
            Box(
                Modifier.width(entriesW).offset {
                    val entriesX = (1f - progress) * accountShiftPx
                    val entriesWPx = with(density) { (entriesW + (accountW - entriesW) * progress).toPx() }
                    IntOffset((entriesX + entriesWPx + gapPx).roundToInt(), 0)
                },
            ) {
                SettingsSubColumn(sheetBg, detailState) { subContent(currentSub) }
            }
        }
    }
}

/** 一级页列外壳（Android PadSettingsColumn）：LazyColumn（顶 12 /
 *  组间 12 / 底 24）+ 按滚动状态出没的上下 24dp 淡出。 */
@Composable
private fun PadSettingsColumn(
    modifier: Modifier,
    sheetBg: Color,
    content: LazyListScope.() -> Unit,
) {
    val listState = rememberLazyListState()
    Box(modifier.fillMaxHeight()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
        SettingsColumnFades(listState, sheetBg)
    }
}

/** 二级页列外壳（Android SettingsSubColumn）：与一级页列同壳，
 *  滚动状态从外层 map 取（切页不丢位置）。 */
@Composable
private fun SettingsSubColumn(
    sheetBg: Color,
    listState: LazyListState,
    content: LazyListScope.() -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
        SettingsColumnFades(listState, sheetBg)
    }
}

/** 列的上下淡出（Android 口径：仅在能向该方向滚时画 24dp 渐变带）。 */
@Composable
private fun androidx.compose.foundation.layout.BoxScope.SettingsColumnFades(
    listState: LazyListState,
    sheetBg: Color,
) {
    val showTopFade by remember { derivedStateOf { listState.canScrollBackward } }
    if (showTopFade) {
        Box(
            Modifier.fillMaxWidth().height(24.dp).align(Alignment.TopCenter).background(
                Brush.verticalGradient(listOf(sheetBg, Color.Transparent)),
            ),
        )
    }
    val showBottomFade by remember { derivedStateOf { listState.canScrollForward } }
    if (showBottomFade) {
        Box(
            Modifier.fillMaxWidth().height(24.dp).align(Alignment.BottomCenter).background(
                Brush.verticalGradient(listOf(Color.Transparent, sheetBg)),
            ),
        )
    }
}

/**
 * 设置板块的首次淡入上浮（Android settingsGroupEnterModifier 逐字
 * 移植）：220ms 淡入 + 上浮 12dp，按 index 依次延迟 45ms 一档；只播
 * 一次（播过的组记进 shown 集，列表重建时直接显示）。
 */
@Composable
private fun settingsGroupEnterModifier(
    key: String,
    index: Int,
    shown: MutableSet<String>,
): Modifier {
    var visible by remember { mutableStateOf(key in shown) }
    LaunchedEffect(Unit) {
        shown += key
        visible = true
    }
    val density = LocalDensity.current
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(220, delayMillis = index * 45),
        label = "settings-group-alpha",
    )
    val offsetYPx by animateFloatAsState(
        targetValue = if (visible) 0f else with(density) { 12.dp.toPx() },
        animationSpec = tween(220, delayMillis = index * 45),
        label = "settings-group-offset",
    )
    return Modifier.graphicsLayer {
        this.alpha = alpha
        translationY = offsetYPx
    }
}

/** 默认自定义 ID（Android components/defaultCustomId 逐字移植）：
 *  有首次登录时间时 = 该时刻的 yyMMddHH，否则回退 uid。 */
fun defaultCustomId(firstLoginMs: Long, uid: Long, zone: java.time.ZoneId = java.time.ZoneId.systemDefault()): String =
    if (firstLoginMs > 0L) {
        java.time.LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(firstLoginMs), zone)
            .format(java.time.format.DateTimeFormatter.ofPattern("yyMMddHH", java.util.Locale.US))
    } else {
        uid.toString()
    }

/** 桌面头像选择（AWT 文件对话框）；选中后由调用方拷入数据目录。 */
private fun pickAvatarFile(): File? {
    val dialog = java.awt.FileDialog(null as java.awt.Frame?, "选择头像", java.awt.FileDialog.LOAD)
    dialog.isVisible = true
    val dir = dialog.directory
    val name = dialog.file
    return if (dir != null && name != null) File(dir, name) else null
}

/**
 * 「我的」一级页账号区（Android mainAccountSections 逐值移植）：头像
 * 卡 + 源 logo 行。Pad 居左列（4)，手机与入口区同列按原顺序渲染。
 * 桌面差异：源行只有 NeteaseMusic（Single 分段）；登录过期卡无对应
 * 状态不出现；头像选择走 AWT 文件对话框（Android 是系统图片选择器）。
 */
private fun LazyListScope.mainAccountSections(
    state: AppState,
    shownGroups: MutableSet<String>,
    onRequestConfirm: (SourceConfirm) -> Unit,
    onLogin: () -> Unit,
) {
    item {
        val profile = state.profile
        var editing by remember { mutableStateOf(false) }
        val chevronRotation by animateFloatAsState(
            targetValue = if (editing) 180f else 0f,
            animationSpec = tween(220),
            label = "editChevron",
        )
        var nameDraft by remember(state.settings.customDisplayName, profile?.nickname) {
            mutableStateOf(state.settings.customDisplayName.ifBlank { profile?.nickname ?: "" })
        }
        var idDraft by remember(state.settings.customUserId, profile?.uid) {
            mutableStateOf(
                if (profile == null) state.settings.customUserId
                else state.settings.customUserId.ifBlank { defaultCustomId(state.settings.firstLoginMs, profile.uid) },
            )
        }
        Card(
            Modifier.fillMaxWidth().padding(horizontal = 4.dp)
                .then(settingsGroupEnterModifier("main-avatar", 0, shownGroups)),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        ) {
            Row(Modifier.padding(24.dp), verticalAlignment = Alignment.CenterVertically) {
                Box {
                    // 头像一圈约 25% 透明度的柔和阴影环（深浅模式同值）。
                    Box(
                        Modifier.shadow(
                            elevation = 6.dp,
                            shape = CircleShape,
                            clip = false,
                            ambientColor = Color.Black.copy(alpha = 0.25f),
                            spotColor = Color.Black.copy(alpha = 0.25f),
                        ),
                    ) {
                        Avatar(state.settings.customAvatarPath.ifBlank { profile?.avatarUrl ?: "" }, 64)
                    }
                    Box(
                        Modifier.align(Alignment.BottomEnd).size(24.dp).clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                            .clickable {
                                val picked = pickAvatarFile()
                                if (picked != null) {
                                    runCatching {
                                        val target = File(state.settings.dataDir, "profile_avatar.jpg")
                                        target.parentFile?.mkdirs()
                                        picked.copyTo(target, overwrite = true)
                                        state.settings.customAvatarPath = target.absolutePath
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Rounded.Edit,
                            contentDescription = "更换头像",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    TokiText(
                        state.settings.customDisplayName.ifBlank { profile?.nickname ?: "未登录" },
                        style = MaterialTheme.typography.headlineSmall,
                    )
                    if (profile == null) {
                        TokiText(
                            "点击下方按钮扫码登录 NeteaseMusic",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (profile != null) {
                    IconButton(onClick = { editing = !editing }) {
                        Icon(
                            Icons.Rounded.KeyboardArrowDown,
                            contentDescription = if (editing) "收起" else "编辑",
                            modifier = Modifier.graphicsLayer { rotationZ = chevronRotation },
                        )
                    }
                }
            }
            AnimatedVisibility(
                visible = editing && profile != null,
                enter = fadeIn(tween(220)) + expandVertically(tween(220)),
                exit = fadeOut(tween(220)) + shrinkVertically(tween(220)),
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OutlinedTextField(
                        value = nameDraft,
                        onValueChange = { nameDraft = it },
                        label = { TokiText("User") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = idDraft,
                        onValueChange = { idDraft = it },
                        label = { TokiText("ID") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
                    ) {
                        Button(
                            onClick = {
                                state.settings.customDisplayName = nameDraft.trim()
                                state.settings.customUserId = idDraft.trim()
                                editing = false
                            },
                            Modifier.height(56.dp),
                        ) { TokiText("保存") }
                        OutlinedButton(
                            onClick = {
                                nameDraft = state.settings.customDisplayName.ifBlank { profile?.nickname ?: "" }
                                idDraft = if (profile == null) state.settings.customUserId
                                else state.settings.customUserId.ifBlank { defaultCustomId(state.settings.firstLoginMs, profile.uid) }
                                editing = false
                            },
                            Modifier.height(56.dp),
                        ) { TokiText("取消") }
                    }
                }
            }
            if (profile == null) {
                Button(
                    onClick = onLogin,
                    Modifier.padding(start = 24.dp, end = 24.dp, bottom = 24.dp).height(56.dp),
                ) {
                    TokiText("二维码登录")
                }
            }
        }
    }
    // 源行组（stagger 第 1 档）：桌面只有 NeteaseMusic 一行（Single）。
    item {
        Column(
            Modifier.fillMaxWidth().then(settingsGroupEnterModifier("main-sources", 1, shownGroups)),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            SourceRow(
                name = "NeteaseMusic",
                accountText = state.profile?.let { "UID ${it.uid}" },
                loggedIn = state.profile != null,
                enabled = state.neteaseEnabled,
                onToggle = { onRequestConfirm(SourceConfirm.Toggle(it)) },
                onLogout = { onRequestConfirm(SourceConfirm.Logout) },
                onLogin = onLogin,
                position = SegmentPosition.Single,
            )
        }
    }
}

/**
 * 「我的」一级页设置入口组（Android mainEntrySections 逐值移植）：
 * 通用 / 存储 / 设计 / 音频 / 歌词 / 成就 / 账号七个二级页入口，
 * 同组分段圆角、组内 4dp 细缝（stagger 第 3 档）。成就与账号带
 * beta 徽章（标题栏口径）。
 */
private fun LazyListScope.mainEntrySections(
    shownGroups: MutableSet<String>,
    selectedSub: SettingsSub?,
    onOpenSub: (SettingsSub) -> Unit,
) {
    item {
        Column(
            Modifier.fillMaxWidth().then(settingsGroupEnterModifier("main-entries", 3, shownGroups)),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            SubRow("通用", onClick = { onOpenSub(SettingsSub.General) }, position = SegmentPosition.First, selected = selectedSub == SettingsSub.General)
            SubRow("存储", onClick = { onOpenSub(SettingsSub.Storage) }, position = SegmentPosition.Middle, selected = selectedSub == SettingsSub.Storage)
            SubRow("设计", onClick = { onOpenSub(SettingsSub.Personalize) }, position = SegmentPosition.Middle, selected = selectedSub == SettingsSub.Personalize)
            SubRow("音频", onClick = { onOpenSub(SettingsSub.Audio) }, position = SegmentPosition.Middle, selected = selectedSub == SettingsSub.Audio)
            SubRow("歌词", onClick = { onOpenSub(SettingsSub.Lyrics) }, position = SegmentPosition.Middle, selected = selectedSub == SettingsSub.Lyrics)
            SubRow("成就", onClick = { onOpenSub(SettingsSub.Achievements) }, position = SegmentPosition.Middle, selected = selectedSub == SettingsSub.Achievements)
            SubRow("账号", onClick = { onOpenSub(SettingsSub.Account) }, position = SegmentPosition.Last, badge = "beta", selected = selectedSub == SettingsSub.Account)
        }
    }
}

/**
 * 设置入口行（Android SubRow 逐值移植）：分段圆角卡，标题 + 右侧
 * chevron，最小高 64；选中态 = primaryContainer 底 + onPrimaryContainer
 * 文字/图标（Pad 主从下当前打开的二级页）；标题后可带 beta 徽章。
 */
@Composable
private fun SubRow(
    title: String,
    onClick: () -> Unit,
    position: SegmentPosition = SegmentPosition.Single,
    badge: String? = null,
    selected: Boolean = false,
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        shape = segmentedCorners(position, 28.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
        ),
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 24.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TokiText(
                title,
                style = MaterialTheme.typography.titleMedium,
                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else Color.Unspecified,
            )
            if (badge != null) {
                SettingsBetaBadge(Modifier.padding(start = 8.dp))
            }
            Spacer(Modifier.weight(1f))
            Icon(
                Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** beta 小徽章（Android BetaBadge：surfaceContainerHigh 底、6dp 圆角、
 *  labelSmall、onSurfaceVariant 字，与悬浮标题栏 titleBadge 同款）。 */
@Composable
private fun SettingsBetaBadge(modifier: Modifier = Modifier) {
    Box(
        modifier.clip(RoundedCornerShape(6.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        TokiText(
            "beta",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * 源 logo 行（Android SourceRow 逐值移植）：左侧源图标圆底（品牌色
 * 15% 淡底 + 全色图标 24)，中间源名 + 账号（未登录显示「未登录」），
 * 右侧退出图标钮（登录时）+ 开关 + 登录钮（未登录时）；整行可点切换
 * （需登录）；开关与退出都走二次确认。桌面品牌矢量未打包，图标形
 * 用 MusicNote 替代、品牌色 #FF5757 照 Android 值。
 */
@Composable
private fun SourceRow(
    name: String,
    accountText: String?,
    loggedIn: Boolean,
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
    onLogout: () -> Unit,
    onLogin: () -> Unit,
    position: SegmentPosition = SegmentPosition.Single,
) {
    Card(
        onClick = { if (loggedIn) onToggle(!enabled) },
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        shape = segmentedCorners(position, 28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 24.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(40.dp).clip(CircleShape).background(NeteaseBrand.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = NeteaseBrand, modifier = Modifier.size(24.dp))
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                TokiText(name, style = MaterialTheme.typography.titleMedium)
                TokiText(
                    accountText ?: "未登录",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            if (loggedIn) {
                IconButton(onClick = onLogout) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = "退出登录", tint = TokiLogoutRed)
                }
            }
            Switch(checked = enabled, onCheckedChange = onToggle, enabled = loggedIn)
            if (!loggedIn) {
                TextButton(onClick = onLogin) { TokiText("登录") }
            }
        }
    }
}

/** 源开关 / 退出登录的二次确认弹窗（Android SourceConfirmDialog 逐值移植）。 */
@Composable
private fun SourceConfirmDialog(confirm: SourceConfirm, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    val (title, text, isLogout) = when (confirm) {
        is SourceConfirm.Toggle -> if (confirm.enable) {
            Triple("启用NeteaseMusic？", "启用后Home、Library与搜索将显示NeteaseMusic 的内容。", false)
        } else {
            Triple("停用NeteaseMusic？", "停用后该源的内容不再显示，本地播放不受影响。", false)
        }
        SourceConfirm.Logout -> Triple(
            "退出登录NeteaseMusic？",
            "退出后该源的歌单与收藏不再显示，本地播放不受影响。",
            true,
        )
    }
    TokiDialog(
        icon = if (isLogout) Icons.AutoMirrored.Rounded.Logout else Icons.Rounded.SwapHoriz,
        title = title,
        onDismiss = onDismiss,
        confirmText = "确认",
        onConfirm = onConfirm,
        confirmDestructive = isLogout,
    ) {
        TokiText(text, style = MaterialTheme.typography.bodyMedium)
    }
}

/**
 * 通用页（Android generalSection 逐值移植）：备注文本全部在栏外
 * （bodySmall 说明行）；每行开关一张 Single 卡。桌面差异：检查更新
 * 走 GitHub Releases 接口真实查询（Android 是自有 UpdateChecker，
 * 目标同为本仓库 latest release）；导出崩溃日志行无对应设施省略。
 */
private fun LazyListScope.generalSection(
    state: AppState,
    onAlgoNotice: () -> Unit,
    onCheckUpdate: (onDone: () -> Unit) -> Unit,
) {
    item {
        var scrobble by remember { mutableStateOf(state.settings.scrobbleEnabled) }
        TokiSettingsCard(onClick = { val nv = !scrobble; scrobble = nv; state.settings.scrobbleEnabled = nv }) {
            Row(Modifier.fillMaxWidth().height(64.dp), verticalAlignment = Alignment.CenterVertically) {
                TokiText("听歌记录上报", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                Switch(
                    checked = scrobble,
                    onCheckedChange = { scrobble = it; state.settings.scrobbleEnabled = it },
                )
            }
        }
    }
    item {
        TokiText(
            "开启后，播放的歌曲会同步到你的 NeteaseMusic 听歌记录；仅上报该源的歌曲，需要先登录。",
            Modifier.padding(horizontal = 4.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    // 算法推荐开关置灰不可操作（默认开）：整行禁用态，点按提示不可用。
    item {
        TokiSettingsCard(onClick = onAlgoNotice) {
            Row(
                Modifier.fillMaxWidth().height(64.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TokiText(
                    "算法推荐",
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
                )
                Switch(
                    checked = state.settings.algorithmRecommendEnabled,
                    onCheckedChange = null,
                    enabled = false,
                )
            }
        }
    }
    item {
        TokiText(
            "关闭时，推荐歌单与推荐新歌按音乐源的默认顺序；开启后，按你的听歌口味重新排序。播放记录只保存在本机（不上传），用于口味画像与回顾歌单；画像存内部存储、更新不丢，定期整理成月度汇总，不会无限增长。",
            Modifier.padding(horizontal = 4.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    item {
        var checkOnLaunch by remember { mutableStateOf(state.settings.checkUpdateOnLaunch) }
        TokiSettingsCard(onClick = { val nv = !checkOnLaunch; checkOnLaunch = nv; state.settings.checkUpdateOnLaunch = nv }) {
            Row(Modifier.fillMaxWidth().height(64.dp), verticalAlignment = Alignment.CenterVertically) {
                TokiText("启动时检查更新", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                Switch(
                    checked = checkOnLaunch,
                    onCheckedChange = { checkOnLaunch = it; state.settings.checkUpdateOnLaunch = it },
                )
            }
        }
    }
    item {
        TokiText(
            "每次打开软件时检查一次新版本；关闭后只在设置里手动检查。",
            Modifier.padding(horizontal = 4.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    // 检查更新 / 关于一组（组内 4dp 细缝）；桌面无崩溃日志行，关于为末项。
    item {
        var checking by remember { mutableStateOf(false) }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            TokiSettingsCard(
                SegmentPosition.First,
                onClick = {
                    if (checking) return@TokiSettingsCard
                    checking = true
                    onCheckUpdate { checking = false }
                },
            ) {
                SettingsRow("检查更新", "当前版本 $APP_VERSION", horizontalPadding = 0.dp)
            }
            TokiSettingsCard(SegmentPosition.Last) {
                SettingsRow("关于 TokiMusic", "版本 $APP_VERSION · TokiUI $TOKIUI_VERSION", horizontalPadding = 0.dp)
            }
        }
    }
}

/** 手动检查更新：查本仓库 latest release 的 tag（与 Android
 *  UpdateChecker 同一事实来源）；失败返回 null。 */
private suspend fun fetchLatestReleaseVersion(): String? = withContext(Dispatchers.IO) {
    runCatching {
        val conn = URL("https://api.github.com/repos/ichiyotsu/tokimusic/releases/latest").openConnection() as HttpURLConnection
        conn.setRequestProperty("User-Agent", "TokiMusic-Desktop")
        conn.connectTimeout = 10_000
        conn.readTimeout = 10_000
        val text = conn.inputStream.bufferedReader().use { it.readText() }
        JSONObject(text).optString("tag_name").removePrefix("v").takeIf { it.isNotBlank() }
    }.getOrNull()
}

/** 文件大小格式化（Android data/local formatFileSize 逐字移植）。 */
fun formatFileSize(bytes: Long): String {
    if (bytes < 0) return "—"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    var value = bytes.toDouble()
    var unit = 0
    while (value >= 1024.0 && unit < units.lastIndex) {
        value /= 1024.0
        unit++
    }
    return if (unit == 0) {
        "${bytes}B"
    } else if (value == value.toLong().toDouble()) {
        "${value.toLong()}${units[unit]}"
    } else {
        "${(value * 10).toLong() / 10.0}${units[unit]}"
    }
}

/** 桌面存储统计：数据目录递归字节（总占用）+ cache 子目录字节。 */
private fun computeStorageStats(dataDir: File): Pair<Long, Long> {
    fun dirSize(dir: File): Long =
        if (!dir.exists()) 0L else dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    return dirSize(dataDir) to dirSize(File(dataDir, "cache"))
}

/**
 * 存储页（Android storageSection 的桌面等价）：总占用 = 应用数据目录
 * （~/.tokimusic-desktop）的真实递归字节；缓存 = 其 cache 子目录
 * （清理 = 真删该目录内容）。Android 的三桶占用行依赖本地导入登记，
 * 桌面无本地曲库，不出现（见 NOTES 缺口清单）。
 */
private fun LazyListScope.storageSection(state: AppState) {
    item {
        var statsKey by remember { mutableIntStateOf(0) }
        var stats by remember { mutableStateOf<Pair<Long, Long>?>(null) }
        LaunchedEffect(statsKey) {
            stats = withContext(Dispatchers.IO) { computeStorageStats(state.settings.dataDir) }
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            TokiSettingsCard(SegmentPosition.First) {
                Row(Modifier.fillMaxWidth().height(64.dp), verticalAlignment = Alignment.CenterVertically) {
                    TokiText("总占用", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    TokiText(
                        stats?.let { formatFileSize(it.first) } ?: "统计中…",
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
            TokiSettingsCard(SegmentPosition.Last) {
                Row(Modifier.fillMaxWidth().height(64.dp), verticalAlignment = Alignment.CenterVertically) {
                    TokiText("缓存", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    TokiText(
                        stats?.let { formatFileSize(it.second) } ?: "—",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.width(12.dp))
                    TextButton(onClick = {
                        val cacheDir = File(state.settings.dataDir, "cache")
                        runCatching { cacheDir.deleteRecursively() }
                        statsKey++
                    }) { TokiText("清理缓存") }
                }
            }
        }
    }
    item {
        TokiText(
            "总占用为本机应用数据目录的实际大小；清理缓存只删缓存目录，不影响播放记录与设置。",
            Modifier.padding(horizontal = 4.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * 设计页（Android personalizeSection 逐值移植）：浅色模式 + 减少
 * 动效两张卡一组。桌面差异：语言行省略（桌面无 i18n 基础设施，
 * 全部文案为简体中文写死，见 NOTES）。
 */
private fun LazyListScope.personalizeSection(state: AppState) {
    item {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            TokiSettingsCard(SegmentPosition.First, onClick = { state.darkTheme = !state.darkTheme }) {
                Row(Modifier.fillMaxWidth().height(64.dp), verticalAlignment = Alignment.CenterVertically) {
                    TokiText("浅色模式", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    Switch(checked = !state.darkTheme, onCheckedChange = { state.darkTheme = !it })
                }
            }
            TokiSettingsCard(SegmentPosition.Last, onClick = { state.reduceMotion = !state.reduceMotion }) {
                Row(Modifier.fillMaxWidth().height(64.dp), verticalAlignment = Alignment.CenterVertically) {
                    TokiText("减少动效", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    Switch(checked = state.reduceMotion, onCheckedChange = { state.reduceMotion = it })
                }
            }
        }
    }
}

/**
 * 音频页（Android audioSection 逐值移植）：播放音质四档单选（同组
 * 分段圆角）+ 无损说明 + 空间音频开关与说明。音质写
 * DesktopApiSettings.audioQuality（客户端取址时实时读，下一首生效）。
 * 空间音频只落存储：桌面引擎无空间化实现（见 NOTES 平台差异）。
 */
private fun LazyListScope.audioSection(state: AppState) {
    val options = listOf("standard", "higher", "exhigh", "lossless")
    item {
        TokiText(
            "播放音质",
            Modifier.padding(horizontal = 4.dp),
            style = MaterialTheme.typography.titleLarge,
        )
    }
    item {
        var quality by remember { mutableStateOf(state.settings.audioQuality) }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            options.forEachIndexed { index, key ->
                val label = when (key) {
                    "standard" -> "标准"
                    "higher" -> "较高"
                    "exhigh" -> "极高"
                    else -> "无损"
                }
                TokiSettingsCard(positionOf(index, options.size), onClick = { quality = key; state.settings.audioQuality = key }) {
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = quality == key, onClick = { quality = key; state.settings.audioQuality = key })
                        Spacer(Modifier.width(8.dp))
                        TokiText(label, style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
    }
    item {
        TokiText(
            "无损需要歌曲本身提供无损版本，否则自动用较低音质；新选择从下一首歌生效。",
            Modifier.padding(horizontal = 4.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    item {
        var spatialAudio by remember { mutableStateOf(state.settings.spatialAudioEnabled) }
        TokiSettingsCard(onClick = {
            val nv = !spatialAudio
            spatialAudio = nv
            state.settings.spatialAudioEnabled = nv
        }) {
            Row(Modifier.fillMaxWidth().height(64.dp), verticalAlignment = Alignment.CenterVertically) {
                TokiText("空间音频", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                Switch(
                    checked = spatialAudio,
                    onCheckedChange = {
                        spatialAudio = it
                        state.settings.spatialAudioEnabled = it
                    },
                )
            }
        }
    }
    item {
        TokiText(
            "对立体声内容做系统级空间化，从下一首歌生效；需要设备支持空间音频，不支持的设备上无效果。",
            Modifier.padding(horizontal = 4.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * 歌词页（Android lyricsSection 的桌面部分）：翻译显示 + 罗马音显示
 * 一组（分段圆角），开关直接写真存储（AppState 状态镜像设置文件，
 * 播放器歌词参数从设置读）。Android 的实时歌词 / 锁屏歌词 / 悬浮
 * 歌词三行依赖通知、锁屏页与悬浮窗，桌面均无对应功能，整行省略
 * （见 NOTES 平台差异）；卡拉 OK / 距离模糊 / 时移三参数在 Android
 * 由更多面板写同一存储，桌面更多面板已于 0141 节点 4 接入同一批
 * 写入点（AppState 的 karaokeHighlight / lyricDistanceBlur /
 * lyricTimingOffsetMs 状态镜像）。
 */
private fun LazyListScope.lyricsSection(state: AppState) {
    item {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            TokiSettingsCard(SegmentPosition.First, onClick = { state.showTranslation = !state.showTranslation }) {
                Row(Modifier.fillMaxWidth().height(64.dp), verticalAlignment = Alignment.CenterVertically) {
                    TokiText("翻译显示", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    Switch(
                        checked = state.showTranslation,
                        onCheckedChange = { state.showTranslation = it },
                    )
                }
            }
            TokiSettingsCard(SegmentPosition.Last, onClick = { state.showRomaji = !state.showRomaji }) {
                Row(Modifier.fillMaxWidth().height(64.dp), verticalAlignment = Alignment.CenterVertically) {
                    TokiText("罗马音显示", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    Switch(
                        checked = state.showRomaji,
                        onCheckedChange = { state.showRomaji = it },
                    )
                }
            }
        }
    }
}

/**
 * 账号页（Android TokiAccountSection 的未配置态逐值移植）：桌面没有
 * 配置任何 OAuth 客户端（GoogleConfig.isConfigured 在桌面恒假），
 * 故 Google 绑定卡呈未配置文案、Drive 卡呈「请先绑定」文案，与
 * Android 未配置时完全一致；数据存放说明照原文。
 */
private fun LazyListScope.accountSection() {
    item {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            TokiSettingsCard(position = SegmentPosition.Single, horizontalMargin = 0.dp) {
                Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TokiText("Google 账号", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    TokiText(
                        "未配置：需要先在 Google Cloud Console 创建 OAuth 客户端并填入客户端 ID 后才能绑定。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            TokiSettingsCard(position = SegmentPosition.Single, horizontalMargin = 0.dp) {
                Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TokiText("Drive 同步", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    TokiText(
                        "请先绑定 Google 账号。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            TokiText(
                "同步数据保存在你自己 Google Drive 的应用专属文件夹中（tokimusic-sync.json），包含设置偏好、音乐等级、口味记录、已下载歌单结构与喜欢歌曲的身份信息，不包含音频文件，也不包含任何登录凭据。删除该文件即可清除云端同步数据。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }
}
