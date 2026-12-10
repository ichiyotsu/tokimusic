package com.tokimusic.desktop.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeWriter
import com.tokimusic.desktop.AppState
import com.tokimusic.desktop.CrashLog
import com.tokimusic.desktop.data.api.ApiException
import com.tokimusic.desktop.data.api.QrLoginPolicy
import com.tokimusic.desktop.data.api.apiErrorText
import com.tokimusic.desktop.ui.components.TokiDialog
import com.tokimusic.desktop.ui.components.TokiText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 扫码登录弹窗（Android ui/settings/SettingsScreen.kt 的 LoginDialog
 * 逐值移植，0141 节点 4 收尾——替代 0138 起的整页登录）：统一弹窗
 * TokiDialog（QrCode2 图标、标题「扫码登录 NeteaseMusic」、单按钮
 * 「关闭」）+ 200dp 二维码 + 状态文案。关闭弹窗即取消轮询，重开重新
 * 开始。登录状态机照 Android AppViewModel.startQrLogin：二维码过期
 * （800）自动换新 key、最多 3 轮，3 轮都过期才报错；轮询瞬时失败按
 * QrLoginPolicy 容错（连续 5 次才判死）；成功（803）刷新会话并自动
 * 关闭（Android 的「登录成功」Toast 桌面以关弹窗 + 我的页即时刷新
 * 替代，见 0141 差异清单）。二维码图：Android 是服务端 base64 图，
 * 桌面 qrCreate 返回登录 URL、由 ZXing 自绘（既有链路不变）。
 *
 * 0148 防击穿：整条登录链（建码 / 轮询 / 成功回调 / 二维码编码）任何
 * 异常都不得逃出本弹窗——Exception 落弹窗内错误文案，Error 级别先记
 * CrashLog 再降级为同一文案；ZXing 编码在 remember 里 runCatching，
 * 失败走「二维码渲染失败」而不是在组合期抛出（组合期异常无处接、
 * 会直接击穿进程，这正是本轮闪退的教训面之一）。
 */
@Composable
fun LoginDialog(state: AppState, onDismiss: () -> Unit) {
    var loginUrl by remember { mutableStateOf<String?>(null) }
    var qrCode by remember { mutableStateOf<Int?>(null) }
    var qrError by remember { mutableStateOf<String?>(null) }
    var generation by remember { mutableStateOf(0) }

    LaunchedEffect(generation) {
        loginUrl = null
        qrCode = null
        qrError = null
        try {
            withContext(Dispatchers.IO) {
                // A QR code lives ~5 minutes; on expiry (800) fetch a
                // fresh key instead of leaving the dialog stuck.
                var attempts = 0
                var expiredOut = false
                while (attempts < 3) {
                    attempts++
                    expiredOut = false
                    val key = state.client.qrKey()
                    loginUrl = state.client.qrCreate(key)
                    var consecutiveFailures = 0
                    while (true) {
                        val check = try {
                            state.client.qrCheck(key)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            if (!QrLoginPolicy.isTransientPollFailure(e)) throw e
                            consecutiveFailures++
                            if (!QrLoginPolicy.shouldContinuePolling(consecutiveFailures)) throw e
                            delay(2000)
                            continue
                        }
                        consecutiveFailures = 0
                        qrCode = check.code
                        if (check.code == 803) {
                            // 登录成功回调不得击穿：它内部再起协程刷新
                            // 会话，同步段的任何失败只记日志，弹窗照常
                            // 关闭（会话已落盘，下次冷启仍是登录态）。
                            runCatching { state.onLoggedIn() }
                                .onFailure { CrashLog.record("onLoggedIn", it) }
                            onDismiss()
                            return@withContext
                        }
                        if (check.code == 800) {
                            expiredOut = true
                            break
                        }
                        delay(2000)
                    }
                }
                if (expiredOut) qrError = "二维码已过期，请重新生成"
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            qrError = if (e is ApiException) apiErrorText(e) else "二维码生成失败，请检查网络后重试"
        } catch (t: Throwable) {
            // Error 级别（原生库加载失败等）：记日志 + 同一降级文案，
            // 绝不让登录链把整个进程带走。
            CrashLog.record("qrLogin", t)
            qrError = "二维码生成失败，请检查网络后重试"
        }
    }

    TokiDialog(
        icon = Icons.Rounded.QrCode2,
        title = "扫码登录 NeteaseMusic",
        onDismiss = onDismiss,
        dismissText = "关闭",
    ) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            val url = loginUrl
            // ZXing 编码在 remember 内 runCatching：编码失败是数据问题，
            // 不是组合期异常（0148 防击穿，见类头注）。
            val qrMatrix = remember(url) {
                url?.let {
                    runCatching { QRCodeWriter().encode(it, BarcodeFormat.QR_CODE, 0, 0) }
                        .onFailure { t -> CrashLog.record("qrEncode", t) }
                        .getOrNull()
                }
            }
            val shownError = qrError
                ?: if (url != null && qrMatrix == null) "二维码渲染失败，请重新生成" else null
            if (url != null && qrMatrix != null) {
                Box(Modifier.size(200.dp).background(Color.White), contentAlignment = Alignment.Center) {
                    QrCodeImage(qrMatrix, Modifier.size(200.dp))
                }
            } else if (shownError == null) {
                TokiText("正在生成二维码…")
            }
            if (shownError != null) {
                TokiText(shownError, Modifier.padding(top = 12.dp), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                FilledTonalButton(onClick = { generation++ }, Modifier.height(56.dp).padding(top = 12.dp)) {
                    TokiText("重新生成")
                }
            } else {
                TokiText(
                    when (qrCode) {
                        801 -> "等待扫码"
                        802 -> "已扫码，请在手机上确认"
                        803 -> "登录成功"
                        800 -> "二维码已过期，正在重新生成…"
                        else -> "使用 NeteaseMusic App 扫码"
                    },
                    Modifier.padding(top = 12.dp),
                )
            }
        }
    }
}

@Composable
private fun QrCodeImage(matrix: BitMatrix, modifier: Modifier) {
    Canvas(modifier.background(Color.White)) {
        val moduleW = size.width / matrix.width
        val moduleH = size.height / matrix.height
        for (x in 0 until matrix.width) {
            for (y in 0 until matrix.height) {
                if (matrix[x, y]) {
                    drawRect(
                        color = Color.Black,
                        topLeft = Offset(x * moduleW, y * moduleH),
                        size = Size(moduleW + 0.5f, moduleH + 0.5f),
                    )
                }
            }
        }
    }
}

/**
 * QQ 音乐短信登录对话框（0148 任务 3 ⑥）：手机号 → 发送验证码
 * （SendPhoneAuthCode）→ 输入验证码换凭证（Login）。QQ 自 0.1.18
 * 起只支持短信登录（与 Android 同口径）；需要人机验证时服务端给
 * securityURL——桌面没有内嵌 WebView，把地址如实展示让用户在浏览器
 * 里完成验证后重发，不假装能内嵌。全部调用在 IO 线程，异常落
 * CrashLog 并降级为对话框内错误文本（0148 防击穿口径）。
 */
@Composable
fun QqLoginDialog(state: AppState, onDismiss: () -> Unit) {
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var phone by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var codeSent by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    TokiDialog(
        icon = Icons.Rounded.Sms,
        title = "短信登录 QQMusic",
        onDismiss = onDismiss,
        dismissText = "关闭",
    ) {
        Column(
            Modifier.fillMaxWidth(),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it.filter { c -> c.isDigit() }.take(11) },
                label = { TokiText("手机号") },
                singleLine = true,
                enabled = !busy,
                modifier = Modifier.fillMaxWidth(),
            )
            if (codeSent) {
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it.filter { c -> c.isDigit() }.take(6) },
                    label = { TokiText("验证码") },
                    singleLine = true,
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            notice?.let {
                TokiText(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            error?.let {
                TokiText(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
            androidx.compose.foundation.layout.Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp, Alignment.End),
            ) {
                FilledTonalButton(
                    enabled = !busy && com.tokimusic.desktop.data.api.isValidCnPhone(phone),
                    onClick = {
                        busy = true
                        error = null
                        notice = null
                        scope.launch {
                            try {
                                val result = withContext(Dispatchers.IO) { state.qqClient.sendPhoneAuthCode(phone) }
                                when (result) {
                                    com.tokimusic.desktop.data.api.QqPhoneAuthResult.Sent -> {
                                        codeSent = true
                                        notice = "验证码已发送"
                                    }
                                    is com.tokimusic.desktop.data.api.QqPhoneAuthResult.Captcha -> {
                                        notice = "需要先完成人机验证：在浏览器打开 ${result.securityUrl} 完成验证后，再点一次发送验证码"
                                    }
                                    com.tokimusic.desktop.data.api.QqPhoneAuthResult.Frequency ->
                                        error = "发送过于频繁，请稍后再试"
                                }
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Throwable) {
                                CrashLog.record("qq-send-code", e)
                                error = if (e is ApiException) e.message ?: "发送失败" else "发送失败：${e.message ?: "网络错误"}"
                            } finally {
                                busy = false
                            }
                        }
                    },
                ) { TokiText(if (codeSent) "重新发送" else "发送验证码") }
                if (codeSent) {
                    androidx.compose.material3.Button(
                        enabled = !busy && code.length >= 4,
                        onClick = {
                            busy = true
                            error = null
                            scope.launch {
                                try {
                                    withContext(Dispatchers.IO) { state.qqClient.phoneAuthorize(phone, code) }
                                    state.refreshQqSession()
                                    onDismiss()
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: Throwable) {
                                    CrashLog.record("qq-phone-login", e)
                                    error = if (e is ApiException) e.message ?: "登录失败" else "登录失败：${e.message ?: "网络错误"}"
                                } finally {
                                    busy = false
                                }
                            }
                        },
                    ) { TokiText("登录") }
                }
            }
        }
    }
}
