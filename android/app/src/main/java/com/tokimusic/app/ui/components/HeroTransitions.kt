@file:OptIn(ExperimentalSharedTransitionApi::class)

package com.tokimusic.app.ui.components

import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect

/**
 * 本轮（0144）：网易云录屏三段核心转场的实测动画规格（单一出处）。
 *
 * 参数全部来自对用户录屏（56.4s / 1080×2340）的逐帧包围盒测量
 * （亮度阈值 + 连通域量 MOM 封面 bbox，30fps 密集抽帧 + 贝塞尔拟合，
 * 帧时间点与拟合残差见 ~/workspace/work/tokimusic-0144/NOTES.md）：
 *
 * - T1 打开（MiniPlayer → 播放器）：封面宽 50→316px 的进度曲线拟合
 *   CubicBezier(0.22, 1, 0.36, 1)、时长 560ms（RMSE 0.004）→ 取
 *   [PLAYER_ENTER_MS] = 550。
 * - T1 关闭（播放器 → MiniPlayer）：同一封面反向，拟合
 *   CubicBezier(0.25, 0.1, 0.25, 1)、310ms（RMSE 0.010）→ 取
 *   [PLAYER_EXIT_MS] = 300。打开/关闭时长不对称是实测如此，不是笔误。
 * - T2 变形（播放器大封面 ↔ 标题行迷你封面）：拟合同为 CSS ease
 *   贝塞尔、340ms（RMSE 0.008）→ 取 [COVER_MORPH_MS] = 350。
 * - T3 打开（首页歌单卡 → 详情页）：整页卡片式扩张，英雄封面宽
 *   136→360px，运动区间约 2.21→2.65s → 取 [PLAYLIST_ENTER_MS] = 450，
 *   曲线族与 T1 打开同族（easeOutQuint 形）；关闭约 54.55→54.85s →
 *   [PLAYLIST_EXIT_MS] = 300、曲线与其它关闭同族。
 *
 * 打开/关闭用不同的时长与曲线：共享元素的 [BoundsTransform] 按
 * 目标比起点大/小分流（[openingSpec]），两侧共用一个 transform 实例。
 */
object HeroMotion {
    /** MiniPlayer 封面 ↔ 播放器大封面的共享元素键（同一歌曲封面）。 */
    const val NOW_PLAYING_COVER_KEY = "npCover"

    /** 首页歌单卡 ↔ 歌单详情页的共享边界键（按歌单 id 一张卡一个键）。 */
    fun playlistCoverKey(playlistId: Long): String = "playlistCover:$playlistId"

    /** 打开族曲线（T1/T3 打开）：easeOutQuint 形，冲得快、尾段缓落。 */
    val EnterEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

    /** 关闭/变形族曲线（T1 关闭、T2 变形、T3 关闭）：CSS ease 形，近对称。 */
    val DismissEasing = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f)

    const val PLAYER_ENTER_MS = 550
    const val PLAYER_EXIT_MS = 300
    const val COVER_MORPH_MS = 350
    const val PLAYLIST_ENTER_MS = 450
    const val PLAYLIST_EXIT_MS = 300

    /** 目标比起点大 = 打开方向（BoundsTransform 分流判据，纯函数）。 */
    fun isOpening(initial: Rect, target: Rect): Boolean = target.width > initial.width

    /**
     * 按方向选规格（纯函数，单测锁定）：打开用 [enterMs] + [EnterEasing]，
     * 关闭用 [exitMs] + [DismissEasing]。
     */
    fun openingSpec(initial: Rect, target: Rect, enterMs: Int, exitMs: Int) =
        if (isOpening(initial, target)) {
            tween<Rect>(enterMs, easing = EnterEasing)
        } else {
            tween<Rect>(exitMs, easing = DismissEasing)
        }

    /** T1：MiniPlayer 封面 ↔ 播放器大封面（550ms 打开 / 300ms 关闭）。 */
    val PlayerCoverBounds = BoundsTransform { initial, target ->
        openingSpec(initial, target, PLAYER_ENTER_MS, PLAYER_EXIT_MS)
    }

    /** T3：首页歌单卡 ↔ 歌单详情页整页边界（450ms 打开 / 300ms 关闭）。 */
    val PlaylistBounds = BoundsTransform { initial, target ->
        openingSpec(initial, target, PLAYLIST_ENTER_MS, PLAYLIST_EXIT_MS)
    }
}

/** 矩形线性插值（T2 自研飞行覆盖层用，纯函数，单测锁定）。 */
fun lerpRect(a: Rect, b: Rect, fraction: Float): Rect = Rect(
    left = a.left + (b.left - a.left) * fraction,
    top = a.top + (b.top - a.top) * fraction,
    right = a.right + (b.right - a.right) * fraction,
    bottom = a.bottom + (b.bottom - a.bottom) * fraction,
)

/** 把以窗口/根坐标量到的矩形平移到以 [origin] 为原点的局部坐标（纯函数）。 */
fun Rect.relativeTo(origin: Offset): Rect =
    Rect(left - origin.x, top - origin.y, right - origin.x, bottom - origin.y)
