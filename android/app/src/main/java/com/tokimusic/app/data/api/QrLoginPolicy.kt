package com.tokimusic.app.data.api

import java.io.IOException

/**
 * 本轮（0132）第 2 条：二维码登录轮询的容错策略（纯函数，可单测）。
 *
 * 背景：二维码寿命约 5 分钟、2 秒轮询一次（约 150 次）。旧实现任何
 * 一次 qrCheck 抛异常就把整个登录判死并显示「连不上网易云」——用户
 * 扫码确认恰好在轮询跑得最久、App 可能刚被切到后台的时刻，一次
 * 网络抖动就误杀，且文案把「轮询失败」说成「连不上」，误导排查。
 *
 * 策略：瞬时失败（网络不可达 / 限流 / HTTP 状态 / 解析异常 / 原始
 * IOException）只计数不判死，下一轮继续；连续失败达到
 * [MAX_CONSECUTIVE_POLL_FAILURES] 次才把错误抛给 UI。登录态类错误
 * （NotLoggedIn 等）不是抖动，立即上抛。任何一次成功轮询清零计数。
 */
object QrLoginPolicy {
    const val MAX_CONSECUTIVE_POLL_FAILURES = 5

    /** 连续失败数未达上限时继续轮询。 */
    fun shouldContinuePolling(consecutiveFailures: Int): Boolean =
        consecutiveFailures < MAX_CONSECUTIVE_POLL_FAILURES

    /** 该异常是否为可重试的瞬时失败。 */
    fun isTransientPollFailure(e: Throwable): Boolean = when (e) {
        is ApiException -> e.kind == ApiErrorKind.Unreachable ||
            e.kind == ApiErrorKind.RateLimited ||
            e.kind == ApiErrorKind.HttpStatus ||
            e.kind == ApiErrorKind.Unknown
        is IOException -> true
        else -> false
    }
}
