package com.tokimusic.desktop.player

import kotlin.random.Random

/**
 * Play-mode model + the pure decision functions, ported verbatim from
 * Android's player/PlayerController.kt (0141 player batch). Android drives
 * Media3 with these; the desktop engine keeps its backends untouched and
 * consults [nextIndexForMode] through AppState / the engine's next-index
 * hook, so manual next and natural-end advance share one semantics.
 */

/** 详情页大播放钮的三态（0.1.21）：与本页无关的队列 = Play；队列正是本页且在播 = Pause；队列正是本页但已暂停 = Resume。 */
enum class DetailPlayButtonState { Play, Pause, Resume }

/**
 * 详情页大播放钮状态判定（纯函数）：队列来源键与本页键相等且队列非空时
 * 才跟随播放态，其余一律 Play。
 */
fun detailPlayButtonState(queueSourceKey: String?, pageSourceKey: String, isPlaying: Boolean, queueEmpty: Boolean): DetailPlayButtonState {
    if (queueEmpty || queueSourceKey == null || queueSourceKey != pageSourceKey) return DetailPlayButtonState.Play
    return if (isPlaying) DetailPlayButtonState.Pause else DetailPlayButtonState.Resume
}

/** 队列行状态（纯函数）：已播放 / 当前 / 未播放。倒序（reverse=true）时播放顺序反向，已播放的是当前行之后的行。 */
enum class QueueRowState { Played, Current, Upcoming }

fun queueRowState(currentIndex: Int, rowIndex: Int, reverse: Boolean = false): QueueRowState {
    if (reverse) return when {
        rowIndex > currentIndex -> QueueRowState.Played
        rowIndex == currentIndex -> QueueRowState.Current
        else -> QueueRowState.Upcoming
    }
    return when {
        rowIndex < currentIndex -> QueueRowState.Played
        rowIndex == currentIndex -> QueueRowState.Current
        else -> QueueRowState.Upcoming
    }
}

/**
 * 播放模式（0.1.12；0135：队列顶栏三段 = 顺序 / 随机 / 循环（RepeatOne）；
 * Reverse 与 RepeatAll 保留枚举，但不再有顶栏入口）。
 */
enum class PlayMode { Sequential, Shuffle, Reverse, RepeatAll, RepeatOne }

/** 队列顶栏 pill 的点按：点未激活的切到它，点已激活的回顺序播放。纯函数。 */
fun nextModeAfterTap(current: PlayMode, tapped: PlayMode): PlayMode =
    if (current == tapped) PlayMode.Sequential else tapped

/**
 * 队列顶部分段单选的选中段（0124 第 5 项；0135 改三段语义，纯函数）：
 * 0 = 顺序、1 = 随机、2 = 循环（RepeatOne）。RepeatAll 与 Reverse 已无
 * 顶栏入口，归到「顺序」段——任何模式下恰有一段选中。
 */
fun queueModeSegment(mode: PlayMode): Int = when (mode) {
    PlayMode.Shuffle -> 1
    PlayMode.RepeatOne -> 2
    PlayMode.Sequential, PlayMode.RepeatAll, PlayMode.Reverse -> 0
}

/**
 * 歌单页单按钮位的点按（0.1.14 第 7 项）：顺序 / 随机二选一切换——当前
 * 是随机时回顺序，其余都切到随机；按钮只切模式，不开始播放。纯函数。
 */
fun nextModeAfterSingleButtonTap(current: PlayMode): PlayMode =
    if (current == PlayMode.Shuffle) PlayMode.Sequential else PlayMode.Shuffle

/** Shuffle 下一次要跳到的下标：队列里除当前曲外随机一首；只有一首（或为空）时返回 null。纯函数。 */
fun nextShuffleIndex(queueSize: Int, currentIndex: Int, random: Random = Random): Int? {
    if (queueSize <= 1) return null
    var next = random.nextInt(queueSize)
    while (next == currentIndex) next = random.nextInt(queueSize)
    return next
}

/** 倒序下一次要跳到的下标：当前曲的前一首；已到队首返回 null。纯函数。 */
fun nextReverseIndex(queueSize: Int, currentIndex: Int): Int? =
    if (currentIndex > 0) currentIndex - 1 else null

/** 倒序时“上一首”要跳到的下标：当前曲的后一首；已到队尾返回 null。纯函数。 */
fun prevReverseIndex(queueSize: Int, currentIndex: Int): Int? =
    if (currentIndex in 0 until queueSize - 1) currentIndex + 1 else null

/** 随机播放的起始下标：队列内随机一首；空队列返回 0。纯函数。 */
fun shuffleStartIndex(queueSize: Int, random: Random = Random): Int =
    if (queueSize <= 0) 0 else random.nextInt(queueSize)

/**
 * 「下一首」决策（0135，纯函数）：从 [currentIndex] 出发、按 [mode] 应该
 * 跳到哪一首；null = 不动（停在当前曲）。手动 next() 与自然播完的自动
 * 推进共用同一份语义。
 *
 * - Sequential：下一首；到队尾 null。
 * - Shuffle：除当前曲外随机一首（[nextShuffleIndex]）；只有一首时 null。
 * - Reverse：前一首；到队首 null。
 * - RepeatAll：下一首，队尾回绕到 0；只有一首时回绕到自己（重播）。
 * - RepeatOne（循环）：永远是当前曲自己——播完重播、手动 next 也重播。
 * 空队列 / 下标越界一律 null。
 */
fun nextIndexForMode(
    mode: PlayMode,
    queueSize: Int,
    currentIndex: Int,
    random: Random = Random,
): Int? {
    if (queueSize <= 0 || currentIndex !in 0 until queueSize) return null
    return when (mode) {
        PlayMode.Sequential -> if (currentIndex + 1 < queueSize) currentIndex + 1 else null
        PlayMode.Shuffle -> nextShuffleIndex(queueSize, currentIndex, random)
        PlayMode.Reverse -> nextReverseIndex(queueSize, currentIndex)
        PlayMode.RepeatAll -> (currentIndex + 1) % queueSize
        PlayMode.RepeatOne -> currentIndex
    }
}
