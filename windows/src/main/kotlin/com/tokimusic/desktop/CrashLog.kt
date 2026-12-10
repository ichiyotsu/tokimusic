package com.tokimusic.desktop

import java.io.File
import java.time.LocalDateTime

/**
 * 崩溃/异常落盘（0142 起，0148 抽成共用件）：打包版是无控制台 GUI
 * 进程，任何未捕获失败在用户机器上都是无声死亡。把堆栈追加写入
 * ~/.tokimusic-desktop/startup-error.log（与设置/各 store 同一数据
 * 目录），用户回传这一个文件即可定位。写入本身失败绝不二次抛。
 */
object CrashLog {
    fun record(tag: String, t: Throwable) {
        runCatching {
            val f = File(
                System.getProperty("user.home"),
                ".tokimusic-desktop/startup-error.log",
            )
            f.parentFile?.mkdirs()
            f.appendText("---- ${LocalDateTime.now()} [$tag] ----\n" + t.stackTraceToString() + "\n")
        }
    }
}
