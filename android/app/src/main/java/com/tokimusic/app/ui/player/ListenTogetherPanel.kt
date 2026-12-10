package com.tokimusic.app.ui.player

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.tokimusic.app.R
import com.tokimusic.app.data.api.buildLtShareLink
import com.tokimusic.app.data.api.parseLtInvite
import com.tokimusic.app.data.model.MusicSource
import com.tokimusic.app.ui.AppViewModel
import com.tokimusic.app.ui.components.TokiSheetContainer
import com.tokimusic.app.ui.components.TokiText

/**
 * 一起听面板（本轮 0146）：播放器底栏原「声音」钮的替换入口打开。
 * 未在房：创建房间（成功后转在房视图，含邀请链接与系统分享）+
 * 输入房间码/邀请链接加入；在房：角色、房间码、成员、当前同步歌曲
 * （访客）、分享/复制、退出（访客）/结束（房主）。
 * 未登录网易云时创建/加入由控制器提示先登录，面板照常打开。
 */
@Composable
fun ListenTogetherPanel(vm: AppViewModel, pad: Boolean, onDismiss: () -> Unit) {
    val lt by vm.listenTogetherState.collectAsState()
    val profile by vm.profile.collectAsState()
    val playerState by vm.player.state.collectAsState()
    val context = LocalContext.current
    TokiSheetContainer(onDismiss = onDismiss, docked = pad) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TokiText(
                stringResource(R.string.player_listen_together),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f),
            )
            if (lt.busy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
        }
        Spacer(Modifier.height(8.dp))
        if (!lt.inRoom) {
            if (profile == null) {
                TokiText(
                    stringResource(R.string.msg_login_netease_first),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(4.dp))
            }
            Button(
                onClick = { vm.listenTogether.create() },
                enabled = !lt.busy,
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) {
                TokiText(stringResource(R.string.lt_create), color = MaterialTheme.colorScheme.onPrimary)
            }
            Spacer(Modifier.height(16.dp))
            TokiText(stringResource(R.string.lt_join_section), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            var roomInput by remember { mutableStateOf("") }
            var inviterInput by remember { mutableStateOf("") }
            OutlinedTextField(
                value = roomInput,
                onValueChange = { v ->
                    roomInput = v
                    // 粘贴整条邀请链接时自动拆出房间码与邀请人（链接
                    // 格式见 ListenTogether.kt 的 buildLtShareLink）。
                    parseLtInvite(v)?.let { (roomId, inviter) ->
                        if (v.contains("roomId=")) {
                            roomInput = roomId
                            if (inviter != null) inviterInput = inviter.toString()
                        }
                    }
                },
                label = { TokiText(stringResource(R.string.lt_room_code)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = inviterInput,
                onValueChange = { inviterInput = it.filter { c -> c.isDigit() } },
                label = { TokiText(stringResource(R.string.lt_inviter_id)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            TokiText(
                stringResource(R.string.lt_link_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
            Spacer(Modifier.height(8.dp))
            FilledTonalButton(
                onClick = { vm.listenTogether.join(roomInput, inviterInput) },
                enabled = !lt.busy,
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) {
                TokiText(stringResource(R.string.lt_join))
            }
        } else {
            val currentSong = playerState.queue.getOrNull(playerState.index)
            val shareSongId = if (currentSong?.source == MusicSource.NETEASE) currentSong.id else 0L
            val link = buildLtShareLink(shareSongId, lt.roomId, lt.inviterId)
            Row(verticalAlignment = Alignment.CenterVertically) {
                TokiText(
                    stringResource(if (lt.isHost) R.string.lt_role_host else R.string.lt_role_guest),
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.width(12.dp))
                TokiText(
                    stringResource(R.string.lt_room_code) + "：" + lt.roomId,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (!lt.isHost && lt.roomSongName != null) {
                TokiText(
                    stringResource(R.string.lt_syncing_song, lt.roomSongName!!),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            Spacer(Modifier.height(8.dp))
            TokiText(
                link,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            Row(Modifier.padding(top = 4.dp)) {
                TextButton(onClick = {
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, link)
                    }
                    context.startActivity(Intent.createChooser(intent, null))
                }) { TokiText(stringResource(R.string.lt_share)) }
                TextButton(onClick = {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    clipboard?.setPrimaryClip(ClipData.newPlainText("listen-together", link))
                    Toast.makeText(context, context.getString(R.string.lt_copied), Toast.LENGTH_SHORT).show()
                }) { TokiText(stringResource(R.string.lt_copy)) }
            }
            Spacer(Modifier.height(8.dp))
            TokiText(stringResource(R.string.lt_members), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            if (lt.users.isEmpty()) {
                TokiText(
                    stringResource(R.string.lt_members_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (user in lt.users) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AsyncImage(
                                user.avatarUrl, user.nickname,
                                Modifier.size(36.dp).clip(CircleShape),
                            )
                            Spacer(Modifier.width(10.dp))
                            TokiText(user.nickname, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            TextButton(
                onClick = { vm.listenTogether.leave(); onDismiss() },
                modifier = Modifier.fillMaxWidth(),
            ) {
                TokiText(
                    stringResource(if (lt.isHost) R.string.lt_end else R.string.lt_leave),
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}
