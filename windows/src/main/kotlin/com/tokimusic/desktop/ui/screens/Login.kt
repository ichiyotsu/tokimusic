package com.tokimusic.desktop.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import com.tokimusic.desktop.AppState
import com.tokimusic.desktop.Page
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * QR login (same flow as Android): qrKey -> the login URL the QR encodes -> poll
 * qrCheck. Codes: 800 expired, 801 waiting for scan, 802 scanned/confirm on phone,
 * 803 success. The QR is rendered from the URL with ZXing, as on Android.
 */
@Composable
fun LoginScreen(state: AppState) {
    var loginUrl by remember { mutableStateOf<String?>(null) }
    var status by remember { mutableStateOf("正在生成二维码…") }
    var generation by remember { mutableStateOf(0) }

    LaunchedEffect(generation) {
        status = "正在生成二维码…"
        loginUrl = null
        val key = withContext(Dispatchers.IO) {
            runCatching { state.client.qrKey() }.getOrNull()
        }
        if (key == null) {
            status = "二维码生成失败：连不上网易云，请检查网络后重试"
            return@LaunchedEffect
        }
        loginUrl = withContext(Dispatchers.IO) { state.client.qrCreate(key) }
        status = "请使用网易云音乐 App 扫码登录"
        while (true) {
            delay(2500)
            val check = withContext(Dispatchers.IO) {
                runCatching { state.client.qrCheck(key) }.getOrNull()
            } ?: continue
            when (check.code) {
                800 -> {
                    status = "二维码已过期，正在重新生成…"
                    generation++
                    return@LaunchedEffect
                }
                801 -> status = "请使用网易云音乐 App 扫码登录"
                802 -> status = "已扫码，请在手机上确认登录"
                803 -> {
                    status = "登录成功"
                    state.onLoggedIn()
                    return@LaunchedEffect
                }
            }
        }
    }

    Column(Modifier.fillMaxSize().padding(TokiSpacePadding)) {
        IconButton(onClick = { state.page = Page.Mine }) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
        }
        Column(
            Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                Modifier.size(264.dp).clip(RoundedCornerShape(16.dp)).background(Color.White),
                contentAlignment = Alignment.Center,
            ) {
                loginUrl?.let { QrCodeImage(it, Modifier.size(232.dp)) }
            }
            Spacer(Modifier.height(24.dp))
            Text(status, style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = { generation++ }) { Text("重新生成") }
        }
    }
}

private val TokiSpacePadding = 24.dp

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
