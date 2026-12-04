package com.tokimusic.app.ui.settings

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.BackHandler
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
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
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateSetOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.annotation.StringRes
import com.tokimusic.app.data.AppLocale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.viewinterop.AndroidView
import com.tokimusic.app.R
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tokimusic.app.CrashLog
import com.tokimusic.app.data.local.LocalBucket
import com.tokimusic.app.data.local.displayName
import com.tokimusic.app.data.local.formatFileSize
import com.tokimusic.app.player.FLOATING_LYRICS_MAX_TEXT_SP
import com.tokimusic.app.player.FLOATING_LYRICS_MIN_TEXT_SP
import com.tokimusic.app.player.clampFloatingHorizontalFraction
import com.tokimusic.app.player.clampFloatingTextSizeSp
import com.tokimusic.app.player.clampFloatingTopFraction
import com.tokimusic.app.ui.AppViewModel
import com.tokimusic.app.ui.AuthState
import com.tokimusic.app.data.model.MusicSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import com.tokimusic.app.ui.components.Avatar
import com.tokimusic.app.ui.components.OverlayTitleHeader
import com.tokimusic.app.ui.components.TokiDialog
import com.tokimusic.app.ui.components.TokiGlassIconButton
import com.tokimusic.app.ui.components.SegmentPosition
import com.tokimusic.app.ui.components.SettingsRow
import com.tokimusic.app.ui.components.TokiLongPressLabel
import com.tokimusic.app.ui.components.daysSince
import com.tokimusic.app.ui.components.defaultCustomId
import com.tokimusic.app.ui.components.positionOf
import com.tokimusic.app.ui.components.segmentedCorners
import com.tokimusic.app.ui.theme.CoverColors
import com.tokimusic.app.ui.theme.LocalDarkTheme
import com.tokimusic.app.ui.theme.TokiLogoutRed
import com.tokimusic.app.ui.theme.settingsSheetGlassVeil
import com.tokimusic.app.ui.theme.tokiContentGlassMiniPlayer
import dev.chrisbanes.haze.HazeState
import com.tokimusic.app.ui.components.NeteaseBadgeBackground
import com.tokimusic.app.ui.components.QqBadgeBackground
import com.tokimusic.app.ui.theme.ThemePreferences
import com.tokimusic.app.ui.theme.TokiUiHolder
import com.tokimusic.app.update.LatestRelease
import com.tokimusic.app.update.UpdateCheckResult
import com.tokimusic.app.update.UpdateChecker
import com.tokimusic.app.update.UpdatePrompt
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import com.tokimusic.app.ui.components.TokiText

// 本轮（0127）第 6 条：「个性化」改名「设计」、「Toki 账号」改名「账号」
// （枚举名保持 Personalize / Account 不动，只改显示名；账号带 beta 徽章，
// 见一级页入口行与二级页标题行的 BetaBadge）。
private enum class SettingsSub(@StringRes val titleRes: Int) { General(R.string.settings_general), Storage(R.string.settings_storage), Personalize(R.string.settings_design), Audio(R.string.settings_audio), Lyrics(R.string.settings_lyrics), Achievements(R.string.settings_achievements), Account(R.string.settings_account) }


/**
 * 0.1.13 第 20 项：二级页面的行底卡——与设置主页同款（28dp 圆角、
 * surfaceContainer 底、4dp 外边距 + 24dp 内边距），每组内容一张卡。
 */
@Composable
/**
 * 0.1.15 第 21 项：二级页的表改分段圆角——同组相邻卡片按位置传
 * position（首上 28 / 下 4，中 4，末上 4 / 下 28，单项 28，
 * 见 ui.components.segmentedCorners）；组内间距由弹窗 LazyColumn
 * 的 spacedBy(4.dp) 给（见 SettingsSheet）。
 * 0.1.17 第 7 项：[onClick] 非空时用 M3 的 Card(onClick)——涟漪
 * 按卡片形状裁剪、撑满整个栏位；之前把 clickable 放在行内 Row
 * 上，涟漪只盖卡片内边距以内的区域。
 */
private fun SettingsSubCard(
    position: SegmentPosition = SegmentPosition.Single,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    // 本轮（0124）第 4 项：实现已提升为共享组件 TokiSettingsCard
    // （ui.components），「更多」面板同款套用；此处仅保留旧签名转发。
    com.tokimusic.app.ui.components.TokiSettingsCard(
        position = position,
        onClick = onClick,
        content = content,
    )
}

/**
 * 0.1.16 第 2 条：设置板块的首次淡入上浮——220ms 淡入 + 上浮
 * 12dp，按 index 依次延迟 45ms 一档。只播一次：播过的组记进
 * sheet 作用域的 shown 集，列表重建（如二级页切换回来）时直接
 * 显示，不重播。用 graphicsLayer（不占布局），列表高度不跳；
 * 动画期间内容在槽位里淡入，不影响滚动。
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

/**
 * 「我的」页（原「账户与设置」弹窗，本轮 0127 第 10 条改独立覆盖页）。
 *
 * 形态沿革（内容口径见各 section 注释，此处只记外壳）：最初是底部
 * 弹窗（ModalBottomSheet），本轮起改为全屏覆盖页——渲染在应用窗口
 * 内、盖在当前页面之上（不再是 Dialog 窗口）。背景实时模糊透出
 * 下层页面：有当前歌曲时沿用主题色 veil（settingsSheetGlassVeil）
 * + MiniPlayer 同级 85dp 玻璃（tokiContentGlassMiniPlayer，采样
 * haze 内容源），无当前歌曲时回退 surfaceContainerLow 实色；顶栏
 * 经 captureForBackdrop 注册为 haze 源，标题与头像一起进模糊。
 * 标题用全应用统一的悬浮模糊标题（OverlayTitleHeader，strong 档）；
 * 右上角（与主页头像同一落点）是返回 chip 同款玻璃圆钮作关闭钮
 * （TokiGlassIconButton + Close）——一级页点它关页、二级页点它回
 * 一级页（与原弹窗 X 钮口径一致）；系统返回键同口径。打开/关闭的
 * 过渡动画在调用方（TokiMusicApp 的 AnimatedVisibility）。
 * 随形态删除：ModalBottomSheet 外壳、自绘拖柄、sheetTopOutline
 * 描边、独立的 SettingsBackdrop 遮罩层（覆盖页自带全屏模糊背景）。
 * 内容全部沿用：头像卡 + 源 logo 行 + 各二级页（通用 / 存储 /
 * 设计 / 音频 / 歌词 / 成就 / 账号）、二级页滑入过渡、各页滚动
 * 位置分开记忆、内容区上下淡出带（淡出色跟随实际底色、只在可
 * 滚时画）、登录与源确认弹窗。
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SettingsOverlay(
    vm: AppViewModel,
    theme: ThemePreferences,
    onTheme: (ThemePreferences) -> Unit,
    onClose: () -> Unit,
    // 玻璃底色所需的采样状态与当前歌曲主题色
    // （coverColors 为 null = 无当前歌曲，底色回退实色）。
    hazeState: HazeState,
    coverColors: CoverColors?,
    // 本轮（0130）第 5 条：Pad 时一级页双列（左账号 / 右设置）。
    pad: Boolean = false,
) {
    var sub by remember { mutableStateOf<SettingsSub?>(null) }
    // 本轮（0136）第 11 条：成就页的来源详情状态（手机 = 二级页开
    // 关、Pad = 右区分栏的选中项），按来源 label 记；离开成就页
    // 时清掉。声明在 BackHandler 之前（它要引用）。
    var achievementSource by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(sub) { if (sub != SettingsSub.Achievements) achievementSource = null }
    // 0.1.16 第 2 条：一级页各板块首次淡入上浮只播一次——播过的组
    // 记在这里（sheet 作用域）；二级页切换会重建 LazyColumn，回来
    // 时已播过的组直接显示（切换本身已有 AnimatedContent 过渡）。
    val shownGroups = remember { mutableStateSetOf<String>() }
    // 大排查 B3：各页滚动位置分开记——AnimatedContent 切换会重建
    // LazyColumn，0.1.16 第 2 条之前滚动回到顶部（0.1.15 时是同一
    // 个列表切内容，位置保留的）。状态记在 sheet 作用域的 map 里、
    // 按 sub 取（null = 一级页），切页时恢复各自的位置；过渡本身
    // 不受影响（新旧内容各拿各的状态）。
    val listStates = remember { mutableMapOf<SettingsSub?, LazyListState>() }
    // 本轮（0127）第 10 条：覆盖页没有 sheet 的返回关闭可分工，
    // 返回键统一在这里处理——二级页回一级页、一级页关闭覆盖页。
    // 本轮（0136）第 11 条：成就详情打开时返回先关详情、回成就列表。
    BackHandler {
        if (sub == SettingsSub.Achievements && achievementSource != null) achievementSource = null
        else if (sub != null) sub = null
        else onClose()
    }
    val profile by vm.profile.collectAsState()
    val authState by vm.authState.collectAsState()
    // 第六轮第 1/19 项：QQ 登录态与源启用开关（供 logo 行与确认弹窗用）。
    val qqProfile by vm.qqProfile.collectAsState()
    val neteaseEnabled by vm.neteaseEnabled.collectAsState()
    val qqEnabled by vm.qqEnabled.collectAsState()
    val youtubeEnabled by vm.youtubeEnabled.collectAsState()
    // 0.1.13 第 4 项：QQ 是否登录只看凭证（见 AppViewModel.qqLoggedIn）。
    val qqLoggedIn by vm.qqLoggedIn.collectAsState()
    // 0.1.13 第 18 项：自定义头像 / 显示名 / ID。
    val customAvatarPath by vm.customAvatarPath.collectAsState()
    val customDisplayName by vm.customDisplayName.collectAsState()
    val customUserId by vm.customUserId.collectAsState()
    var showLogin by remember { mutableStateOf(false) }
    var showQqLogin by remember { mutableStateOf(false) }
    // 大排查 S3：音质偏好是 SharedPreferences 直值（不是 Compose
    // 状态），音频页用这份本地 state 驱动单选——直接读偏好点选后不
    // 触发重组，圆点看起来没动。放这里（SettingsOverlay 的组合作用域），
    // 因为 LazyColumn 的 content 构建块不是 @Composable 作用域，
    // audioSection 里不能直接 remember。
    var audioQuality by remember { mutableStateOf(vm.store.audioQuality) }
    // 第六轮第 19 项：开关 / 退出登录的二次确认（AlertDialog 弹窗，
    // Q12-2 定弹窗而非底部 sheet）。
    var sourceConfirm by remember { mutableStateOf<SourceConfirm?>(null) }
    // 本轮第 1 条：底色——有当前歌曲的主题色时走「更多」面板同款
    // 玻璃（veil + 85dp），没有时回退原不透明实色；内容区上下淡出
    // 色（下方 sheetBg）跟随实际底色。
    val glassVeil = settingsSheetGlassVeil(coverColors, lightMode = !LocalDarkTheme.current)
    val sheetBg = glassVeil ?: MaterialTheme.colorScheme.surfaceContainerLow

    val touchSwallow = remember { MutableInteractionSource() }
    Box(
        Modifier
            .fillMaxSize()
            // 覆盖页吞掉空白处触摸，避免漏到下层页面（与受限闸门页同法）。
            .clickable(interactionSource = touchSwallow, indication = null) { }
            .then(
                if (glassVeil != null) {
                    Modifier.tokiContentGlassMiniPlayer(hazeState, glassVeil)
                } else {
                    Modifier.background(sheetBg)
                },
            ),
    ) {
        Column(Modifier.fillMaxSize()) {
            OverlayTitleHeader(
                title = if (sub == null) stringResource(R.string.settings_my) else stringResource(sub!!.titleRes),
                onBack = null,
                onHeightMeasured = {},
                hazeState = hazeState,
                strong = true,
                // 本轮（0127）第 6 条：「账号」二级页的 beta 徽章进悬浮
                // 标题（标题文字正后方，与等级页同口径）。
                // 本轮（0136）第 11 条：成就页与账号页同款 beta 徽章
                // （页面属性，手机/Pad 都带）。
                titleBadge = if (sub == SettingsSub.Account || sub == SettingsSub.Achievements) "beta" else null,
                trailing = {
                    TokiGlassIconButton(
                        icon = Icons.Rounded.Close,
                        label = if (sub == null) stringResource(R.string.settings_close) else stringResource(R.string.common_back),
                        hazeState = hazeState,
                        // 本轮（0136）第 11 条：与返回键同优先序——
                        // 成就详情打开时先关详情。
                        onClick = {
                            if (sub == SettingsSub.Achievements && achievementSource != null) achievementSource = null
                            else if (sub != null) sub = null
                            else onClose()
                        },
                    )
                },
            )
            // 本轮（0128）第 1 条 b：内容 Box 不再留 bottom 24dp——旧
            // 实现列表与底部淡出都停在距屏底 24dp 处、下方空一条。
            // 内容直达屏底，呼吸位移进列表自己的 contentPadding。
            Box(Modifier.weight(1f).padding(horizontal = 24.dp)) {
                val motionScheme = MaterialTheme.motionScheme
                if (pad) {
                    // 本轮（0136）第 10 条：Pad 改滑动主从——点入口后
                    // 入口列整体左移到「4」位、账号区左滑出、二级页
                    // 内容在右「6」区打开；返回反向滑回。实现与动画
                    // 口径见 PadSettingsSlidingLayout。手机仍走下方
                    // AnimatedContent 整页切换（原路径逐字不变）。
                    PadSettingsSlidingLayout(
                        sheetBg = sheetBg,
                        sub = sub,
                        accountContent = {
                            mainAccountSections(
                                vm, theme, onTheme, profile, authState, qqProfile,
                                neteaseEnabled, qqEnabled, youtubeEnabled, qqLoggedIn,
                                customAvatarPath, customDisplayName, customUserId,
                                { showLogin = it },
                                { showQqLogin = it }, { sourceConfirm = it },
                                shownGroups,
                            ) { sub = it }
                        },
                        entryContent = {
                            mainEntrySections(
                                vm, theme, onTheme, profile, authState, qqProfile,
                                neteaseEnabled, qqEnabled, youtubeEnabled, qqLoggedIn,
                                customAvatarPath, customDisplayName, customUserId,
                                { showLogin = it },
                                { showQqLogin = it }, { sourceConfirm = it },
                                shownGroups,
                                selectedSub = sub,
                            ) { sub = it }
                        },
                        subListState = { targetSub -> listStates.getOrPut(targetSub) { LazyListState() } },
                        subContent = { targetSub ->
                            when (targetSub) {
                                SettingsSub.General -> generalSection(vm)
                                SettingsSub.Storage -> storageSection(vm)
                                SettingsSub.Personalize -> personalizeSection(vm, theme, onTheme)
                                SettingsSub.Audio -> audioSection(vm, audioQuality) { audioQuality = it; vm.store.audioQuality = it }
                                SettingsSub.Lyrics -> lyricsSection(vm)
                                SettingsSub.Achievements -> achievementsSection(vm, profile, pad = true, detailLabel = achievementSource) { achievementSource = it }
                                SettingsSub.Account -> accountSection(vm)
                            }
                        },
                    )
                } else {
                Box(Modifier.fillMaxSize()) {
                AnimatedContent(
                    targetState = sub,
                    transitionSpec = {
                        if (targetState != null) {
                            (slideInHorizontally(motionScheme.defaultSpatialSpec()) { it } + fadeIn(motionScheme.defaultEffectsSpec())) togetherWith
                                (slideOutHorizontally(motionScheme.defaultSpatialSpec()) { -it } + fadeOut(motionScheme.defaultEffectsSpec()))
                        } else {
                            (slideInHorizontally(motionScheme.defaultSpatialSpec()) { -it } + fadeIn(motionScheme.defaultEffectsSpec())) togetherWith
                                (slideOutHorizontally(motionScheme.defaultSpatialSpec()) { it } + fadeOut(motionScheme.defaultEffectsSpec()))
                        }.using(SizeTransform(clip = false))
                    },
                    label = "settings-sub-page",
                    modifier = Modifier.fillMaxSize(),
                ) { targetSub ->
                Box(Modifier.fillMaxSize()) {
                // 大排查 B3：本页的滚动状态从 sheet 作用域的 map 里取（没有
                // 就新建一个记进去），进出二级页不再丢位置。
                val listState = remember(targetSub) { listStates.getOrPut(targetSub) { LazyListState() } }
                // 本轮（0124）第 1 项：自研回弹已移除，列表回到平台默认 overscroll。
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    // 本轮（0128）第 1 条：顶 padding 12dp——与组间
                    // spacedBy(12.dp) 相等，标题栏到第一组的间距与组间
                    // 距一致（旧实现顶 padding 为 0，只剩标题 chip 在
                    // 64dp 栏内居中的约 4dp 视觉间隙）；底 padding
                    // 24dp 是滚到底时末组离屏底的呼吸位（在列表内，
                    // 不是旧实现那种列表外的空带）。
                    contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp),
                    // 0.1.16 第 2 条：组间统一 12dp——每组是一个 item，
                    // 间距全由这里的 spacedBy(12.dp) 给；组内分段圆角的
                    // 4dp 细缝在组内 Column 里给（见 mainSections 与各
                    // 二级页 section）。标题/说明文字不再自带上下边距。
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    when (targetSub) {
                        null -> mainSections(
                            vm, theme, onTheme, profile, authState, qqProfile,
                            neteaseEnabled, qqEnabled, youtubeEnabled, qqLoggedIn,
                            customAvatarPath, customDisplayName, customUserId,
                            { showLogin = it },
                            { showQqLogin = it }, { sourceConfirm = it },
                            shownGroups,
                        ) { sub = it }
                        SettingsSub.General -> generalSection(vm)
                        SettingsSub.Storage -> storageSection(vm)
                        SettingsSub.Personalize -> personalizeSection(vm, theme, onTheme)
                        SettingsSub.Audio -> audioSection(vm, audioQuality) { audioQuality = it; vm.store.audioQuality = it }
                        SettingsSub.Lyrics -> lyricsSection(vm)
                        SettingsSub.Achievements -> achievementsSection(vm, profile, detailLabel = achievementSource) { achievementSource = it }
                        SettingsSub.Account -> accountSection(vm)
                    }
                }
                // 本轮：顶部 24dp 淡出按滚动状态恢复——0.1.21 为修「第一个
                // 栏自带渐变」把整层删掉后，滚动态下内容顶边是硬切、顶栏
                // 边缘没有任何模糊/淡出。现在只在列表已离开顶部（能往回
                // 滚）时画顶部淡出，停在顶部时不画（0.1.21 的修复不回退）；
                // 一级页与各二级页都适用。
                val showTopFade by remember { androidx.compose.runtime.derivedStateOf { listState.canScrollBackward } }
                if (showTopFade) {
                    Box(
                        Modifier.fillMaxWidth().height(24.dp).align(Alignment.TopCenter).background(
                            Brush.verticalGradient(listOf(sheetBg, Color.Transparent)),
                        ),
                    )
                }
                // 本轮（0124）第 3 项：底部淡出带原先无条件绘制——主页面
                // 内容不满一屏（不用滚）时，列表底也压着一条 24dp 的
                // Transparent→sheetBg 渐变带，玻璃模式下 sheetBg 是半透明
                //  veil 色、带下又透出 85dp 玻璃模糊，视觉上就是页底一条
                // 「莫名的条」。与顶带同口径：仅当列表还能向下滚
                // （canScrollForward）时才画，内容到底/不满屏不画。
                // 本轮（0128）第 1 条 b：淡出改为一级页与全部二级页都画
                // （0124 第 3 项当时只给一级页）——内容 Box 的 bottom
                // padding 已去掉，淡出锚点就是屏幕真底边。
                val showBottomFade by remember { derivedStateOf { listState.canScrollForward } }
                if (showBottomFade) {
                    Box(
                        Modifier.fillMaxWidth().height(24.dp).align(Alignment.BottomCenter).background(
                            Brush.verticalGradient(listOf(Color.Transparent, sheetBg)),
                        ),
                    )
                }
                }
                }
                }
                }
                // 0.1.16 第 2 条：登录弹窗移出 LazyColumn——之前是零高度的
                // list item，spacedBy(12.dp) 下会在列表底多出空隙；
                // AlertDialog 是独立窗口，放哪里渲染都一样。
                if (showLogin) LoginDialog(vm) { showLogin = false }
                if (showQqLogin) QqSmsLoginDialog(vm, onDismiss = { showQqLogin = false })
                // 第六轮第 19 项：开关 / 退出登录的二次确认弹窗（AlertDialog，
                // 默认内容边距 24dp 横向，与页边距一致）。
                sourceConfirm?.let { confirm ->
                    SourceConfirmDialog(
                        confirm = confirm,
                        onDismiss = { sourceConfirm = null },
                        onConfirm = {
                            when (confirm) {
                                is SourceConfirm.Toggle -> vm.setSourceEnabled(confirm.source, confirm.enable)
                                is SourceConfirm.Logout -> when (confirm.source) {
                                    MusicSource.NETEASE -> vm.logout()
                                    MusicSource.QQ -> vm.qqLogout()
                                    // LOCAL / YouTubeMusic have no login to log out of (no confirm dialog offers it).
                                    MusicSource.LOCAL -> Unit
                                    MusicSource.YOUTUBEMUSIC -> Unit
                                }
                            }
                            sourceConfirm = null
                        },
                    )
                }
            }
        }
    }
}

/**
 * 「我的」Pad 滑动主从布局（本轮 0136 第 10 条，替代 0130 第 5 条
 * 的静态双列 + 整页二级页）：一级态 = 账号区（4) + 入口列（6)；
 * 点任一入口后进入主从态——账号区整体向左滑出（固定宽、只做位移、
 * 被父容器裁掉），入口列左移到「4」位落成主栏（宽 6→4)，二级页
 * 内容从右缘滑入「6」区；返回时同一进度反向播放。两态共用一个
 * 0→1 进度（animateFloatAsState，360ms FastOutSlowIn)，三列的位移
 * 全走 Modifier.offset 的布局阶段 lambda——动画期间不触发重组、
 * 不改任何模糊：覆盖页根部的 85dp 玻璃采样的是静止的下层页面、
 * 三列内容本身都是实色卡（无 haze)，滑动不产生逐帧重采样（与
 * 第 3 条「更多」面板的卡顿教训同源处理）。入口列宽 6→4 的变化
 * 会让其 LazyColumn 逐帧重排——行内容是简单卡行，代价可控，且
 * 这是「入口列落位成 4」本身要求的几何。滚动状态：账号/入口两
 * 列由 PadSettingsColumn 内部 remember（布局全程不卸载、位置不
 * 丢）；二级页列按 sub 从外层 listStates 取（与手机同口径）。
 * 退场动画期间 shownSub 保留将退出的二级页，进度归零才卸载；
 * 主从态下点另一入口直接换 shownSub 内容（面板不位移）。
 * 打开中的入口行带选中态（primaryContainer，见 SubRow)。
 */
@Composable
private fun PadSettingsSlidingLayout(
    sheetBg: Color,
    sub: SettingsSub?,
    accountContent: LazyListScope.() -> Unit,
    entryContent: LazyListScope.() -> Unit,
    subListState: (SettingsSub) -> LazyListState,
    subContent: LazyListScope.(SettingsSub) -> Unit,
) {
    var shownSub by remember { mutableStateOf<SettingsSub?>(null) }
    LaunchedEffect(sub) { if (sub != null) shownSub = sub }
    val progress by animateFloatAsState(
        targetValue = if (sub != null) 1f else 0f,
        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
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

/**
 * 二级页列（本轮 0136 第 10 条）：与手机版二级页同一副外壳——
 * LazyColumn（顶 12dp / 组间 12dp / 底 24dp）+ 按滚动状态出没的
 * 上下淡出（口径与 SettingsOverlay 原二级页块逐字一致），Pad
 * 主从布局的右区用它装二级页内容。
 */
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
}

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
}

/** 第六轮第 19 项：源开关 / 退出登录的二次确认（弹窗，Q12-2）。 */
private sealed interface SourceConfirm {
    data class Toggle(val source: MusicSource, val enable: Boolean) : SourceConfirm
    data class Logout(val source: MusicSource) : SourceConfirm
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private fun androidx.compose.foundation.lazy.LazyListScope.mainSections(
    vm: AppViewModel,
    theme: ThemePreferences,
    onTheme: (ThemePreferences) -> Unit,
    profile: com.tokimusic.app.data.model.UserProfile?,
    authState: AuthState,
    qqProfile: com.tokimusic.app.data.api.QqProfile?,
    neteaseEnabled: Boolean,
    qqEnabled: Boolean,
    youtubeEnabled: Boolean,
    qqLoggedIn: Boolean,
    customAvatarPath: String,
    customDisplayName: String,
    customUserId: String,
    onShowLogin: (Boolean) -> Unit,
    onShowQqLogin: (Boolean) -> Unit,
    onRequestConfirm: (SourceConfirm) -> Unit,
    // 0.1.16 第 2 条：一级页板块淡入上浮的已播记录（sheet 作用域）。
    shownGroups: MutableSet<String>,
    onOpenSub: (SettingsSub) -> Unit,
) {
    // 本轮（0130）第 5 条：拆成账号区 + 设置入口两半——手机版仍按
    // 原顺序拼在同一列（行为不变），Pad 版一级页分置左右两列。
    mainAccountSections(vm, theme, onTheme, profile, authState, qqProfile, neteaseEnabled, qqEnabled, youtubeEnabled, qqLoggedIn, customAvatarPath, customDisplayName, customUserId, onShowLogin, onShowQqLogin, onRequestConfirm, shownGroups, onOpenSub)
    mainEntrySections(vm, theme, onTheme, profile, authState, qqProfile, neteaseEnabled, qqEnabled, youtubeEnabled, qqLoggedIn, customAvatarPath, customDisplayName, customUserId, onShowLogin, onShowQqLogin, onRequestConfirm, shownGroups, null, onOpenSub)
}

/**
 * 「我的」一级页账号区（本轮 0130 第 5 条从 mainSections 拆出）：
 * 头像卡 + 三源账号行 + 登录过期卡。Pad 版居左列（4），手机版与
 * [mainEntrySections] 同列按原顺序渲染。
 */
private fun androidx.compose.foundation.lazy.LazyListScope.mainAccountSections(
    vm: AppViewModel,
    theme: ThemePreferences,
    onTheme: (ThemePreferences) -> Unit,
    profile: com.tokimusic.app.data.model.UserProfile?,
    authState: AuthState,
    qqProfile: com.tokimusic.app.data.api.QqProfile?,
    neteaseEnabled: Boolean,
    qqEnabled: Boolean,
    youtubeEnabled: Boolean,
    qqLoggedIn: Boolean,
    customAvatarPath: String,
    customDisplayName: String,
    customUserId: String,
    onShowLogin: (Boolean) -> Unit,
    onShowQqLogin: (Boolean) -> Unit,
    onRequestConfirm: (SourceConfirm) -> Unit,
    // 0.1.16 第 2 条：一级页板块淡入上浮的已播记录（sheet 作用域）。
    shownGroups: MutableSet<String>,
    onOpenSub: (SettingsSub) -> Unit,
) {
    item {
        // 0.1.16 第 2 条：头像卡是第一组（stagger 第 0 档）；组间
        // 12dp 由 LazyColumn 的 spacedBy 给，顶上不再另加 Spacer
        // （标题行底边距 12dp 就是顶上间距）。
        // 0.1.13 第 18 项：头像 / 显示名 / ID 自定义（Tokinote 方案——
        // 头像用图片选择器挑图后拷进应用私有目录，显示名与 ID 用展开的
        // OutlinedTextField 编辑，保存即生效）。
        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        var editing by remember { mutableStateOf(false) }
        // 0.1.17 第 16 项：展开 chevron 的旋转角（0° 收起 / 180° 展开），
        // 放在 Card 外层记，避免在 profile 条件分支里记动画状态。
        val chevronRotation by animateFloatAsState(
            targetValue = if (editing) 180f else 0f,
            animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
            label = "editChevron",
        )
        // 0.1.21：编辑区预填当前登录用户的真实值——User 预填昵称
        // （自定义名优先）、ID 预填默认 ID（自定义优先）；未登录时
        // 编辑区不展开（profile == null 才有编辑按钮），卡面本身
        // 显示明确的未登录态，不留空白假装有值。
        var nameDraft by remember(customDisplayName, profile?.nickname) {
            mutableStateOf(customDisplayName.ifBlank { profile?.nickname ?: "" })
        }
        var idDraft by remember(customUserId, profile?.uid) {
            mutableStateOf(
                if (profile == null) customUserId
                else customUserId.ifBlank { defaultCustomId(vm.store.firstLoginMs, profile.uid) },
            )
        }
        val avatarPicker = rememberLauncherForActivityResult(
            ActivityResultContracts.PickVisualMedia(),
        ) { uri ->
            if (uri != null) {
                scope.launch {
                    val path = saveProfileAvatar(context, uri)
                    if (path != null) {
                        vm.setCustomAvatarPath(path)
                        Toast.makeText(context, context.getString(R.string.settings_avatar_changed), Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(context, context.getString(R.string.settings_avatar_change_failed), Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
        Card(
            Modifier.fillMaxWidth().padding(horizontal = 4.dp)
                .then(settingsGroupEnterModifier("main-avatar", 0, shownGroups)),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        ) {
            Row(Modifier.padding(24.dp), verticalAlignment = Alignment.CenterVertically) {
                Box {
                    // 0.1.21：头像加一圈约 25% 透明度的柔和阴影环——
                    // 账户卡渐变去掉后头像容易融进纯色背景，靠这圈
                    // 阴影把头像从背景里分出来（深浅模式同值成立）。
                    Box(
                        Modifier.shadow(
                            elevation = 6.dp,
                            shape = CircleShape,
                            clip = false,
                            ambientColor = Color.Black.copy(alpha = 0.25f),
                            spotColor = Color.Black.copy(alpha = 0.25f),
                        ),
                    ) {
                        Avatar(customAvatarPath.ifBlank { profile?.avatarUrl ?: "" }, 64)
                    }
                    Box(
                        Modifier.align(Alignment.BottomEnd).size(24.dp).clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                            .clickable { avatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Rounded.Edit,
                            contentDescription = stringResource(R.string.settings_change_avatar),
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    TokiText(
                        customDisplayName.ifBlank { profile?.nickname ?: stringResource(R.string.settings_not_logged_in) },
                        style = MaterialTheme.typography.headlineSmall,
                    )
                    // 0.1.21（用户追加）：头像旁不再重复显示 UID/ID——
                    // 下方编辑区已有 User/ID 两栏，头像旁只留昵称；
                    // 未登录时保留扫码登录提示行。
                    if (profile == null) {
                        TokiText(
                            stringResource(R.string.settings_login_hint_qr),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (profile != null) {
                    // 0.1.17 第 16 项：文字“编辑”按钮改成展开 chevron
                    // icon，旋转 180° 表示展开/收起。
                    IconButton(onClick = { editing = !editing }) {
                        Icon(
                            Icons.Rounded.KeyboardArrowDown,
                            contentDescription = if (editing) stringResource(R.string.settings_collapse) else stringResource(R.string.settings_edit),
                            modifier = Modifier.graphicsLayer { rotationZ = chevronRotation },
                        )
                    }
                }
            }
            // 0.1.17 第 16 项：编辑区展开/收起用 AnimatedVisibility
            //（淡入 + 纵向展开 / 淡出 + 纵向收起），不再生硬跳变。
            AnimatedVisibility(
                visible = editing && profile != null,
                enter = fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()) +
                    expandVertically(MaterialTheme.motionScheme.defaultSpatialSpec()),
                exit = fadeOut(MaterialTheme.motionScheme.defaultEffectsSpec()) +
                    shrinkVertically(MaterialTheme.motionScheme.defaultSpatialSpec()),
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
                    // 0.1.17 第 16 项：保存/取消按钮居右对齐。
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
                    ) {
                        Button(
                            onClick = {
                                vm.setCustomDisplayName(nameDraft.trim())
                                vm.setCustomUserId(idDraft.trim())
                                editing = false
                            },
                            Modifier.height(56.dp),
                        ) { TokiText(stringResource(R.string.settings_save)) }
                        OutlinedButton(
                            onClick = {
                                nameDraft = customDisplayName.ifBlank { profile?.nickname ?: "" }
                                idDraft = if (profile == null) customUserId
                                    else customUserId.ifBlank { defaultCustomId(vm.store.firstLoginMs, profile.uid) }
                                editing = false
                            },
                            Modifier.height(56.dp),
                        ) { TokiText(stringResource(R.string.common_cancel)) }
                    }
                }
            }
            if (profile == null) {
                Button(onClick = { onShowLogin(true) }, Modifier.padding(start = 24.dp, end = 24.dp, bottom = 24.dp).height(56.dp)) {
                    TokiText(stringResource(R.string.settings_qr_login))
                }
            }
        }
    }
    // 第六轮第 19 项：网易云 / QQ 各一 logo 行——左侧源专属图标
    // （0.1.13 第 1 / 2 项的 mingcute 矢量，品牌色 tint），中间源名 +
    // 账号（未登录显示“未登录”），右侧开关 + 退出按钮；开关与退出都
    // 要二次确认（弹窗）；未登录时开关置灰不可点，只显示登录按钮。
    // 0.1.13 第 18 项：显示名改名（网易云音乐 → NeteaseMusic、
    // QQ音乐 → QQMusic）。0.1.15 第 18 项：NeteaseMusic 行下方只显示 UID，
    // 不再显示昵称（ID 只在头像卡的 UID 下方单独一行是旧说法，现以此处为准）。
    // 第 4 项：QQ 的登录态只看凭证（qqLoggedIn），资料拉取失败也不锁开关。
    // 0.1.13 第 12 项：加入天数卡片已搬进成就页，这里不再显示。
    // 0.1.16 第 2 条：两源行是一组（stagger 第 1 档），组内 4dp 细缝。
    item {
        Column(
            Modifier.fillMaxWidth().then(settingsGroupEnterModifier("main-sources", 1, shownGroups)),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            SourceRow(
                name = "NeteaseMusic",
                iconRes = R.drawable.ic_source_netease,
                // 0.1.16 第 1 项：源图标底色改用户指定的 #ff5757（圆底
                // 仍 15% 淡色、图标用新色全色，设计语言不变，只换色相）。
                iconTint = NeteaseBadgeBackground,
                accountText = profile?.let { "UID ${it.uid}" },
                loggedIn = profile != null,
                enabled = neteaseEnabled,
                onToggle = { onRequestConfirm(SourceConfirm.Toggle(MusicSource.NETEASE, it)) },
                onLogout = { onRequestConfirm(SourceConfirm.Logout(MusicSource.NETEASE)) },
                onLogin = { onShowLogin(true) },
                // 0.1.15 第 21 项：两源行同组（首项）。
                position = SegmentPosition.First,
            )
            SourceRow(
                name = "QQMusic",
                iconRes = R.drawable.ic_source_qq,
                // 0.1.16 第 1 项：源图标底色改用户指定的 #879101。
                iconTint = QqBadgeBackground,
                // 0.1.21（用户追加）：QQ 有真实 ID 就显示——musicId 是
                // 登录凭证绑定的真实账号 ID（QqProfile 登录时带回），
                // 与网易云行同款在账号行呈现；为空时只显示昵称（维持
                // 现状），不编造、不占位。
                accountText = qqProfile?.let { p ->
                    if (p.musicId.isNotBlank()) "${p.nickname} · ID ${p.musicId}" else p.nickname
                } ?: if (qqLoggedIn) stringResource(R.string.settings_logged_in) else null,
                loggedIn = qqLoggedIn,
                enabled = qqEnabled,
                onToggle = { onRequestConfirm(SourceConfirm.Toggle(MusicSource.QQ, it)) },
                onLogout = { onRequestConfirm(SourceConfirm.Logout(MusicSource.QQ)) },
                onLogin = { onShowQqLogin(true) },
                // 0.1.15 第 21 项：同组分段（本轮三源：QQ 改中项）。
                position = SegmentPosition.Middle,
            )
            // 本轮（0124）第 19 项：YouTubeMusic 源行——无账号体系
            // （无需登录、无退出），只有启用开关，默认开。
            SourceRow(
                name = "YouTubeMusic",
                iconRes = R.drawable.ic_source_youtube,
                iconTint = com.tokimusic.app.ui.components.YtBadgeBackground,
                accountText = stringResource(R.string.settings_no_login_needed),
                loggedIn = false,
                enabled = youtubeEnabled,
                onToggle = { onRequestConfirm(SourceConfirm.Toggle(MusicSource.YOUTUBEMUSIC, it)) },
                onLogout = {},
                onLogin = {},
                requiresLogin = false,
                position = SegmentPosition.Last,
            )
        }
    }
    // 0.1.16 第 2 条：过期提示是独立一组（stagger 第 2 档），上下
    // 8dp 边距删掉——组间 12dp 由 spacedBy 给。
    if (authState == AuthState.Expired) item {
        Card(
            onClick = { onShowLogin(true) },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)
                .then(settingsGroupEnterModifier("main-expired", 2, shownGroups)),
            shape = MaterialTheme.shapes.extraLarge,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
        ) {
            TokiText(
                stringResource(R.string.login_expired_qr),
                Modifier.padding(24.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
        }
    }
}

/**
 * 「我的」一级页设置入口组（本轮 0130 第 5 条从 mainSections 拆出）：
 * 通用 / 存储 / 设计 / 音频 / 歌词 / 成就 / 账号七个二级页入口。
 * Pad 版居右列（6），手机版紧随账号区同列渲染。
 */
private fun androidx.compose.foundation.lazy.LazyListScope.mainEntrySections(
    vm: AppViewModel,
    theme: ThemePreferences,
    onTheme: (ThemePreferences) -> Unit,
    profile: com.tokimusic.app.data.model.UserProfile?,
    authState: AuthState,
    qqProfile: com.tokimusic.app.data.api.QqProfile?,
    neteaseEnabled: Boolean,
    qqEnabled: Boolean,
    youtubeEnabled: Boolean,
    qqLoggedIn: Boolean,
    customAvatarPath: String,
    customDisplayName: String,
    customUserId: String,
    onShowLogin: (Boolean) -> Unit,
    onShowQqLogin: (Boolean) -> Unit,
    onRequestConfirm: (SourceConfirm) -> Unit,
    // 0.1.16 第 2 条：一级页板块淡入上浮的已播记录（sheet 作用域）。
    shownGroups: MutableSet<String>,
    // 本轮（0136）第 10 条：Pad 主从布局下当前打开的二级页（入口行
    // 显示选中态）；手机恒 null。放在 onOpenSub 之前——尾随 lambda
    // 要继续绑 onOpenSub。
    selectedSub: SettingsSub? = null,
    onOpenSub: (SettingsSub) -> Unit,
) {
    // 0.1.15 第 21 项：五入口行同组分段圆角（通用首项、成就末项）。
    // 0.1.16 第 2 条：五入口行是一组（stagger 第 3 档），组内 4dp 细缝。
    item {
        Column(
            Modifier.fillMaxWidth().then(settingsGroupEnterModifier("main-entries", 3, shownGroups)),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            SubRow(stringResource(R.string.settings_general), onClick = { onOpenSub(SettingsSub.General) }, position = SegmentPosition.First, selected = selectedSub == SettingsSub.General)
            // 0.1.21 追加：存储入口（通用下方）——占用总览/缓存清理/三桶占用。
            SubRow(stringResource(R.string.settings_storage), onClick = { onOpenSub(SettingsSub.Storage) }, position = SegmentPosition.Middle, selected = selectedSub == SettingsSub.Storage)
            SubRow(stringResource(R.string.settings_design), onClick = { onOpenSub(SettingsSub.Personalize) }, position = SegmentPosition.Middle, selected = selectedSub == SettingsSub.Personalize)
            SubRow(stringResource(R.string.settings_audio), onClick = { onOpenSub(SettingsSub.Audio) }, position = SegmentPosition.Middle, selected = selectedSub == SettingsSub.Audio)
            SubRow(stringResource(R.string.settings_lyrics), onClick = { onOpenSub(SettingsSub.Lyrics) }, position = SegmentPosition.Middle, selected = selectedSub == SettingsSub.Lyrics)
            // 0.1.13 第 12 项：成就页入口（加入天数搬进成就页）。
            SubRow(stringResource(R.string.settings_achievements), onClick = { onOpenSub(SettingsSub.Achievements) }, position = SegmentPosition.Middle, selected = selectedSub == SettingsSub.Achievements)
            // 本轮（0124）第 18 项：「Toki 账号」二级页（Google 绑定 +
            // Drive 同步）——替换 0.1.21 的「管理你的 Toki 账号」占位
            // 入口（原为只弹提示的假入口）。
            // 本轮（0127）第 6 条：改名「账号」，行内标题后带 beta 徽章。
            SubRow(stringResource(R.string.settings_account), onClick = { onOpenSub(SettingsSub.Account) }, position = SegmentPosition.Last, badge = "beta", selected = selectedSub == SettingsSub.Account)
        }
    }
}

/**
 * 设置入口行（第 8 项，TokiNote 我的页 function card 做法）：28dp 圆角
 * surface 容器底卡，标题 + 右侧 chevron，64dp 高。
 * 0.1.15 第 21 项：五入口行同组分段圆角（通用首项、成就末项，中间 4dp）。
 */
@Composable
private fun SubRow(
    title: String,
    onClick: () -> Unit,
    position: SegmentPosition = SegmentPosition.Single,
    // 本轮（0127）第 6 条：标题后的小徽章（如「账号」的 "beta"），
    // 非空时在标题正后方渲染；样式与音乐等级徽章同款（见 BetaBadge）。
    badge: String? = null,
    // 本轮（0136）第 10 条：选中态——Pad 主从布局下入口列落位成
    // 主栏后，当前打开的二级页入口要可辨：卡底换 primaryContainer、
    // 标题与 chevron 换 onPrimaryContainer（M3 选中卡口径，与
    // 歌手页 SectionPill 选中 = 主色系的既有做法同族）。手机不传。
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
                BetaBadge(Modifier.padding(start = 8.dp))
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

/**
 * 本轮（0127）第 6 条：beta 小徽章——与音乐等级徽章（资料库等级块 /
 * 悬浮标题栏 titleBadge）同款：surfaceContainerHigh 底、6dp 圆角、
 * labelSmall、onSurfaceVariant 字。
 */
@Composable
private fun BetaBadge(modifier: Modifier = Modifier) {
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

/** 0.1.13 第 12 项：加入天数的一行（label + 天数；days 为 null 时显示“—”）。
 * 本轮（0136）第 11 条：加 joinedDateText——加入日期的数字文本
 * （yyyy-MM-dd），成就页来源列表的 X/Y 位显示它。 */
data class JoinedDayEntry(val label: String, val iconRes: Int, val days: Int?, val joinedDateText: String? = null)

/** 加入日期的数字格式（纯函数，可单测）：yyyy-MM-dd、UTC——与
 * QqQimei 的日期格式化同口径（固定时区，设备时区不影响日期）。 */
fun formatJoinDate(epochMs: Long): String {
    val fmt = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
    fmt.timeZone = java.util.TimeZone.getTimeZone("UTC")
    return fmt.format(java.util.Date(epochMs))
}

/**
 * 0.1.13 第 12 项：成就页的加入天数行（纯函数，可单测）——
 * TokiMusic（首次登录时间起算，需 > 0 才显示）、NeteaseMusic
 * （createDays，< 0 时 days 为 null）。QQMusic 不显示：QQ 接口不返回
 * 注册时间，首次登录与手动填写两种替代均已被用户否决（2026-11-24），
 * 见 NOTES。未登录的源不显示。
 *
 * 本轮（0136）第 11 条：joinedDateText 口径——TokiMusic 是本地
 * firstLoginMs 的真实日期；NeteaseMusic 网易云不给可用注册时间
 * 戳（/api/v1/user/detail 的 createTime 恒 -1，第五轮第 24 项已
 * 实测，上游模块只是透传），日期只能由服务端 createDays 反推
 * （now − createDays 天），误差至多一天；详情页的大数字用
 * createDays 原值、不经反推。
 */
fun joinedDaysEntries(
    firstLoginMs: Long,
    neteaseCreateDays: Int?,
    nowMs: Long,
): List<JoinedDayEntry> {
    val entries = mutableListOf<JoinedDayEntry>()
    if (firstLoginMs > 0L) {
        entries += JoinedDayEntry(
            "TokiMusic", R.drawable.ic_launcher_foreground,
            daysSince(firstLoginMs, nowMs).toInt(),
            joinedDateText = formatJoinDate(firstLoginMs),
        )
    }
    if (neteaseCreateDays != null) {
        entries += JoinedDayEntry(
            "NeteaseMusic",
            R.drawable.ic_source_netease,
            if (neteaseCreateDays >= 0) neteaseCreateDays else null,
            joinedDateText = if (neteaseCreateDays >= 0) formatJoinDate(nowMs - neteaseCreateDays * 86_400_000L) else null,
        )
    }
    return entries
}

/** 本轮（0124）第 7 项：成就详情（纯函数，JVM 单测覆盖）——点勋章卡看详情：名称、说明、进度/解锁状态。 */
data class AchievementDetail(
    val title: String,
    val description: String,
    val progressText: String,
    val statusText: String,
)

/**
 * 本轮（0127）第 9 条：成就详情的文案标签——默认值是简体中文
 * （既有单测锁定的口径不变），UI 层用 stringResource 拼当前
 * 语言的标签传入，纯函数本身不依赖 Android 资源。
 */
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
 * 成就页（本轮 0136 第 11 条整体改造，替代 0.1.13 第 12 项的两列
 * 勋章卡 + 0124 第 7 项的详情弹窗）：结构 = 来源列表 + 来源详情，
 * Pad 与手机同构、只是呈现方式不同——
 * - Pad：本 section 在「我的」主从布局的右区（6）内再分 4:6：
 *   左（4）来源文本列表（TokiMusic / NeteaseMusic 两行，源名 +
 *   加入日期数字），右（6）选中来源的详情区（AchievementDetail
 *   Pane，底色区延展到区底）。选中缺省 = 第一项（主从惯例恒有
 *   选中），点列表行切换。
 * - 手机：一级 = 来源文本列表（整页），点一行进二级详情页
 *   （AchievementDetailPane 同款整页呈现），返回回列表（返回
 *   优先关详情，见 SettingsOverlay 的 BackHandler 与标题栏钮）。
 * 成就数据与口径不变（joinedDaysEntries / achievementDetail）；
 * 旧详情弹窗的内容（标题/说明/状态）搬进详情区，进度即左下大
 * 数字本身、不再单列一行。未登录任何源时列表侧显示空态。
 * QQMusic 不显示（见 joinedDaysEntries）。
 */
private fun androidx.compose.foundation.lazy.LazyListScope.achievementsSection(
    vm: AppViewModel,
    profile: com.tokimusic.app.data.model.UserProfile?,
    // 本轮（0136）第 11 条：Pad 分栏与详情导航（状态在
    // SettingsOverlay 作用域，见 achievementSource）。
    pad: Boolean = false,
    detailLabel: String? = null,
    onOpenDetail: (String) -> Unit = {},
) {
    val entries = joinedDaysEntries(
        vm.store.firstLoginMs,
        profile?.createDays,
        System.currentTimeMillis(),
    )
    if (pad) {
        item {
            if (entries.isEmpty()) {
                TokiText(
                    stringResource(R.string.settings_join_days_login_hint),
                    Modifier.padding(horizontal = 4.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            } else {
                val selected = entries.firstOrNull { it.label == detailLabel } ?: entries.first()
                Row(Modifier.fillMaxWidth().fillParentMaxHeight()) {
                    Column(Modifier.weight(4f).fillMaxHeight().padding(end = 16.dp)) {
                        TokiText(stringResource(R.string.settings_join_days), Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(12.dp))
                        for (entry in entries) {
                            AchievementSourceRow(entry, selected = entry.label == selected.label) { onOpenDetail(entry.label) }
                        }
                        Spacer(Modifier.height(12.dp))
                        TokiText(
                            stringResource(R.string.settings_more_achievements),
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
        // 0.1.16 第 2 条：标题不再自带上下边距——组间 12dp 由 spacedBy 给。
        TokiText(stringResource(R.string.settings_join_days), Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.titleMedium)
    }
    if (entries.isEmpty()) {
        item {
            TokiText(
                stringResource(R.string.settings_join_days_login_hint),
                Modifier.padding(horizontal = 4.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    } else {
        items(entries) { entry ->
            AchievementSourceRow(entry, selected = false) { onOpenDetail(entry.label) }
        }
    }
    item {
        TokiText(
            stringResource(R.string.settings_more_achievements),
            Modifier.padding(horizontal = 4.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

/** 成就来源列表的一行（本轮 0136 第 11 条）：源名 + 加入日期数字
 * 两行文本；Pad 上选中行走 primaryContainer 选中态（与第 10 条
 * 设置入口行同口径），手机行无选中态（点按即进二级页）。 */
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
 * 成就来源详情区（本轮 0136 第 11 条，Pad「6」区与手机二级页
 * 共用）：surfaceContainerHigh 底色区，上两角 28dp 圆角、下边
 * 不封口（区高由调用方给满，底色直延到区域底边）；内容全局居
 * 左——左上是来源 logo（72dp），其下是成就内容（标题/说明/状
 * 态，文案与旧详情弹窗同源 achievementDetail），左下是「源名 /
 * 已加入天数 / 超大天数数字 + 天」块（weight 弹簧把该块压到
 * 底部）。天数未知时数字位显示「—」。
 */
@Composable
private fun AchievementDetailPane(entry: JoinedDayEntry, modifier: Modifier = Modifier) {
    val detail = achievementDetail(
        entry,
        AchievementLabels(
            tokiTitle = stringResource(R.string.settings_companion_toki_title),
            tokiDesc = stringResource(R.string.settings_companion_toki_desc),
            neteaseTitle = stringResource(R.string.settings_companion_netease_title),
            neteaseDesc = stringResource(R.string.settings_companion_netease_desc),
            joinedDaysTemplate = stringResource(R.string.settings_joined_days),
            joinedDaysUnknown = stringResource(R.string.settings_joined_days_unknown),
            achieved = stringResource(R.string.settings_achieved),
            achievedDaysUnknown = stringResource(R.string.settings_achieved_days_unknown),
        ),
    )
    Box(
        modifier
            .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        ) {
            Icon(
                painterResource(entry.iconRes),
                contentDescription = null,
                modifier = Modifier.size(72.dp),
            )
            Spacer(Modifier.height(20.dp))
            TokiText(detail.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            if (detail.description.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                TokiText(detail.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(12.dp))
            TokiText(stringResource(R.string.settings_achievement_status, detail.statusText), style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.weight(1f))
            Spacer(Modifier.height(24.dp))
            TokiText(entry.label, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            TokiText(stringResource(R.string.achievement_joined_label), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(verticalAlignment = Alignment.Bottom) {
                TokiText(
                    entry.days?.toString() ?: "—",
                    style = androidx.compose.ui.text.TextStyle(fontSize = 80.sp, fontWeight = FontWeight.Bold),
                )
                Spacer(Modifier.width(8.dp))
                TokiText(
                    stringResource(R.string.achievement_day_unit),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(bottom = 14.dp),
                )
            }
        }
    }
}

/**
 * 0.1.13 第 18 项：把图片选择器挑到的头像拷进应用私有目录
 * （Tokinote 的 Attachments.copyImage 做法），返回绝对路径，失败返回 null。
 */
suspend fun saveProfileAvatar(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
    runCatching {
        val file = File(context.filesDir, "profile_avatar.jpg")
        context.contentResolver.openInputStream(uri)?.use { input ->
            file.outputStream().use { output -> input.copyTo(output) }
        } ?: return@runCatching null
        file.absolutePath
    }.getOrNull()
}

private fun androidx.compose.foundation.lazy.LazyListScope.generalSection(vm: AppViewModel) {
    // 0.1.17 第 7 项：通用页备注文本全部移到栏外（音频页范式：卡片外
    // 单独 item 的 bodySmall 说明行）；每行开关一张 Single 卡 + 一条
    // 栏外备注，不再把说明塞进卡片里。
    // 本轮（0127）第 8 条：「直连 NeteaseMusic」整行删除——它是从
    // 自建服务时代留下的连通性自测（测试连接按钮 + apiHealth 探针 +
    // 已连通/连不上状态行）；Android 自原生直连后没有服务端可选，
    // 探针与 VM 的 testConnection / health 流、NeteaseApi.apiHealth
    // 与 ApiHealth 类型一并删除（见 NOTES 第 8 条）。
    // 本轮（0128）第 19 条：原「实时通知」开关整行删除——媒体通知
    // 恒开（PlayerController 的 onUpdateNotification 门控已拆），
    // 通用页此处不补任何行。「锁屏歌词」开关按用户最终口径放在
    // 设置 > 歌词（见 lyricsSection，第 18 条）。
    // 本轮（0127）第 7 条：实时歌词开关已移到设置 > 歌词（见
    // lyricsSection），通用页不再有这一行；偏好 key 不变。
    // 0.1.17 第 13 项：听歌记录上报开关（默认开，用户 2026-11-25 定）。
    item {
        var scrobble by remember { mutableStateOf(vm.store.scrobbleEnabled) }
        SettingsSubCard(onClick = { val nv = !scrobble; scrobble = nv; vm.store.scrobbleEnabled = nv }) {
            Row(Modifier.fillMaxWidth().height(64.dp), verticalAlignment = Alignment.CenterVertically) {
                TokiText(stringResource(R.string.settings_scrobble), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                Switch(
                    checked = scrobble,
                    onCheckedChange = { scrobble = it; vm.store.scrobbleEnabled = it },
                )
            }
        }
    }
    item {
        TokiText(
            stringResource(R.string.settings_scrobble_desc),
            Modifier.padding(horizontal = 4.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    // 算法推荐开关（0.1.18 引入；0.1.21 热修一度撤除后恢复）：切换两种
    // 推荐形式——关 = 源默认推送，开 = 自制画像推送。本轮（0124）第 13
    // 项起置灰不可操作、默认开（见下方 item 的注释）。
    // 本轮（0124）第 13 项：算法推荐开关置灰不可操作——默认开（见
    // SettingsStore 默认值改 true），整行与开关呈禁用态，点击提示
    // 「不可用」；口味训练在后台照常进行（画像构建/重排不受影响）。
    item {
        val context = LocalContext.current
        // 本轮（0128）第 17 条：点按（提示「不可用」）从卡内 Row 移到
        // 卡片层，按压指示覆盖整卡（与开关行同款）。
        SettingsSubCard(onClick = {
            Toast.makeText(context, context.getString(R.string.settings_algo_unavailable), Toast.LENGTH_SHORT).show()
        }) {
            Row(
                Modifier.fillMaxWidth().height(64.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TokiText(
                    stringResource(R.string.settings_algo),
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
                )
                Switch(
                    checked = vm.store.algorithmRecommendEnabled,
                    onCheckedChange = null,
                    enabled = false,
                )
            }
        }
    }
    item {
        TokiText(
            stringResource(R.string.settings_algo_desc),
            Modifier.padding(horizontal = 4.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    // 本轮（0127）第 8 条：原健康状态行（已连通/连不上）随直连自测
    // 一并删除，health 流已不存在。
    // 0.1.17 第 7 项：启动时检查更新的说明移到栏外（音频页范式），
    // 卡片只留开关行；检查更新 / 关于 / 导出崩溃日志三行是状态类
    // 副标题（当前版本 / 已有 N 份记录），留在行内。
    item {
        // 第五轮第 15 项：启动时检查更新（默认开）；关掉后只在设置里手动检查。
        var checkOnLaunch by remember { mutableStateOf(vm.store.checkUpdateOnLaunch) }
        SettingsSubCard(onClick = { val nv = !checkOnLaunch; checkOnLaunch = nv; vm.store.checkUpdateOnLaunch = nv }) {
            Row(Modifier.fillMaxWidth().height(64.dp), verticalAlignment = Alignment.CenterVertically) {
                TokiText(stringResource(R.string.settings_check_update_on_start), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                Switch(
                    checked = checkOnLaunch,
                    onCheckedChange = { checkOnLaunch = it; vm.store.checkUpdateOnLaunch = it },
                )
            }
        }
    }
    item {
        TokiText(
            stringResource(R.string.settings_check_update_on_start_desc),
            Modifier.padding(horizontal = 4.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    // 0.1.16 第 2 条：检查更新 / 关于 / 导出崩溃日志三张卡是一组，组内 4dp 细缝。
    item {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            // 第三轮第 15 项：手动检查更新（自动检查每次冷启动一次，见 TokiMusicApp）。
            val context = LocalContext.current
            val scope = rememberCoroutineScope()
            var checking by remember { mutableStateOf(false) }
            var update by remember { mutableStateOf<LatestRelease?>(null) }
            // 0.1.15 第 21 项：更新组首项。
            // 0.1.17 第 7 项：整卡可点——点击反馈（涟漪）由卡片本身给，
            // 撑满整个栏位，不再只盖行内区域。
            SettingsSubCard(
                SegmentPosition.First,
                onClick = {
                    if (checking) return@SettingsSubCard
                    checking = true
                    scope.launch {
                        when (val r = UpdateChecker.checkForUpdate(vm.versionName)) {
                            is UpdateCheckResult.UpdateAvailable -> update = r.release
                            UpdateCheckResult.UpToDate -> Toast.makeText(context, context.getString(R.string.settings_update_latest), Toast.LENGTH_SHORT).show()
                            UpdateCheckResult.Failed -> Toast.makeText(context, context.getString(R.string.settings_update_check_failed), Toast.LENGTH_SHORT).show()
                        }
                        checking = false
                    }
                },
            ) {
                SettingsRow(
                    stringResource(R.string.settings_check_update),
                    stringResource(R.string.settings_current_version, vm.versionName),
                    horizontalPadding = 0.dp,
                )
            }
            if (update != null) UpdatePrompt(update!!, currentVersion = vm.versionName) { update = null }
            // About: version read from BuildConfig via ViewModel, never hardcoded.
            // 0.1.15 第 21 项：更新组中间项。
            SettingsSubCard(SegmentPosition.Middle) {
                SettingsRow(
                    stringResource(R.string.settings_about),
                    stringResource(R.string.settings_about_version, vm.versionName, TokiUiHolder.semantic.version),
                    horizontalPadding = 0.dp,
                )
            }
            // 第五轮第 4 项：导出崩溃日志（cacheDir/crash/）。点投放闪退的堆栈
            // 靠它发回定位；没有记录时提示暂无。
            val crashCount = remember { CrashLog.listCrashFiles(context).size }
            // 0.1.15 第 21 项：更新组末项。
            // 0.1.17 第 7 项：整卡可点（同上）。
            SettingsSubCard(
                SegmentPosition.Last,
                onClick = {
                    if (!CrashLog.shareLatestCrash(context)) {
                        Toast.makeText(context, context.getString(R.string.settings_no_crash_log), Toast.LENGTH_SHORT).show()
                    }
                },
            ) {
                SettingsRow(
                    stringResource(R.string.settings_export_crash_log),
                    if (crashCount > 0) stringResource(R.string.settings_crash_count, crashCount) else stringResource(R.string.settings_no_crash_records),
                    horizontalPadding = 0.dp,
                )
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.personalizeSection(
    vm: AppViewModel,
    theme: ThemePreferences,
    onTheme: (ThemePreferences) -> Unit,
) {
    // 外观开关已删（第二轮第 4 项）：主题 / 动态取色 / 种子色控件
    // 随之删除。0.1.17 第 8 项：莫奈配色已删。
    // 0.1.21 第 4 项：玻璃模糊开关删除，玻璃关的实色预设一并删除——
    // 外观固定玻璃。第 7 项：新增浅色模式开关（默认关 = 深色）。
    // 个性化现为两张卡一组：浅色模式（First）+ 减少动效（Last），
    // 组内 4dp 细缝与其它二级页同款。
    item {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            // 0.1.13 第 20 项：二级页每行都有底色（SettingsSubCard）。
            SettingsSubCard(SegmentPosition.First, onClick = { onTheme(theme.copy(lightMode = !theme.lightMode)) }) {
                Row(Modifier.fillMaxWidth().height(64.dp), verticalAlignment = Alignment.CenterVertically) {
                    TokiText(stringResource(R.string.settings_light_mode), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    Switch(checked = theme.lightMode, onCheckedChange = { onTheme(theme.copy(lightMode = it)) })
                }
            }
            SettingsSubCard(SegmentPosition.Last, onClick = { onTheme(theme.copy(reduceMotion = !theme.reduceMotion)) }) {
                Row(Modifier.fillMaxWidth().height(64.dp), verticalAlignment = Alignment.CenterVertically) {
                    TokiText(stringResource(R.string.settings_reduce_motion), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    Switch(checked = theme.reduceMotion, onCheckedChange = { onTheme(theme.copy(reduceMotion = it)) })
                }
            }
        }
    }
    // 本轮（0127）第 9 条：语言切换——四语单选。选择走系统 per-app
    // locales（AppLocale / LocaleManager）由系统持久化并重建
    // Activity 全局生效；选项名用各语言自身的名字，不随当前语言
    // 变化。
    // 本轮（0128）第 9 条：控件形态改下拉行——与「减少动效」行同款
    // 的 64dp 设置行（左标签 + 右控件），右侧显示当前语言 + 下拉
    // 箭头，点整行展开菜单选四语；原单选卡列表删除。
    item {
        val context = LocalContext.current
        var language by remember { mutableStateOf(AppLocale.currentTag(context)) }
        var languageMenuOpen by remember { mutableStateOf(false) }
        val currentLabel = AppLocale.OPTIONS.firstOrNull { it.first == language }?.second
            ?: AppLocale.OPTIONS.first().second
        SettingsSubCard(SegmentPosition.Single) {
            Box {
                Row(
                    Modifier.fillMaxWidth().height(64.dp).clickable { languageMenuOpen = true },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TokiText(stringResource(R.string.settings_language), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    TokiText(currentLabel, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Icon(
                        Icons.Rounded.ArrowDropDown,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                DropdownMenu(expanded = languageMenuOpen, onDismissRequest = { languageMenuOpen = false }) {
                    AppLocale.OPTIONS.forEach { (tag, label) ->
                        DropdownMenuItem(
                            text = { TokiText(label) },
                            onClick = {
                                languageMenuOpen = false
                                language = tag
                                AppLocale.set(context, tag)
                            },
                        )
                    }
                }
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.audioSection(
    vm: AppViewModel,
    quality: String,
    onQualityChange: (String) -> Unit,
) {
    // 0127 第 9 条：选项标签改资源（本函数不是组合作用域，
    // 标签在 item 内按 key 解析，见下方 labelFor）。
    val options = listOf("standard", "higher", "exhigh", "lossless")
    item {
        // 0.1.16 第 2 条：标题不再自带上下边距——组间 12dp 由 spacedBy 给。
        TokiText(
            stringResource(R.string.settings_play_quality),
            Modifier.padding(horizontal = 4.dp),
            style = MaterialTheme.typography.titleLarge,
        )
    }
    // 0.1.15 第 21 项：音质四选项同组分段圆角（按下标算位置）。
    // 0.1.16 第 2 条：四选项是一组，组内 4dp 细缝。
    item {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            options.forEachIndexed { index, key ->
                val label = when (key) {
                    "standard" -> stringResource(R.string.settings_quality_standard)
                    "higher" -> stringResource(R.string.settings_quality_higher)
                    "exhigh" -> stringResource(R.string.settings_quality_exhigh)
                    else -> stringResource(R.string.settings_quality_lossless)
                }
                // 0.1.13 第 20 项：二级页每行都有底色（SettingsSubCard）。
                // 0.1.17 第 7 项：整卡可点——涟漪由卡片给，撑满整个栏位。
                SettingsSubCard(positionOf(index, options.size), onClick = { onQualityChange(key) }) {
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = quality == key, onClick = { onQualityChange(key) })
                        Spacer(Modifier.width(8.dp))
                        TokiText(label, style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
    }
    item {
        TokiText(
            stringResource(R.string.settings_quality_lossless_note),
            Modifier.padding(horizontal = 4.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    item {
        // 第二轮第 6 项 B：杜比 spike 未证实第三方可取杜比流（见 spike 报告），
        // 做空间音频开关——不依赖服务端杜比档位，对立体声内容做系统级空间化。
        var spatialAudio by remember { mutableStateOf(vm.store.spatialAudioEnabled) }
        SettingsSubCard(onClick = {
            val nv = !spatialAudio
            spatialAudio = nv
            vm.store.spatialAudioEnabled = nv
            vm.player.setSpatialAudio(nv)
        }) {
            Row(Modifier.fillMaxWidth().height(64.dp), verticalAlignment = Alignment.CenterVertically) {
                TokiText(stringResource(R.string.settings_spatial_audio), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                Switch(
                    checked = spatialAudio,
                    onCheckedChange = {
                        spatialAudio = it
                        vm.store.spatialAudioEnabled = it
                        vm.player.setSpatialAudio(it)
                    },
                )
            }
        }
    }
    // 0.1.15 第 19 项：空间音频介绍移到卡片外（与无损说明同款式）。
    item {
        TokiText(
            stringResource(R.string.settings_spatial_audio_note),
            Modifier.padding(horizontal = 4.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * 存储页（0.1.21 追加，入口在设置主页「通用」下方）：总占用、缓存
 * （可清理）、本地歌曲三桶占用——全部真实统计（见 VM 的
 * computeStorageStats：文件系统实际字节，统计不到按 0），进页时
 * 统计一次，清理缓存后自动重统计。
 */
private fun androidx.compose.foundation.lazy.LazyListScope.storageSection(vm: AppViewModel) {
    item {
        LaunchedEffect(Unit) { vm.loadStorageStats() }
        val stats by vm.storageStats.collectAsState()
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            SettingsSubCard(SegmentPosition.First) {
                Row(Modifier.fillMaxWidth().height(64.dp), verticalAlignment = Alignment.CenterVertically) {
                    TokiText(stringResource(R.string.settings_storage_total), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    TokiText(
                        stats?.let { formatFileSize(it.totalBytes) } ?: stringResource(R.string.settings_computing),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
            SettingsSubCard(SegmentPosition.Middle) {
                Row(Modifier.fillMaxWidth().height(64.dp), verticalAlignment = Alignment.CenterVertically) {
                    TokiText(stringResource(R.string.settings_cache), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    TokiText(
                        stats?.let { formatFileSize(it.cacheBytes) } ?: "—",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.width(12.dp))
                    TextButton(onClick = { vm.clearCache() }) { TokiText(stringResource(R.string.settings_clear_cache)) }
                }
            }
            for (bucket in LocalBucket.entries) {
                val bucketStats = stats?.buckets?.firstOrNull { it.bucket == bucket }
                SettingsSubCard(
                    if (bucket == LocalBucket.DOWNLOAD) SegmentPosition.Last else SegmentPosition.Middle,
                ) {
                    Row(Modifier.fillMaxWidth().height(64.dp), verticalAlignment = Alignment.CenterVertically) {
                        TokiText(bucket.displayName(), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                        TokiText(
                            bucketStats?.let { stringResource(R.string.settings_storage_bucket, it.count, formatFileSize(it.bytes)) } ?: stringResource(R.string.settings_computing),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
    item {
        TokiText(
            stringResource(R.string.settings_storage_note),
            Modifier.padding(horizontal = 4.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.lyricsSection(vm: AppViewModel) {
    // 逐字高亮开关已删（第二轮第 15 项）：逐字显示固定开启，无开关。
    // 大排查 S4：翻译 / 罗马音两个开关直接读 SharedPreferences 直值
    // 当 checked，点按只写偏好不触发重组——开关看起来没动（与音频页
    // 音质单选同款问题）。改成本地 state 驱动。
    // 0.1.16 第 2 条：两张卡是一组，组内 4dp 细缝。
    item {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            var showTranslation by remember { mutableStateOf(vm.store.showTranslation) }
            // 0.1.13 第 20 项：二级页每行都有底色（SettingsSubCard）。
            // 0.1.15 第 21 项：与罗马音显示同组（首项）。
            // 0.1.17 第 8 项：歌词字体入口已删（歌词默认 Inter），本组只剩两张卡。
            SettingsSubCard(SegmentPosition.First, onClick = { val nv = !showTranslation; showTranslation = nv; vm.store.showTranslation = nv }) {
                Row(Modifier.fillMaxWidth().height(64.dp), verticalAlignment = Alignment.CenterVertically) {
                    TokiText(stringResource(R.string.settings_lyric_translation), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    Switch(
                        checked = showTranslation,
                        onCheckedChange = { showTranslation = it; vm.store.showTranslation = it },
                    )
                }
            }
            // 第五轮第 26 项：罗马音显示（默认关；日语歌有服务端 romalrc 才显示，
            // 无数据不显示），与“翻译显示”同款 64dp 开关行。
            var showRomaji by remember { mutableStateOf(vm.store.showRomaji) }
            // 0.1.15 第 21 项：歌词组末项。
            SettingsSubCard(SegmentPosition.Last, onClick = { val nv = !showRomaji; showRomaji = nv; vm.store.showRomaji = nv }) {
                Row(Modifier.fillMaxWidth().height(64.dp), verticalAlignment = Alignment.CenterVertically) {
                    TokiText(stringResource(R.string.settings_lyric_romaji), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    Switch(
                        checked = showRomaji,
                        onCheckedChange = { showRomaji = it; vm.store.showRomaji = it },
                    )
                }
            }
        }
    }
    // 本轮（0127）第 7 条：实时歌词开关（0.1.17 第 12 项，默认关）从
    // 设置 > 通用移入歌词页；偏好 key（live_lyrics_enabled）与行为
    // 不变，只是位置搬家。开关一张 Single 卡 + 一条栏外备注，与
    // 通用页原来的排版同款。
    item {
        var liveLyrics by remember { mutableStateOf(vm.store.liveLyricsEnabled) }
        SettingsSubCard(onClick = { val nv = !liveLyrics; liveLyrics = nv; vm.store.liveLyricsEnabled = nv }) {
            Row(Modifier.fillMaxWidth().height(64.dp), verticalAlignment = Alignment.CenterVertically) {
                TokiText(stringResource(R.string.settings_live_lyrics), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                Switch(
                    checked = liveLyrics,
                    onCheckedChange = { liveLyrics = it; vm.store.liveLyricsEnabled = it },
                )
            }
        }
    }
    item {
        TokiText(
            stringResource(R.string.settings_live_lyrics_desc),
            Modifier.padding(horizontal = 4.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    // 本轮（0128）第 18 条：锁屏歌词开关（默认关；位置几经调整，
    // 用户最终定在歌词页）——开启后播放中锁屏显示专用歌词页
    // （LockScreenLyricsActivity：锁屏壁纸背景 + 时间 + 歌词 +
    // 播放控制），解锁仍走系统锁屏。
    item {
        var lockScreenLyrics by remember { mutableStateOf(vm.store.lockScreenLyricsEnabled) }
        SettingsSubCard(onClick = { val nv = !lockScreenLyrics; lockScreenLyrics = nv; vm.store.lockScreenLyricsEnabled = nv }) {
            Row(Modifier.fillMaxWidth().height(64.dp), verticalAlignment = Alignment.CenterVertically) {
                TokiText(stringResource(R.string.settings_lock_screen_lyrics), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                Switch(
                    checked = lockScreenLyrics,
                    onCheckedChange = { lockScreenLyrics = it; vm.store.lockScreenLyricsEnabled = it },
                )
            }
        }
    }
    item {
        TokiText(
            stringResource(R.string.settings_lock_screen_lyrics_desc),
            Modifier.padding(horizontal = 4.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    // 0.1.21 追加：悬浮歌词——开关与全部设置（颜色/大小/位置）都在歌词页。
    item {
        FloatingLyricsSettingsCard(vm)
    }
}

/**
 * 悬浮歌词设置（0.1.21 追加）：开关在设置 > 歌词。打开时若没有悬浮窗
 * 权限，先跳系统设置授权，回来授权成功才真正落开；未授权则开关保持
 * 关闭并给一行提示，不反复弹。颜色只有白/黑两档；大小用滑杆；位置
 * 只能在这里调——在预览框里拖动歌词行定上下与左右，悬浮窗本体不可
 * 触摸、不可拖动（见 player/FloatingLyrics.kt 的窗口 flag）。
 * 本轮视觉：开启时开关栏与控制栏连成一个分组板块（开关卡 First、
 * 控制卡 Last，接缝 4dp 小圆角，与设置页其他分组同款 segmentedCorners
 * 规格）；关闭时只剩开关栏、Single 独立圆角。
 */
@Composable
private fun FloatingLyricsSettingsCard(vm: AppViewModel) {
    val context = LocalContext.current
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    var enabled by remember { mutableStateOf(vm.store.floatingLyricsEnabled) }
    var black by remember { mutableStateOf(vm.store.floatingLyricsBlack) }
    var sizeSp by remember { mutableStateOf(clampFloatingTextSizeSp(vm.store.floatingLyricsTextSizeSp)) }
    var topFraction by remember { mutableStateOf(clampFloatingTopFraction(vm.store.floatingLyricsTopFraction)) }
    var horizontalFraction by remember { mutableStateOf(clampFloatingHorizontalFraction(vm.store.floatingLyricsHorizontalFraction)) }
    var permHint by remember { mutableStateOf(false) }
    var pendingEnable by remember { mutableStateOf(false) }

    fun canDraw() = android.provider.Settings.canDrawOverlays(context)

    // 从系统权限页回来（或权限被撤销）时对账：待开启的拿到权限才落开，
    // 没拿到保持关闭并提示；已开启但权限没了的同样关掉并提示。
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                if (pendingEnable) {
                    pendingEnable = false
                    if (canDraw()) {
                        vm.store.floatingLyricsEnabled = true
                        enabled = true
                        permHint = false
                    } else {
                        permHint = true
                    }
                } else if (enabled && !canDraw()) {
                    vm.store.floatingLyricsEnabled = false
                    enabled = false
                    permHint = true
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // 本轮（0128）第 17 条：开关逻辑抽成本地函数，卡片层 onClick 与
    // Switch 共用（整行可点、按压指示覆盖整卡）。
    fun onToggleFloating(want: Boolean) {
        if (!want) {
            vm.store.floatingLyricsEnabled = false
            enabled = false
            permHint = false
        } else if (canDraw()) {
            vm.store.floatingLyricsEnabled = true
            enabled = true
            permHint = false
        } else {
            pendingEnable = true
            runCatching {
                context.startActivity(
                    Intent(
                        android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:" + context.packageName),
                    ),
                )
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        // 开启时与下面的控制卡连成一个分组板块（First + Last）。
        SettingsSubCard(
            if (enabled) SegmentPosition.First else SegmentPosition.Single,
            onClick = { onToggleFloating(!enabled) },
        ) {
            Row(Modifier.fillMaxWidth().height(64.dp), verticalAlignment = Alignment.CenterVertically) {
                TokiText(stringResource(R.string.settings_floating_lyrics), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                Switch(
                    checked = enabled,
                    onCheckedChange = { want -> onToggleFloating(want) },
                )
            }
        }
        if (permHint) {
            TokiText(
                stringResource(R.string.settings_floating_no_permission),
                Modifier.padding(horizontal = 4.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        if (enabled) {
            SettingsSubCard(SegmentPosition.Last) {
                // 颜色：白 / 黑两档。
                Row(Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically) {
                    TokiText(stringResource(R.string.settings_floating_color), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    FilterChip(
                        selected = !black,
                        onClick = { black = false; vm.store.floatingLyricsBlack = false },
                        label = { TokiText(stringResource(R.string.settings_color_white)) },
                    )
                    Spacer(Modifier.width(8.dp))
                    FilterChip(
                        selected = black,
                        onClick = { black = true; vm.store.floatingLyricsBlack = true },
                        label = { TokiText(stringResource(R.string.settings_color_black)) },
                    )
                }
                // 大小：滑杆 12–28sp，松手落盘（预览实时跟随本地状态）。
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    TokiText(stringResource(R.string.settings_floating_size), style = MaterialTheme.typography.bodyLarge)
                    Slider(
                        value = sizeSp,
                        onValueChange = { sizeSp = it },
                        onValueChangeFinished = { vm.store.floatingLyricsTextSizeSp = clampFloatingTextSizeSp(sizeSp) },
                        valueRange = FLOATING_LYRICS_MIN_TEXT_SP..FLOATING_LYRICS_MAX_TEXT_SP,
                        modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                    )
                    TokiText(
                        "${sizeSp.toInt()}sp",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TokiText(
                    stringResource(R.string.settings_floating_position_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                // 预览画布：灰阶渐变（白/黑字都看得清），歌词行按位置
                // 比例摆放；在画布上拖动即改上下/左右位置并落盘——
                // 横向与真实窗口同几何：文字以画布中心为原点，按
                // 比例 × 画布宽 / 2 偏移。
                BoxWithConstraints(
                    Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Brush.verticalGradient(listOf(Color(0xFF4A4A4E), Color(0xFF9A9AA0))))
                        .pointerInput(Unit) {
                            detectDragGestures { change, _ ->
                                change.consume()
                                val f = clampFloatingTopFraction(change.position.y / size.height)
                                topFraction = f
                                vm.store.floatingLyricsTopFraction = f
                                val hf = clampFloatingHorizontalFraction((change.position.x / size.width) * 2f - 1f)
                                horizontalFraction = hf
                                vm.store.floatingLyricsHorizontalFraction = hf
                            }
                        },
                    contentAlignment = Alignment.TopCenter,
                ) {
                    TokiText(
                        stringResource(R.string.settings_floating_preview),
                        Modifier.offset(x = maxWidth / 2 * horizontalFraction, y = 140.dp * topFraction),
                        color = if (black) Color.Black else Color.White,
                        fontSize = sizeSp.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
fun LoginDialog(vm: AppViewModel, onDismiss: () -> Unit) {
    val qr by vm.qrState.collectAsState(); val img by vm.qrImage.collectAsState(); val qrError by vm.qrError.collectAsState()
    LaunchedEffect(Unit) { vm.startQrLogin() }
    // 0.1.13 第 4 项：登录成功自动关闭并 toast（之前只显示“登录成功”不动）。
    val context = LocalContext.current
    LaunchedEffect(qr?.code) {
        if (qr?.code == 803) {
            Toast.makeText(context, context.getString(R.string.settings_login_success), Toast.LENGTH_SHORT).show()
            onDismiss()
        }
    }
    // Closing the dialog cancels the poll; reopening starts a fresh one.
    // 0.1.21：迁统一弹窗 TokiDialog（单按钮弹窗同视觉语言）。
    TokiDialog(
        icon = Icons.Rounded.QrCode2,
        title = stringResource(R.string.settings_qr_login_netease),
        onDismiss = { vm.cancelQrLogin(); onDismiss() },
        dismissText = stringResource(R.string.settings_close),
    ) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            val bitmap = remember(img) { runCatching { val raw = img.substringAfter("base64,", img); if (raw.isBlank()) null else Base64.decode(raw, Base64.DEFAULT).let { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() } }.getOrNull() }
            if (bitmap != null) androidx.compose.foundation.Image(bitmap, stringResource(R.string.settings_qr_code), Modifier.size(200.dp)) else TokiText(stringResource(R.string.settings_qr_generating))
            if (qrError != null) {
                TokiText(qrError!!, Modifier.padding(top = 12.dp), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                FilledTonalButton(onClick = { vm.startQrLogin() }, Modifier.height(56.dp).padding(top = 12.dp)) { TokiText(stringResource(R.string.settings_qr_regenerate)) }
            } else {
                TokiText(when (qr?.code) { 801 -> stringResource(R.string.settings_qr_waiting); 802 -> stringResource(R.string.settings_qr_scanned); 803 -> stringResource(R.string.settings_login_success); 800 -> stringResource(R.string.settings_qr_expired_regenerating); else -> stringResource(R.string.settings_qr_use_app) }, Modifier.padding(top = 12.dp))
            }
        }
    }
}

/**
 * 源 logo 行（第六轮第 19 项）：28dp surface 底卡；左侧源专属图标圆底
 * （0.1.13 第 1 / 2 项的 mingcute 矢量，品牌色 tint），中间源名 + 账号
 * （未登录显示“未登录”），右侧开关 + 登录/退出按钮；未登录时开关置灰不可点。
 */
@Composable
private fun SourceRow(
    name: String,
    iconRes: Int,
    iconTint: Color,
    accountText: String?,
    loggedIn: Boolean,
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
    onLogout: () -> Unit,
    onLogin: () -> Unit,
    // 0.1.15 第 21 项：源行同组分段圆角（NeteaseMusic 首项、QQMusic 中项、YouTubeMusic 末项）。
    position: SegmentPosition = SegmentPosition.Single,
    // 本轮（0124）第 19 项：无账号的源（YouTubeMusic）为 false——不显示
    // 登录/退出，开关恒可用，账号行文案由调用方给（如「无需登录」）。
    requiresLogin: Boolean = true,
) {
    // 本轮（0128）第 17 条：整行可点切换（卡片层 onClick，按压指示
    // 覆盖整卡；与 Switch 同门控——需登录且未登录时不响应；行内
    // 退出/登录按钮各自消费点按，不受影响）。
    Card(
        onClick = { if (!requiresLogin || loggedIn) onToggle(!enabled) },
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        shape = segmentedCorners(position, 28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 24.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(40.dp).clip(CircleShape).background(iconTint.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(iconRes), contentDescription = null, tint = iconTint, modifier = Modifier.size(24.dp))
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                TokiText(name, style = MaterialTheme.typography.titleMedium)
                TokiText(
                    accountText ?: stringResource(R.string.settings_not_logged_in),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            if (loggedIn && requiresLogin) {
                // 0.1.21：退出改图标钮（登出语义图标，无障碍标签保留
                // 「退出登录」），并与开关左右对调——退出在左、开关在
                // 最右。退出仍走 SourceConfirmDialog 二次确认。
                IconButton(onClick = onLogout) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = stringResource(R.string.settings_logout), tint = TokiLogoutRed)
                }
            }
            Switch(checked = enabled, onCheckedChange = onToggle, enabled = !requiresLogin || loggedIn)
            if (!loggedIn && requiresLogin) {
                TextButton(onClick = onLogin) { TokiText(stringResource(R.string.settings_login)) }
            }
        }
    }
}

/** 第六轮第 19 项：源开关 / 退出登录的二次确认弹窗（AlertDialog）。 */
@Composable
private fun SourceConfirmDialog(confirm: SourceConfirm, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    // 0.1.13 第 18 项：源名改名（网易云音乐 → NeteaseMusic、
    // QQ音乐 → QQMusic）。
    val sourceName = when (val s = when (confirm) {
        is SourceConfirm.Toggle -> confirm.source
        is SourceConfirm.Logout -> confirm.source
    }) {
        MusicSource.NETEASE -> "NeteaseMusic"
        MusicSource.QQ -> "QQMusic"
        MusicSource.YOUTUBEMUSIC -> "YouTubeMusic"
        MusicSource.LOCAL -> "Device"
    }
    val (title, text, isLogout) = when (confirm) {
        is SourceConfirm.Toggle -> if (confirm.enable) {
            Triple(stringResource(R.string.settings_enable_source_title, sourceName), stringResource(R.string.settings_enable_source_desc, sourceName), false)
        } else {
            Triple(stringResource(R.string.settings_disable_source_title, sourceName), stringResource(R.string.settings_disable_source_desc), false)
        }
        is SourceConfirm.Logout -> Triple(
            stringResource(R.string.settings_logout_source_title, sourceName),
            stringResource(R.string.settings_logout_source_desc),
            true,
        )
    }
    // 0.1.21：迁统一弹窗 TokiDialog（退出确认的确认钮走危险色）。
    TokiDialog(
        icon = if (isLogout) Icons.AutoMirrored.Rounded.Logout else Icons.Rounded.SwapHoriz,
        title = title,
        onDismiss = onDismiss,
        confirmText = stringResource(R.string.common_confirm),
        onConfirm = onConfirm,
        confirmDestructive = isLogout,
    ) {
        TokiText(text, style = MaterialTheme.typography.bodyMedium)
    }
}

/** 0.1.12：手机号短信登录弹窗——手机号 + 发送验证码 + 验证码输入；
 * CAPTCHA 事件时弹 WebView 打开 securityURL 做人机验证，验证完返回重新发送。 */
@Composable
private fun QqSmsLoginDialog(vm: AppViewModel, onDismiss: () -> Unit) {
    val phone by vm.qqSmsPhone.collectAsState()
    val code by vm.qqSmsCode.collectAsState()
    val sent by vm.qqSmsSent.collectAsState()
    val countdown by vm.qqSmsCountdown.collectAsState()
    val smsError by vm.qqSmsError.collectAsState()
    val captchaUrl by vm.qqSmsCaptchaUrl.collectAsState()
    val smsSuccess by vm.qqSmsSuccess.collectAsState()
    // 0.1.13 第 4 项：登录成功自动关闭并 toast（之前没有成功态）。
    // 先 cancelQqSmsLogin 再关闭：只清短信弹窗状态（不碰登录凭证），
    // 避免重开弹窗时残留的 success 立即又触发一次关闭。
    val context = LocalContext.current
    LaunchedEffect(smsSuccess) {
        if (smsSuccess) {
            Toast.makeText(context, context.getString(R.string.settings_qq_login_success), Toast.LENGTH_SHORT).show()
            vm.cancelQqSmsLogin()
            onDismiss()
        }
    }
    // 0.1.21：迁统一弹窗 TokiDialog（带输入的弹窗同视觉语言；原
    // 「返回」与「关闭」在唯一调用点行为等价，合并为「关闭」）。
    TokiDialog(
        icon = Icons.Rounded.Sms,
        title = stringResource(R.string.settings_qq_sms_login),
        onDismiss = { vm.cancelQqSmsLogin(); onDismiss() },
        dismissText = stringResource(R.string.settings_close),
        confirmText = stringResource(R.string.settings_login),
        onConfirm = { vm.verifyQqSmsCode() },
        confirmEnabled = sent && code.isNotBlank(),
    ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = phone,
                    onValueChange = { vm.qqSmsPhone.value = it.filter { c -> c.isDigit() }.take(11) },
                    label = { TokiText(stringResource(R.string.settings_phone)) },
                    placeholder = { TokiText(stringResource(R.string.settings_phone_hint)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = code,
                        onValueChange = { vm.qqSmsCode.value = it.filter { c -> c.isDigit() }.take(6) },
                        label = { TokiText(stringResource(R.string.settings_sms_code)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        enabled = sent,
                        modifier = Modifier.weight(1f),
                    )
                    FilledTonalButton(
                        onClick = { vm.sendQqSmsCode() },
                        enabled = countdown == 0,
                        modifier = Modifier.height(56.dp),
                    ) { TokiText(if (countdown > 0) stringResource(R.string.settings_sms_resend_after, countdown) else if (sent) stringResource(R.string.settings_sms_resend) else stringResource(R.string.settings_sms_send)) }
                }
                TokiText(stringResource(R.string.settings_sms_phone_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (smsError != null) TokiText(smsError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            }
    }
    if (captchaUrl != null) CaptchaWebViewDialog(captchaUrl!!, onDismiss = { vm.qqSmsCaptchaUrl.value = null })
}

/** 人机验证页（L-1124 send_authcode 的 CAPTCHA 事件带 securityURL）：
 * 应用内 WebView 打开，验证完点关闭，返回重新发送验证码。 */
@Composable
private fun CaptchaWebViewDialog(url: String, onDismiss: () -> Unit) {
    // 0.1.21：迁统一弹窗 TokiDialog。
    TokiDialog(
        icon = Icons.Rounded.Security,
        title = stringResource(R.string.settings_captcha),
        onDismiss = onDismiss,
        dismissText = stringResource(R.string.settings_close),
    ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                TokiText(stringResource(R.string.settings_captcha_hint), style = MaterialTheme.typography.bodyMedium)
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            settings.javaScriptEnabled = true
                            webViewClient = WebViewClient()
                            loadUrl(url)
                        }
                    },
                    // 大排查 S12：弹窗关闭时销毁 WebView——之前不销毁，
                    // 反复打开人机验证会泄漏 WebView（进程内持渲染器）。
                    onRelease = { it.destroy() },
                    modifier = Modifier.fillMaxWidth().height(420.dp),
                )
            }
    }
}
