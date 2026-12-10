package com.tokimusic.desktop.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tokimusic.desktop.AppState
import com.tokimusic.desktop.data.api.QqClient
import com.tokimusic.desktop.ui.components.AsyncCover
import com.tokimusic.desktop.ui.components.Avatar
import com.tokimusic.desktop.ui.components.SectionTitle
import com.tokimusic.desktop.ui.components.SongRow
import com.tokimusic.desktop.ui.components.TokiText
import com.tokimusic.desktop.ui.theme.fontFamilyForText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * QQ 歌手页（0148 任务 3 ⑥）：头部（头像/名字/粉丝数）+ 热门歌曲 +
 * 专辑列表，数据走 [QqClient.qqSingerDetail]（GetHomepageHeader /
 * GetSingerSongList / GetAlbumList 三路）。专辑行点击进 QQ 专辑的
 * 歌曲列表形态暂未单独建页——专辑在 QQ 侧的详情接口已在客户端
 * （qqAlbumDetail），本页先呈现列表本身，点专辑打开其歌曲需另接
 * 导航（见 NOTES 剩余缺口）。加载失败如实空态，不造假数据。
 */
@Composable
fun QqArtistScreen(
    state: AppState,
    mid: String,
    topPadding: Dp,
    bottomPadding: Dp,
    onTitle: (String) -> Unit,
) {
    var detail by remember(mid) { mutableStateOf<QqClient.QqSingerDetail?>(null) }
    var loaded by remember(mid) { mutableStateOf(false) }
    LaunchedEffect(mid) {
        detail = withContext(Dispatchers.IO) {
            runCatching { state.qqClient.qqSingerDetail(mid) }.getOrNull()
        }
        loaded = true
    }
    LaunchedEffect(detail?.name) { detail?.name?.let { onTitle(it) } }
    if (!loaded) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }
    val d = detail
    if (d == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            TokiText(
                "歌手信息加载失败",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = topPadding + 8.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Avatar(d.picUrl, 72)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    TokiText(
                        d.name,
                        style = MaterialTheme.typography.headlineSmall,
                        fontFamily = fontFamilyForText(d.name),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    TokiText(
                        "粉丝 ${d.fans} · 歌曲 ${d.totalSongs}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        if (d.songs.isNotEmpty()) {
            item { SectionTitle("热门歌曲") }
            itemsIndexed(d.songs) { i, song ->
                SongRow(song, onLongPress = { state.openSongActions(it) }) {
                    state.playSongs(d.songs, i)
                }
            }
        }
        if (d.albums.isNotEmpty()) {
            item { SectionTitle("专辑") }
            items(d.albums) { album ->
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(Modifier.size(56.dp)) {
                        AsyncCover(
                            album.coverUrl,
                            Modifier.matchParentSize().clip(RoundedCornerShape(16.dp)),
                            contentScale = ContentScale.Crop,
                        )
                    }
                    Column(Modifier.weight(1f)) {
                        TokiText(
                            album.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontFamily = fontFamilyForText(album.name),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        TokiText(
                            "${album.trackCount} 首",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
        if (d.songs.isEmpty() && d.albums.isEmpty()) {
            item {
                TokiText(
                    "暂无歌曲与专辑数据",
                    Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
