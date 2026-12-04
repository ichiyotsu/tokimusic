package com.tokimusic.app.ui.components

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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.tokimusic.app.data.model.Playlist

/**
 * Pad 歌单详情的纯封面窄栏（本轮 0136 第 6 条，主页进入的详情用；
 * 第 9 条资料库「最近添加」进入的详情同构复用）：只列封面、无
 * 文字，点按切换歌单；选中项的封面背后垫一张同图放大 + 高斯
 * 模糊的副本，形成柔边光晕式的「模糊边框」（不是硬线框）——光晕
 * 颜色就是封面自己的颜色。长按任一封面在其右侧弹歌单名标签
 * （TooltipBox + PlainTooltip，定位用 M3 内置的
 * TooltipAnchorPosition.Right，与全 App 的 TokiLongPressLabel 同
 * 机制）；点按走封面自身的 clickable（TooltipBox 的长按手势不
 * 吞普通点击，与长按标签既有口径一致）。本栏没有折叠/收缩机制
 * （第 6 条明示去掉 0132 第 3 条的主栏折叠）。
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RailCoverItem(
    playlist: Playlist,
    selected: Boolean,
    onClick: () -> Unit,
) {
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Right),
        tooltip = { PlainTooltip { TokiText(playlist.name) } },
        state = rememberTooltipState(),
    ) {
        // 横向 10dp 内边距给光晕留出溢出空间（放大 1.12 倍的模糊
        // 副本不超出栏宽、不被 LazyColumn 裁掉）。
        Box(
            Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                AsyncImage(
                    playlist.coverUrl,
                    null,
                    Modifier.fillMaxWidth().aspectRatio(1f).scale(1.12f).blur(12.dp).clip(RoundedCornerShape(18.dp)),
                    contentScale = ContentScale.Crop,
                )
            }
            AsyncImage(
                playlist.coverUrl,
                playlist.name,
                Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick),
                contentScale = ContentScale.Crop,
            )
        }
    }
}
