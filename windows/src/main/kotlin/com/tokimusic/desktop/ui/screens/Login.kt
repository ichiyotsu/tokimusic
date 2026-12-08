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
import androidx.compose.material3.FilledTonalButton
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
import com.google.zxing.qrcode.QRCodeWriter
import com.tokimusic.desktop.AppState
import com.tokimusic.desktop.data.api.ApiException
import com.tokimusic.desktop.data.api.QrLoginPolicy
import com.tokimusic.desktop.data.api.apiErrorText
import com.tokimusic.desktop.ui.components.TokiDialog
import com.tokimusic.desktop.ui.components.TokiText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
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
                            state.onLoggedIn()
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
            if (url != null) {
                Box(Modifier.size(200.dp).background(Color.White), contentAlignment = Alignment.Center) {
                    QrCodeImage(url, Modifier.size(200.dp))
                }
            } else {
                TokiText("正在生成二维码…")
            }
            if (qrError != null) {
                TokiText(qrError!!, Modifier.padding(top = 12.dp), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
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
private fun QrCodeImage(content: String, modifier: Modifier) {
    val matrix = remember(content) {
        QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, 0, 0)
    }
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
