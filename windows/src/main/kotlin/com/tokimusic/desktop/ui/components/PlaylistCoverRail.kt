package com.tokimusic.desktop.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.tokimusic.desktop.data.Playlist

/**
 * Pad 歌单详情的纯封面窄栏（Android ui/components/PlaylistCoverRail.kt，
 * 0136 第 6 条，主页进入的详情用；第 9 条资料库「最近添加」进入的详情
 * 同构复用）：只列封面、无文字，点按切换歌单；选中项的封面背后垫一张
 * 同图放大 + 高斯模糊的副本，形成柔边光晕式的「模糊边框」。本栏没有
 * 折叠/收缩机制。桌面差异：Android 长按在右侧弹歌单名（TooltipBox +
 * PlainTooltip），桌面按 0141 既定口径换悬停提示（TokiLongPressLabel，
 * 同文案同角色）。
 */
@Composable
fun PlaylistCoverRail(
    playlists: List<Playlist>,
    selectedId: Long?,
    onOpenPlaylist: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier.fillMaxHeight(),
        contentPadding = PaddingValues(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        items(playlists, key = { it.id }) { playlist ->
            RailCoverItem(
                playlist = playlist,
                selected = playlist.id == selectedId,
                onClick = { onOpenPlaylist(playlist.id) },
            )
        }
    }
}

@Composable
private fun RailCoverItem(
    playlist: Playlist,
    selected: Boolean,
    onClick: () -> Unit,
) {
    TokiLongPressLabel(playlist.name) {
        // 横向 10dp 内边距给光晕留出溢出空间（放大 1.12 倍的模糊副本不
        // 超出栏宽、不被 LazyColumn 裁掉）。
        Box(
            Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                AsyncCover(
                    playlist.coverUrl,
                    Modifier.fillMaxWidth().aspectRatio(1f).scale(1.12f).blur(12.dp).clip(RoundedCornerShape(18.dp)),
                    contentScale = ContentScale.Crop,
                )
            }
            AsyncCover(
                playlist.coverUrl,
                Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick),
                contentScale = ContentScale.Crop,
            )
        }
    }
}
