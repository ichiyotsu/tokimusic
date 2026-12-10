package com.tokimusic.desktop

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.tokimusic.desktop.data.Album
import com.tokimusic.desktop.data.Artist
import com.tokimusic.desktop.data.MusicSource
import com.tokimusic.desktop.data.DemoData
import com.tokimusic.desktop.data.Playlist
import com.tokimusic.desktop.data.PlaylistGroup
import com.tokimusic.desktop.data.PlaylistGrouping
import com.tokimusic.desktop.data.RecordItem
import com.tokimusic.desktop.data.Song
import com.tokimusic.desktop.data.SongCacheStore
import com.tokimusic.desktop.data.SourceStats
import com.tokimusic.desktop.data.UserProfile
import com.tokimusic.desktop.data.api.DesktopApiSettings
import com.tokimusic.desktop.data.api.NeteaseClient
import com.tokimusic.desktop.data.api.QqClient
import com.tokimusic.desktop.data.api.QqProfile
import com.tokimusic.desktop.data.api.YtMusicClient
import com.tokimusic.desktop.data.local.LocalLibraryStore
import com.tokimusic.desktop.player.MusicLevel
import com.tokimusic.desktop.player.MusicLevelStore
import com.tokimusic.desktop.player.PlayEvent
import com.tokimusic.desktop.player.PlayEventLog
import com.tokimusic.desktop.player.PlayMode
import com.tokimusic.desktop.player.PlaybackStatsStore
import com.tokimusic.desktop.player.PlayerEngine
import com.tokimusic.desktop.player.Retrospective
import com.tokimusic.desktop.player.nextIndexForMode
import com.tokimusic.desktop.player.prevReverseIndex
import com.tokimusic.desktop.player.recentDistinct
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.io.File

/** In-window navigation (the desktop shell has no Android-style back stack; detail
 *  pages remember where they were opened from so the Pad layouts can differ, exactly
 *  like Android's PlaylistOrigin). */
sealed interface Page {
    data object Home : Page
    data object Library : Page
    data object Player : Page
    data object LevelDetail : Page
    /** 搜索独立页（0148 任务 3 ①；Android SearchPage 同位：一级入口、二级呈现）。 */
    data object Search : Page
    /** 听歌统计页（本地数据；0148 任务 3 ③）。 */
    data object ListeningStats : Page
    /** 网易云收听报告页（0148 任务 3 ③）。 */
    data object NeteaseReport : Page
    data class PlaylistDetail(val id: Long, val origin: PlaylistOrigin) : Page
    data class ArtistDetail(val id: Long) : Page
    data class AlbumDetail(val id: Long) : Page
    /** QQ 歌手页（mid 是字符串身份；0148 任务 3 ⑥）。 */
    data class QqArtistDetail(val mid: String) : Page
}

/** 资料库分区（Android ui/library/LibraryScreen.kt 的 LibrarySection；
 *  桌面把状态提升到 AppState，与 Android 提升到 TokiMusicApp 同理——
 *  悬浮标题与返回都由壳驱动）。标题与 Android strings 逐字一致。 */
enum class LibrarySection(val title: String) {
    Liked("收藏"), Playlists("歌单"), Artists("歌手"),
    Albums("专辑"), Songs("歌曲"), Local("本地"),
}

/** 资料库等级 / 听歌时长的显示源（Android LibraryStatsSource）。 */
enum class LibraryStatsSource { NETEASE, QQ, BOTH, LOCAL }

/**
 * 按源开关解析实际显示的统计源（Android resolveLibraryStatsSource
 * 逐字移植，纯函数）：两源都开时按 requested；只开一源时强制该源；
 * 都不开时本地。桌面只有网易云一源，qqEnabled 恒 false。
 */
fun resolveLibraryStatsSource(neteaseEnabled: Boolean, qqEnabled: Boolean, requested: LibraryStatsSource): LibraryStatsSource {
    if (!neteaseEnabled && !qqEnabled) return LibraryStatsSource.LOCAL
    if (neteaseEnabled && !qqEnabled) return LibraryStatsSource.NETEASE
    if (!neteaseEnabled && qqEnabled) return LibraryStatsSource.QQ
    return requested
}

/**
 * 听歌记录上报的秒数决策（Android AppViewModel.scrobbleReportSeconds
 * 逐字移植，纯函数）：累计达到 min(时长, 240s) 时上报；未达到但在
 * 切歌 / 播完（ended）时已播满 30s 也上报；已上报过不再报。
 */
fun scrobbleReportSeconds(playedMs: Long, durationMs: Long, reported: Boolean, ended: Boolean): Int? {
    if (reported) return null
    val thresholdMs = minOf(durationMs.takeIf { it > 0 } ?: 240_000L, 240_000L)
    if (playedMs >= thresholdMs) return (playedMs / 1000).toInt()
    if (ended && playedMs >= 30_000) return (playedMs / 1000).toInt()
    return null
}

/** 关注歌手 id 集合的纯切换（Android AppViewModel.toggleFollowedIds
 *  逐字移植）：已关注则去掉，未关注则加上。 */
fun toggleFollowedIds(ids: Set<Long>, id: Long): Set<Long> =
    if (id in ids) ids - id else ids + id

/**
 * 存量关注时间的「补记批次」识别（Android AppViewModel
 * .backfilledFollowIds 逐字移植，0136 第 4 条）：首次同步补记在同一遍
 * 里给所有缺记录的歌手写同一个 now 毫秒值；在 App 内逐个点关注写下的
 * 时间各不相同。故与他人共享同一时间戳的记录必是补记批次（单例时间
 * 戳无法区分、保持原样——识别不了的边界如实保留，不假装全覆盖）。
 */
fun backfilledFollowIds(timesByArtist: Map<Long, Long>): Set<Long> {
    val counts = timesByArtist.values.filter { it > 0L }.groupingBy { it }.eachCount()
    return timesByArtist.entries.filter { it.value > 0L && (counts[it.value] ?: 0) >= 2 }.map { it.key }.toSet()
}

/** Mirrors Android's PlaylistOrigin (TokiMusicApp.kt): the Pad playlist-detail
 *  layout depends on where the playlist was opened from — Home/LibraryRecent
 *  get the 1:4:5 cover rail, Library gets 2:3:5, everything else plain 4:6. */
enum class PlaylistOrigin { Home, Library, LibraryRecent, Other }

class AppState(private val scope: CoroutineScope) {
    val settings = DesktopApiSettings()
    val client = NeteaseClient(settings)
    /** QQ 音乐客户端（0148 任务 3 ⑥；直连 CGI + QIMEI，登录态存 settings）。 */
    val qqClient = QqClient(com.tokimusic.desktop.data.api.DesktopQqSettings(settings))
    /** YouTubeMusic 客户端（0148 任务 3 ⑥；匿名 InnerTube，无登录）。 */
    val ytClient = YtMusicClient(settings)
    /** 本地音乐库（0148 任务 3 ②；扫描导入的文件 + 标签 + 内嵌歌词）。 */
    val localStore = LocalLibraryStore(File(settings.dataDir, "local-library.json"))

    /** 已导入的本地歌曲（资料库「本地」分区的数据；导入/移除后刷新）。 */
    var localSongs: List<Song> by mutableStateOf(emptyList())

    fun refreshLocalSongs() {
        localSongs = localStore.songs()
    }

    // --- 联合数据层（Android PlayerController.finishPlayEvent 的四个
    // 本地 store，0141 节点 3 移植）：播放事件 / 等级积分 / 时长统计 /
    // 歌曲缓存，全部只存本机、同一写入口（见下方 playback ticker）。 ---
    val playEventLog = PlayEventLog(File(settings.dataDir, "play-events.json"))
    val levelStore = MusicLevelStore(File(settings.dataDir, "music-level.json"))
    val statsStore = PlaybackStatsStore(File(settings.dataDir, "playback-stats.json"))
    val songCache = SongCacheStore(File(settings.dataDir, "song-cache.json"))

    var page: Page by mutableStateOf(Page.Home)

    // 持久化型 Compose 状态：显式 MutableState 持有，赋值同步落盘
    // （委托属性不能带自定义访问器，故不用 by mutableStateOf）。
    private val darkThemeState = mutableStateOf(settings.darkTheme)

    /** 深色主题（设计页「浅色模式」开关的反面）。 */
    var darkTheme: Boolean
        get() = darkThemeState.value
        set(value) {
            darkThemeState.value = value
            settings.darkTheme = value
        }

    private val reduceMotionState = mutableStateOf(settings.reduceMotion)

    /** 减少动效（设计页开关）：真实作用于我的页滑动动画时长。 */
    var reduceMotion: Boolean
        get() = reduceMotionState.value
        set(value) {
            reduceMotionState.value = value
            settings.reduceMotion = value
        }

    private val neteaseEnabledState = mutableStateOf(settings.neteaseEnabled)

    /** 网易云源开关（我的页源行）：关源后资料库统计转本地口径、
     *  已登录时服务端歌曲不可播（Android songBlockedLabel 的动作侧）。 */
    var neteaseEnabled: Boolean
        get() = neteaseEnabledState.value
        set(value) {
            neteaseEnabledState.value = value
            settings.neteaseEnabled = value
        }

    private val qqEnabledState = mutableStateOf(settings.qqEnabled)

    /** QQ 源开关（0148 任务 3 ⑥；我的页源行第二行）。 */
    var qqEnabled: Boolean
        get() = qqEnabledState.value
        set(value) {
            qqEnabledState.value = value
            settings.qqEnabled = value
            if (value && qqProfile == null) refreshQqSession()
        }

    private val youtubeEnabledState = mutableStateOf(settings.youtubeEnabled)

    /** YouTubeMusic 源开关（0148 任务 3 ⑥；我的页源行第三行）。 */
    var youtubeEnabled: Boolean
        get() = youtubeEnabledState.value
        set(value) {
            youtubeEnabledState.value = value
            settings.youtubeEnabled = value
        }

    /** QQ 登录资料（昵称/头像；null = 未登录）。由 refreshQqSession 维护。 */
    var qqProfile: QqProfile? by mutableStateOf(null)

    /** QQ 资料库（自建+收藏歌单 / 喜欢的歌曲）；登录后由 refreshQqLibrary 填充。 */
    var qqPlaylists: List<Playlist> by mutableStateOf(emptyList())
    var qqFavSongs: List<Song> by mutableStateOf(emptyList())

    fun refreshQqSession() {
        scope.launch(Dispatchers.IO) {
            qqProfile = runCatching { qqClient.getLoginUserInfo() }.getOrNull()
            if (qqProfile != null) refreshQqLibrary()
        }
    }

    /** QQ 资料库三件套里的歌单与喜欢（关注歌手桌面资料库无对应分区，不取）。 */
    fun refreshQqLibrary() {
        scope.launch(Dispatchers.IO) {
            val lib = runCatching { qqClient.qqLibrary() }.getOrNull() ?: return@launch
            qqPlaylists = lib.playlists
            qqFavSongs = lib.favSongs
        }
    }

    fun qqLogout() {
        qqClient.clearSession()
        qqProfile = null
        qqPlaylists = emptyList()
        qqFavSongs = emptyList()
    }

    // --- 搜索页状态（0148 任务 3 ①；Android AppViewModel 的 search 流） ---
    /** 搜索词（搜索页输入框与顶栏源选择器共用一份：切源要按原词重搜）。 */
    var searchQuery: String by mutableStateOf("")
    /** 打开搜索页时所在的标签页（返回键的去向）。 */
    var searchReturnPage: Page by mutableStateOf(Page.Home)
        private set

    fun openSearch() {
        if (page == Page.Home || page == Page.Library) searchReturnPage = page
        page = Page.Search
    }

    /** 打开 QQ 歌手页（返回去向记在 artistReturnPage，与网易云歌手页共用一槽）。 */
    fun openQqArtist(mid: String) {
        if (mid.isBlank()) return
        artistReturnPage = page
        page = Page.QqArtistDetail(mid)
    }

    /** 当前搜索源（搜索页顶栏源选择器；只在已开启的在线源之间切换）。 */
    var searchSource: MusicSource by mutableStateOf(MusicSource.NETEASE)
    var searchResults: List<Song> by mutableStateOf(emptyList())
    var searchPlaylists: List<Playlist> by mutableStateOf(emptyList())
    var searchArtists: List<Artist> by mutableStateOf(emptyList())
    var searching: Boolean by mutableStateOf(false)
        private set
    private var searchGeneration = 0

    /** 已开启的在线源（搜索源选择器的候选，按 网易云/QQ/YT 序）。 */
    fun enabledOnlineSources(): List<MusicSource> = buildList {
        if (neteaseEnabled) add(MusicSource.NETEASE)
        if (qqEnabled) add(MusicSource.QQ)
        if (youtubeEnabled) add(MusicSource.YOUTUBEMUSIC)
    }

    /**
     * 执行搜索（搜索页 400ms 防抖后调用）：按当前源分发——网易云
     * cloudsearch（歌曲/歌单/歌手三路）、QQ CGI 搜索、YT InnerTube
     * 搜索（YT 只有歌曲一路，歌单/歌手如实为空）。代际守卫丢弃过期
     * 结果（快速打字时旧请求后到不覆盖新结果）。
     */
    fun search(query: String) {
        val q = query.trim()
        val gen = ++searchGeneration
        if (q.isBlank()) {
            searchResults = emptyList()
            searchPlaylists = emptyList()
            searchArtists = emptyList()
            searching = false
            return
        }
        // 搜索源可能已被关源：落回第一个开启的在线源。
        val source = searchSource.takeIf { it in enabledOnlineSources() }
            ?: enabledOnlineSources().firstOrNull()
            ?: return
        searching = true
        scope.launch(Dispatchers.IO) {
            val songs = runCatching {
                when (source) {
                    MusicSource.NETEASE -> client.search(q, limit = 30)
                    MusicSource.QQ -> qqClient.searchSongs(q, limit = 30)
                    MusicSource.YOUTUBEMUSIC -> ytClient.search(q, limit = 30)
                    MusicSource.LOCAL -> emptyList()
                }
            }.getOrDefault(emptyList())
            val playlists = runCatching {
                when (source) {
                    MusicSource.NETEASE -> client.searchPlaylists(q)
                    MusicSource.QQ -> qqClient.searchPlaylists(q, limit = 20)
                    else -> emptyList()
                }
            }.getOrDefault(emptyList())
            val artists = runCatching {
                when (source) {
                    MusicSource.NETEASE -> client.searchArtists(q)
                    // QQ 歌手结果是 (mid, name, pic) 三元组：映射成 Artist，
                    // 合成 id 走 qqArtistId、mid 保留供 QQ 歌手页导航。
                    MusicSource.QQ -> qqClient.searchArtists(q, limit = 20).map {
                        Artist(
                            id = com.tokimusic.desktop.data.qqArtistId(it.mid),
                            name = it.name,
                            picUrl = it.picUrl,
                            mid = it.mid,
                        )
                    }
                    else -> emptyList()
                }
            }.getOrDefault(emptyList())
            if (gen == searchGeneration) {
                searchResults = songs
                searchPlaylists = playlists
                searchArtists = artists
                searching = false
            }
        }
    }

    /** 歌词搜索（网易云 type=1006；其他源无此能力，搜索页如实提示）。 */
    fun searchLyrics(query: String, onResult: (List<Song>) -> Unit) {
        val q = query.trim()
        if (q.isBlank() || searchSource != MusicSource.NETEASE) {
            onResult(emptyList())
            return
        }
        scope.launch(Dispatchers.IO) {
            val songs = runCatching { client.search(q, type = 1006, limit = 30) }.getOrDefault(emptyList())
            onResult(songs)
        }
    }

    // --- 回顾（0148 任务 3 ④）：有足够数据的过去月份 → 该月 top 歌
    // 计数（歌曲本体在打开详情时才经缓存/详情解析，列表态只存计数）。 ---
    var retrospectiveMonths: List<Pair<Int, List<Retrospective.PlayCount>>> by mutableStateOf(emptyList())
        private set

    fun refreshRetrospective() {
        val now = System.currentTimeMillis()
        retrospectiveMonths = Retrospective.monthlyTopMerged(
            events = playEventLog.recentEvents(PlayEventLog.MAX_RAW_EVENTS),
            songAggregates = playEventLog.monthlySongAggregates(),
            nowMs = now,
        )
    }

    /** 回顾虚拟歌单的歌曲解析（缓存优先；缺失的网易云歌走 songDetail 兜底）。 */
    suspend fun retrospectiveSongs(monthKey: Int): List<Song> {
        val counts = retrospectiveMonths.firstOrNull { it.first == monthKey }?.second
            ?: Retrospective.monthTopCounts(
                playEventLog.recentEvents(PlayEventLog.MAX_RAW_EVENTS),
                playEventLog.monthlySongAggregates(),
                monthKey,
            )
        val byKey = songCache.all().toMutableMap()
        val missing = counts
            .filter { it.source == PlayEventLog.SOURCE_NETEASE }
            .map { it.songId }
            .filter { (PlayEventLog.SOURCE_NETEASE to it) !in byKey }
            .distinct()
        if (missing.isNotEmpty() && profile != null && neteaseEnabled) {
            runCatching { client.songDetail(missing.take(200)) }.getOrDefault(emptyList())
                .forEach { byKey[PlayEventLog.SOURCE_NETEASE to it.id] = it }
        }
        return counts.mapNotNull { byKey[it.source to it.songId] }
    }

    // --- 歌词设置（节点 2 暂用默认值在此换成真存储：状态镜像设置文件，
    // 播放器与 MiniPlayer Pro 都从这里读；赋值即落盘）。 ---
    private val showTranslationState = mutableStateOf(settings.showTranslation)
    var showTranslation: Boolean
        get() = showTranslationState.value
        set(value) {
            showTranslationState.value = value
            settings.showTranslation = value
        }

    private val showRomajiState = mutableStateOf(settings.showRomaji)
    var showRomaji: Boolean
        get() = showRomajiState.value
        set(value) {
            showRomajiState.value = value
            settings.showRomaji = value
        }

    private val karaokeHighlightState = mutableStateOf(settings.karaokeHighlight)
    var karaokeHighlight: Boolean
        get() = karaokeHighlightState.value
        set(value) {
            karaokeHighlightState.value = value
            settings.karaokeHighlight = value
        }

    private val lyricDistanceBlurState = mutableStateOf(settings.lyricDistanceBlur)
    var lyricDistanceBlur: Boolean
        get() = lyricDistanceBlurState.value
        set(value) {
            lyricDistanceBlurState.value = value
            settings.lyricDistanceBlur = value
        }

    private val lyricTimingOffsetMsState = mutableStateOf(settings.lyricTimingOffsetMs)
    var lyricTimingOffsetMs: Int
        get() = lyricTimingOffsetMsState.value
        set(value) {
            lyricTimingOffsetMsState.value = value
            settings.lyricTimingOffsetMs = value
        }

    /** True when pages are showing DemoData because there is no usable session/data. */
    var demoMode: Boolean by mutableStateOf(false)
        private set

    var profile: UserProfile? by mutableStateOf(null)
    var recommend: List<Playlist> by mutableStateOf(emptyList())
    var newSongs: List<Song> by mutableStateOf(emptyList())
    var dailySongs: List<Song> by mutableStateOf(emptyList())
    var myPlaylists: List<Playlist> by mutableStateOf(emptyList())
    /** 最近播放 = 本机 PlayEventLog 解析（Android mine.recent，0124 第
     *  22 项起不读云端记录）；由 resolveLocalRecent 维护。 */
    var recentSongs: List<Song> by mutableStateOf(emptyList())
    var statusText: String by mutableStateOf("")

    // --- 资料库数据（Android AppViewModel 的 mine / 资料库各流） ---
    /** 喜欢的歌曲全量（likeList 的 id 经 songDetail 解析）。 */
    var likedSongs: List<Song> by mutableStateOf(emptyList())
    var artists: List<Artist> by mutableStateOf(emptyList())
    var albums: List<Album> by mutableStateOf(emptyList())
    /** 听歌排行（userRecord 全部时段）。 */
    var record: List<RecordItem> by mutableStateOf(emptyList())
    /** 本周听歌排行（userRecord type=1；收听报告页周档，0148 ③）。 */
    var weeklyRecord: List<RecordItem> by mutableStateOf(emptyList())
        private set

    fun loadWeeklyRecord() {
        val uid = profile?.uid ?: return
        scope.launch(Dispatchers.IO) {
            runCatching { client.userRecord(uid, weekly = true) }.getOrNull()?.let { weeklyRecord = it }
        }
    }
    /** 网易云账号等级（userLevel；取不到为 null，等级块显示 "—"）。 */
    var neteaseLevel: Int? by mutableStateOf(null)
    /** 网易云听歌时长估算（record 的 Σ时长×次数 / 60000，UI 带「估算」徽章）。 */
    var estimatedListeningMinutes: Long by mutableStateOf(0L)
    /** 本地统计（等级 store 的真实等级 + 本地累计分钟；refreshLocalStats 维护）。 */
    var localStats: SourceStats by mutableStateOf(SourceStats(level = 1, minutes = 0L))
        private set
    /** 当前打开的资料库分区（提升到壳，与 Android 同理）。 */
    var librarySection: LibrarySection? by mutableStateOf(null)
    private val loadedLibrarySections = mutableSetOf<LibrarySection>()

    /** 资料库统计的实际显示源（0148 起接真实 qqEnabled；QQ 统计行在
     *  资料库的呈现仍走 Android 的 QQ 分支口径——未登录 QQ 时不显）。 */
    fun effectiveStatsSource(): LibraryStatsSource =
        resolveLibraryStatsSource(neteaseEnabled, qqEnabled, requested = LibraryStatsSource.BOTH)

    fun refreshLocalStats() {
        localStats = SourceStats(
            level = levelStore.snapshot(System.currentTimeMillis()).level,
            minutes = statsStore.totalMinutes(),
        )
    }

    fun musicLevelSnapshot() = levelStore.snapshot(System.currentTimeMillis())

    /** 分区数据按需加载（Android LaunchedEffect(section) 的 loaded 守卫版）：
     *  歌手 / 专辑进分区时才拉；喜欢在登录刷新时已全量加载。 */
    fun ensureLibrarySection(section: LibrarySection?) {
        if (section == null || profile == null) return
        if (!loadedLibrarySections.add(section)) return
        scope.launch(Dispatchers.IO) {
            when (section) {
                // 关注态与歌手列表同源（Android loadArtists）：分区拉取
                // 同时喂 followedArtistIds 并标记已加载，避免两路口径分叉。
                LibrarySection.Artists -> runCatching { client.artistSublist() }.getOrNull()?.let {
                    artists = it
                    followedArtistIds = it.map { a -> a.id }.toSet()
                    followedArtistsLoaded = true
                }
                LibrarySection.Albums -> runCatching { client.albumSublist() }.getOrNull()?.let { albums = it }
                LibrarySection.Liked -> refreshLikedSongs()
                else -> {}
            }
        }
    }

    private suspend fun refreshLikedSongs() {
        val uid = profile?.uid ?: return
        val ids = runCatching { client.likeList(uid) }.getOrNull() ?: return
        likedSongIds = ids.toSet()
        likedSongs = if (ids.isEmpty()) emptyList() else runCatching { client.songDetail(ids) }.getOrDefault(emptyList())
    }

    /**
     * 本地最近播放解析（Android resolveLocalRecent 逐口径移植，0148 起
     * 按源泛化）：PlayEventLog 全量事件按时间倒序去重 → SongCacheStore
     * 按 (source, id) 解析（播过的歌都登记过缓存，这是主路径）→ 缓存
     * 缺失的网易云歌在已登录且源开启时走 songDetail 兜底（最多 200 个
     * id）；QQ/YT/本地歌没有按 id 批量回查的等价接口，缓存缺失即跳过
     * （如实缺席，不造假）。云端播放记录不参与。
     */
    private suspend fun resolveLocalRecent(limit: Int = 60): List<Song> {
        val events = playEventLog.recentEvents(2_000)
        val distinct = recentDistinct(events, limit)
        if (distinct.isEmpty()) return emptyList()
        val byKey = songCache.all().toMutableMap()
        val missing = distinct
            .filter { it.source == PlayEventLog.SOURCE_NETEASE }
            .map { it.songId }
            .filter { (PlayEventLog.SOURCE_NETEASE to it) !in byKey }
            .distinct()
        if (missing.isNotEmpty() && profile != null && neteaseEnabled) {
            runCatching { client.songDetail(missing.take(200)) }.getOrDefault(emptyList())
                .forEach { byKey[PlayEventLog.SOURCE_NETEASE to it.id] = it }
        }
        return distinct.mapNotNull { byKey[it.source to it.songId] }
    }

    private fun refreshRecentAsync() {
        scope.launch(Dispatchers.IO) { recentSongs = resolveLocalRecent() }
    }

    var playerTick: Int by mutableIntStateOf(0)
        private set

    /** Lyrics of the current song (MiniPlayer line 1 + the player page share
     *  this, as on Android where vm.lyrics feeds both). Loaded by the shell
     *  whenever the current song changes. */
    var lyrics: List<com.tokimusic.desktop.data.lyric.LyricLine> by mutableStateOf(emptyList())
        private set
    /** 当前歌词的 (source:id) 键（0148 起按源记账，见 loadLyrics）。 */
    var lyricsSongKey: String = ""
        private set

    fun loadLyrics(song: Song) {
        // 歌词按 (source, id) 记账：不同源的合成 id 可能撞车（QQ/本地
        // 都是负数段），只按 id 判重会串词（0148）。
        val key = "${song.source}:${song.id}"
        if (key == lyricsSongKey) return
        lyricsSongKey = key
        lyrics = emptyList()
        scope.launch(Dispatchers.IO) {
            val parsed = runCatching {
                when (song.source) {
                    MusicSource.NETEASE -> {
                        val p = client.lyric(song.id)
                        com.tokimusic.desktop.data.lyric.YrcParser.parse(p.yrc, p.lrc, p.tlyric, p.romalrc)
                    }
                    MusicSource.QQ -> {
                        // QQ 歌词：QRC 逐字（QrcParser）优先，其次明文
                        // LRC 回退（YrcParser 的 LRC 路径）；罗马音随
                        // payload 的 romalrc 贴附（0148 ⑤ 的 QQ 侧）。
                        val p = qqClient.lyric(song.sourceId)
                        if (p.qrc != null) {
                            com.tokimusic.desktop.data.lyric.QrcParser.parse(p.qrc, p.tlyric, p.romalrc)
                        } else {
                            com.tokimusic.desktop.data.lyric.YrcParser.parse(null, p.lrc, p.tlyric, p.romalrc)
                        }
                    }
                    MusicSource.YOUTUBEMUSIC -> {
                        val text = ytClient.lyrics(song.sourceId)
                        if (text.isNullOrBlank()) emptyList()
                        else com.tokimusic.desktop.data.lyric.YrcParser.parse(null, text, null, null)
                    }
                    MusicSource.LOCAL -> {
                        // 本地歌词 = 文件内嵌歌词（导入时随标签落盘）。
                        val text = localStore.lyricsFor(song)
                        if (text.isNullOrBlank()) emptyList()
                        else com.tokimusic.desktop.data.lyric.YrcParser.parse(null, text, null, null)
                    }
                }
            }.getOrNull()
            if (parsed != null && lyricsSongKey == key) lyrics = parsed
        }
    }

    val engine: PlayerEngine = PlayerEngine(
        urlResolver = { song ->
            runCatching {
                runBlocking {
                    when (song.source) {
                        MusicSource.NETEASE -> client.songUrl(song.id).url
                        MusicSource.QQ -> when (
                            val r = qqClient.songUrl(song.sourceId, settings.audioQuality, song.mediaMid)
                        ) {
                            is com.tokimusic.desktop.data.api.QqSongUrlResult.Url -> r.url
                            // 未登录 / 无版权 / 凭证过期 / 无可用链：
                            // 一律 null（引擎按取不到 URL 报错），不伪造。
                            else -> null
                        }
                        MusicSource.YOUTUBEMUSIC -> ytClient.songUrl(song.sourceId)
                        // 本地文件：sourceId 是绝对路径 → file: URI
                        // （JLayer 走连接流、VLC 直接收 file URL）。
                        MusicSource.LOCAL -> File(song.sourceId).toURI().toString()
                    }
                }
            }.getOrNull()
        },
        onStateChanged = { playerTick++ },
    )

    // --- Play mode (Android PlayerController, 0135): one mode for the whole
    // session; manual next/previous and the engine's natural-end advance all
    // decide through nextIndexForMode (PlayModes.kt). ---
    var playMode: PlayMode by mutableStateOf(PlayMode.Sequential)

    init {
        engine.nextIndexProvider = { queueSize, currentIndex ->
            nextIndexForMode(playMode, queueSize, currentIndex)
        }
    }

    // --- 播放会话跟踪（Android PlayerController.notePlayingChanged /
    // finishPlayEvent + AppViewModel 的 500ms scrobble 循环的桌面等价）：
    // 引擎没有 Android 的 transition 回调，这里用 500ms 轮询观察
    // （队列引用 / 下标 / 歌曲 id）识别切歌，播放中按真实流逝时间累计
    // （暂停不计）；自然播完靠「playing 落下 + 位置到时长末尾」识别。 ---
    private var eventSong: Song? = null
    private var eventQueueGeneration: Int = -1
    private var eventIndex: Int = -1
    private var eventPlayedMs: Long = 0L
    private var scrSong: Song? = null
    private var scrPlayedMs: Long = 0L
    private var scrReported: Boolean = false
    private var wasPlaying: Boolean = false
    private var lastTickMs: Long = 0L

    init {
        scope.launch {
            while (true) {
                delay(500)
                runCatching { playbackTick() }
            }
        }
    }

    private fun playbackTick() {
        val nowMs = System.currentTimeMillis()
        val elapsed = if (lastTickMs == 0L) 0L else (nowMs - lastTickMs).coerceIn(0L, 2_000L)
        lastTickMs = nowMs
        val current = engine.current
        // 队列身份按 queueGeneration 判定（playQueue 才自增）：insertNext
        // 换列表实例不算换队列，不触发收尾（Android Media3 addMediaItem
        // 同语义）。
        val sameEvent = current != null && eventSong != null &&
            current.id == eventSong!!.id && engine.queueGeneration == eventQueueGeneration && engine.index == eventIndex
        if (!sameEvent) {
            // 切歌 / 换队列：先按 ended 口径收尾上一首，再开新会话。
            finishPlayEvent(ended = true)
            eventSong = current
            eventQueueGeneration = engine.queueGeneration
            eventIndex = engine.index
            eventPlayedMs = 0L
            scrSong = current
            scrPlayedMs = 0L
            scrReported = false
        }
        if (engine.playing && current != null) {
            eventPlayedMs += elapsed
            if (elapsed > 0) statsStore.addPlayed(elapsed)
            // scrobble 累计（开关开 + 已登录才计；上报静默失败）。
            if (settings.scrobbleEnabled && profile != null && !scrReported && scrSong?.id == current.id) {
                scrPlayedMs += elapsed
                scrobbleReportSeconds(scrPlayedMs, current.durationMs, scrReported, ended = false)?.let { secs ->
                    scrReported = true
                    reportScrobble(current, secs)
                }
            }
        } else if (wasPlaying && current != null && eventSong != null && current.id == eventSong!!.id) {
            // 队列尽头自然播完：playing 落下且位置已到时长末尾 → 收尾。
            if (current.durationMs > 0 && engine.positionMs >= current.durationMs - 1_000) {
                finishPlayEvent(ended = true)
                eventSong = null
                eventQueueGeneration = -1
                eventIndex = -1
                scrSong = null
                scrPlayedMs = 0L
                scrReported = false
            }
        }
        wasPlaying = engine.playing
    }

    /**
     * 播放事件落库（联合数据层的唯一写入口）：事件 + 歌曲缓存 + 等级
     * 积分同批写入（IO 线程）；时长统计已在 tick 里逐段入账（与
     * Android notePlayingChanged 的分段口径等价）。事件只存本机、
     * 不上传；scrobble 是唯一的对外上报，受设置开关与登录态门控。
     */
    private fun finishPlayEvent(ended: Boolean) {
        val song = eventSong ?: return
        val playedMs = eventPlayedMs
        eventPlayedMs = 0L
        if (settings.scrobbleEnabled && profile != null && scrSong?.id == song.id) {
            scrobbleReportSeconds(scrPlayedMs, song.durationMs, scrReported, ended = ended)?.let { secs ->
                reportScrobble(song, secs)
            }
        }
        if (playedMs <= 0L) return
        val playedSeconds = (playedMs / 1000).toInt()
        val event = PlayEvent(
            songId = song.id,
            // 0148：事件按歌的真实来源落账（此前恒 NETEASE——桌面只有
            // 一源时成立，多源后会污染统计/回顾/最近播放的源口径）。
            source = song.source.name,
            artistNames = song.artists.map { it.name },
            playedSeconds = playedMs / 1000,
            playedAtMs = System.currentTimeMillis(),
        )
        val completed = MusicLevel.isCompleted(playedSeconds, song.durationMs)
        scope.launch(Dispatchers.IO) {
            runCatching { playEventLog.insert(event) }
            runCatching { songCache.put(song) }
            runCatching { levelStore.record(playedSeconds, completed, System.currentTimeMillis()) }
            recentSongs = resolveLocalRecent()
            refreshLocalStats()
        }
    }

    /** 0.1.17 第 13 项：上报静默发送（不重试、不打扰）；sourceId 恒 0（Android 口径）。
     *  0148：scrobble 是网易云接口，只对网易云歌曲上报（QQ/YT/本地歌的
     *  id 不是网易云 id，上报只会污染云端记录）。 */
    private fun reportScrobble(song: Song, seconds: Int) {
        if (song.source != MusicSource.NETEASE) return
        scope.launch(Dispatchers.IO) {
            runCatching { client.scrobble(song.id, 0L, seconds) }
        }
    }

    /** Android PlayerController.next(): every mode goes through
     *  nextIndexForMode; landing on the current song replays it from 0. */
    fun nextTrack() {
        val target = nextIndexForMode(playMode, engine.queue.size, engine.index) ?: return
        if (target == engine.index) replayCurrent() else engine.playAt(target)
    }

    /** Android PlayerController.previous(): RepeatOne replays the current
     *  song; Reverse steps to the queue's next item; everything else is the
     *  plain previous item. */
    fun previousTrack() {
        when (playMode) {
            PlayMode.RepeatOne -> replayCurrent()
            PlayMode.Reverse -> prevReverseIndex(engine.queue.size, engine.index)?.let { engine.playAt(it) }
            else -> engine.previous()
        }
    }

    private fun replayCurrent() {
        val idx = engine.index
        if (idx < 0) return
        if (engine.playing) engine.seekTo(0) else engine.playAt(idx)
    }

    /** Queue provenance (Android PlayerState.sourceKey / sourceName): set by
     *  detail pages when they start playback ("playlist:<id>" + the playlist
     *  name); the detail play button follows it via detailPlayButtonState,
     *  the queue view shows the name. Other entry points leave it null. */
    var queueSourceKey: String? by mutableStateOf(null)
        private set
    var queueSourceName: String? by mutableStateOf(null)
        private set

    /** The page the player was opened from (Android: system back returns
     *  there; the desktop shell has no back stack, so it is remembered). */
    var playerReturnPage: Page by mutableStateOf(Page.Home)
        private set

    fun openPlayer() {
        if (page != Page.Player) {
            playerReturnPage = page
            page = Page.Player
        }
    }

    fun closePlayer() {
        page = playerReturnPage
    }

    /** 「我的」下拉面板（0148，用户定版形态）：点头像从其下方拉出
     *  右侧大圆角面板，面板即我的页（设置子页在面板内进退）；不再是
     *  全屏页——Page.Mine 已删除，开关只是一个壳层状态。 */
    var minePanelOpen: Boolean by mutableStateOf(false)
        private set

    fun openMine() {
        minePanelOpen = true
    }

    fun closeMine() {
        minePanelOpen = false
    }

    fun toggleMine() {
        minePanelOpen = !minePanelOpen
    }

    // --- Liked songs (Android likedIds): loaded from the server like list
    // on login; toggling calls the like endpoint and only flips the local
    // set on success (Android toggleLike semantics). ---
    var likedSongIds: Set<Long> by mutableStateOf(emptySet())
        private set

    fun toggleLikeSong(songId: Long) {
        val liked = songId in likedSongIds
        scope.launch(Dispatchers.IO) {
            runCatching { client.like(songId, !liked) }.onSuccess {
                likedSongIds = if (liked) likedSongIds - songId else likedSongIds + songId
            }
        }
    }

    // --- Playlist favourites (Android favoritePlaylistIds ∪
    // subscribedPlaylistIds, 0.1.17 item 3): the favourite state shown by
    // the header star is local favourites OR server-subscribed. Toggling a
    // real, logged-in, not-own playlist goes through the subscribe endpoint
    // (direction decided by the SERVER state, not the display state) and
    // syncs both sets; everything else flips the local set only. ---
    var favoritePlaylistIds: Set<Long> by mutableStateOf(emptySet())
        private set
    private val favToggleInFlight = mutableSetOf<Long>()

    fun isSubscribedPlaylist(playlist: Playlist): Boolean =
        playlist.subscribed || myPlaylists.any { it.id == playlist.id && it.subscribed }

    fun isFavoritePlaylist(playlist: Playlist): Boolean =
        playlist.id in favoritePlaylistIds || isSubscribedPlaylist(playlist)

    fun toggleFavoritePlaylist(playlist: Playlist) {
        val serverSubbed = isSubscribedPlaylist(playlist)
        val localFav = playlist.id in favoritePlaylistIds
        val uid = profile?.uid
        if (uid != null && playlist.id > 0 && playlist.creatorId != uid) {
            if (!favToggleInFlight.add(playlist.id)) return
            scope.launch(Dispatchers.IO) {
                try {
                    val ok = runCatching { client.playlistSub(playlist.id, !serverSubbed) }.getOrDefault(false)
                    if (!ok) return@launch
                    favoritePlaylistIds = if (!serverSubbed) favoritePlaylistIds + playlist.id else favoritePlaylistIds - playlist.id
                    myPlaylists = myPlaylists.map {
                        if (it.id == playlist.id) it.copy(subscribed = !serverSubbed) else it
                    }
                } finally {
                    favToggleInFlight.remove(playlist.id)
                }
            }
            return
        }
        favoritePlaylistIds = if (localFav) favoritePlaylistIds - playlist.id else favoritePlaylistIds + playlist.id
    }

    // --- 歌手关注（Android followedArtistIds / ensureFollowedArtists
    // Loaded / toggleFollowArtist，0.1.13 第 24 项）：关注态与资料库
    // 歌手列表同源（artistSublist）；切换先调服务端、成功才翻本地态。 ---
    var followedArtistIds: Set<Long> by mutableStateOf(emptySet())
        private set
    private var followedArtistsLoaded = false

    /** 歌手页进页时确保关注列表已加载（只成功加载一次；源关闭时不拉）。 */
    fun ensureFollowedArtists() {
        if (followedArtistsLoaded || profile == null || !neteaseEnabled) return
        scope.launch(Dispatchers.IO) {
            runCatching { client.artistSublist() }.onSuccess { list ->
                followedArtistsLoaded = true
                artists = list
                followedArtistIds = list.map { it.id }.toSet()
                // 关注时间补记（Android loadArtists 同口径）：缺记录的
                // 以本次同步时刻补记并打 seeded 标记——不是真实关注
                // 时刻，UI 不拿它算天数（0136 第 4 条）。
                val now = System.currentTimeMillis()
                list.forEach { artist ->
                    if (settings.artistFollowTimeMs(artist.id) == 0L) {
                        settings.setArtistFollowTimeMs(artist.id, now)
                        settings.setArtistFollowSeeded(artist.id, true)
                    }
                }
                // 存量迁移：旧记录无 seeded 标记时，用同批同毫秒特征
                // 识别补记批次补打标记（只打不摘）。
                val storedTimes = list.associate { a -> a.id to settings.artistFollowTimeMs(a.id) }
                backfilledFollowIds(storedTimes).forEach { id -> settings.setArtistFollowSeeded(id, true) }
            }
        }
    }

    /** 关注 / 取消关注歌手：服务端成功才翻本地态（Android 语义）。 */
    fun toggleFollowArtist(id: Long) {
        val following = id in followedArtistIds
        scope.launch(Dispatchers.IO) {
            val ok = runCatching { client.artistSub(id, !following) }.getOrDefault(false)
            if (!ok) return@launch
            followedArtistIds = toggleFollowedIds(followedArtistIds, id)
            if (!following) {
                // App 内关注写真实时刻、清 seeded 标记；取关则一并清掉。
                settings.setArtistFollowTimeMs(id, System.currentTimeMillis())
                settings.clearArtistFollowSeeded(id)
            } else {
                settings.clearArtistFollowTimeMs(id)
                settings.clearArtistFollowSeeded(id)
            }
        }
    }

    /** 本地记录的关注时间（0 = 无记录）；歌手页算「已关注 X 天」。 */
    fun artistFollowTimeMs(id: Long): Long = settings.artistFollowTimeMs(id)

    /** 该关注时间是否为首次同步补记（非真实关注时刻）：补记不显示天数。 */
    fun artistFollowSeeded(id: Long): Boolean = settings.artistFollowSeeded(id)

    // --- 歌手 / 专辑详情导航（桌面无返回栈：打开时记下来源页，壳的
    // 返回钮回那里；歌手→歌手、专辑→歌手这类页内跳转不覆盖来源）。 ---
    var artistReturnPage: Page by mutableStateOf(Page.Home)
        private set
    var albumReturnPage: Page by mutableStateOf(Page.Home)
        private set

    fun openArtist(id: Long) {
        if (page !is Page.ArtistDetail && page !is Page.AlbumDetail) artistReturnPage = page
        page = Page.ArtistDetail(id)
    }

    fun openAlbum(id: Long) {
        if (page !is Page.AlbumDetail) albumReturnPage = page
        page = Page.AlbumDetail(id)
    }

    // --- 歌曲操作面板（Android songActions：长按歌曲在根层打开
    // SongActionsSheet；歌单内长按带歌单上下文，删歌只在自己的
    // 歌单出现）。 ---
    var songActions: com.tokimusic.desktop.ui.components.SongActionsContext? by mutableStateOf(null)
        private set

    fun openSongActions(song: Song, playlistId: Long? = null, isOwnPlaylist: Boolean = false) {
        songActions = com.tokimusic.desktop.ui.components.SongActionsContext(song, playlistId, isOwnPlaylist)
    }

    fun closeSongActions() {
        songActions = null
    }

    /** 添加到歌单（Android addSongToPlaylist）：调接口后关面板。 */
    fun addSongToPlaylist(song: Song, playlist: Playlist) {
        scope.launch(Dispatchers.IO) {
            runCatching { client.addTrackToPlaylist(playlist.id, song.id) }
        }
        closeSongActions()
    }

    /** 从歌单移除（Android removeSongFromPlaylist）：调接口后关面板；
     *  歌单详情页自身的列表刷新不在本层（与 Android VM 分工一致，
     *  页面数据下次进入时重拉）。 */
    fun removeSongFromPlaylist(song: Song, playlistId: Long) {
        scope.launch(Dispatchers.IO) {
            runCatching { client.removeTrackFromPlaylist(playlistId, song.id) }
        }
        closeSongActions()
    }

    /** 我创建的歌单（Android groupPlaylists 的 Created 组：添加面板只列这组）。 */
    fun createdPlaylists(): List<Playlist> =
        PlaylistGrouping.group(myPlaylists, profile?.uid ?: 0L)[PlaylistGroup.Created] ?: emptyList()

    /** 「下一首播放」（Android vm.playNext）：插入当前下标之后，不打断播放。 */
    fun playNext(song: Song) {
        engine.insertNext(song)
        playerTick++
    }

    /** Playlist lookup across everything loaded so far (+ demo), for detail pages. */
    fun playlistById(id: Long): Playlist? =
        (recommend + myPlaylists + qqPlaylists + DemoData.playlists).firstOrNull { it.id == id }

    /** 启动检查更新的待展示提示（壳层读后消费；null = 无提示）。 */
    var launchUpdateNotice: String? by mutableStateOf(null)
        private set

    fun consumeLaunchUpdateNotice() {
        launchUpdateNotice = null
    }

    fun loadInitial() {
        scope.launch(Dispatchers.IO) {
            refreshLocalStats()
            // 启动检查更新（0148 销账差异 #30：设置项此前存而不用）：
            // 开关开时静默查一次 latest release，有新版才提示；失败
            // 静默（不打扰启动），手动检查在「我的 → 通用」里。
            if (settings.checkUpdateOnLaunch) {
                val latest = runCatching {
                    com.tokimusic.desktop.ui.screens.fetchLatestReleaseVersion()
                }.getOrNull()
                if (latest != null && latest != com.tokimusic.desktop.ui.screens.APP_VERSION) {
                    launchUpdateNotice = "发现新版本 $latest（当前 ${com.tokimusic.desktop.ui.screens.APP_VERSION}）"
                }
            }
            // 回顾瘦身（0148 ④）：距上次超过一周才把当前月之前的原始
            // 事件折进月度聚合（不变量见 PlayEventLog.compactIfDue）；
            // 之后刷新回顾月份表。本地歌曲表是文件存在性无关的纯记录，
            // 启动即读（扫描导入的增删在 LocalLibraryStore 内落盘）。
            runCatching {
                if (playEventLog.compactIfDue(System.currentTimeMillis(), settings.lastCompactMs)) {
                    settings.lastCompactMs = System.currentTimeMillis()
                }
            }
            refreshRetrospective()
            localSongs = localStore.songs()
            if (qqEnabled) refreshQqSession()
            // 源关闭时不连该源会话（Android 0120 第 9 项的连接层门控）：
            // 直接走本地路径（demo 是桌面专有的离线回退内容）。
            val session = if (neteaseEnabled) {
                runCatching { client.loginStatus() }.getOrNull()
            } else {
                null
            }
            if (session != null) {
                profile = session
                demoMode = false
                if (settings.firstLoginMs == 0L) {
                    settings.firstLoginMs = System.currentTimeMillis()
                }
                refreshLoggedIn(session.uid)
            } else {
                demoMode = true
                profile = null
                recommend = DemoData.playlists
                newSongs = DemoData.songs
                dailySongs = DemoData.songs
                myPlaylists = DemoData.playlists
                // 最近播放恒为本机记录（未登录也成立），不再用 demo 冒充。
                recentSongs = resolveLocalRecent()
            }
            // Anonymous recommend works without a login too; prefer real data when it loads.
            if (demoMode && neteaseEnabled) {
                runCatching { client.personalized(30) }.getOrNull()?.takeIf { it.isNotEmpty() }?.let {
                    recommend = it
                }
            }
        }
    }

    private suspend fun refreshLoggedIn(uid: Long) {
        runCatching { client.personalized(30) }.getOrNull()?.let { recommend = it }
        runCatching { client.newSongs() }.getOrNull()?.let { newSongs = it }
        runCatching { client.dailySongs() }.getOrNull()?.let { dailySongs = it }
        runCatching { client.userPlaylists(uid) }.getOrNull()?.let { myPlaylists = it }
        // 资料库（Android loadMine 的六路并行在桌面串行等价）：等级 /
        // 听歌排行（含估算时长）/ 喜欢全量 / 本地最近。
        runCatching { client.userLevel() }.getOrNull()?.let { neteaseLevel = it }
        runCatching { client.userRecord(uid, weekly = false) }.getOrNull()?.let { rec ->
            record = rec
            // 听歌时长是估算：Σ（时长 × 播放次数）/ 60000（UI 带「估算」徽章）。
            estimatedListeningMinutes = rec.sumOf { it.song.durationMs * it.playCount } / 60_000
        }
        refreshLikedSongs()
        recentSongs = resolveLocalRecent()
        refreshLocalStats()
    }

    fun onLoggedIn() {
        scope.launch(Dispatchers.IO) {
            val session = runCatching { client.loginStatus() }.getOrNull()
            if (session != null) {
                profile = session
                demoMode = false
                if (settings.firstLoginMs == 0L) {
                    settings.firstLoginMs = System.currentTimeMillis()
                }
                refreshLoggedIn(session.uid)
            }
            // 0148：登录从「我的」面板里发起，成功后就地刷新面板，
            // 不再切页（面板即我的页）。
        }
    }

    fun logout() {
        runCatching { client.clearSession() }
        profile = null
        demoMode = true
        recommend = DemoData.playlists
        myPlaylists = DemoData.playlists
        // 服务端资料库数据清掉；本地记录（事件 / 等级 / 时长 / 最近）
        // 不随退出登录清除（Android 口径——它们是本机数据）。
        likedSongs = emptyList()
        likedSongIds = emptySet()
        artists = emptyList()
        followedArtistIds = emptySet()
        followedArtistsLoaded = false
        songActions = null
        albums = emptyList()
        record = emptyList()
        neteaseLevel = null
        estimatedListeningMinutes = 0L
        loadedLibrarySections.clear()
        refreshRecentAsync()
        // 0148：退出登录同样就地刷新面板，不切页。
    }

    fun playSongs(songs: List<Song>, index: Int) {
        playSongs(songs, index, sourceKey = null, sourceName = null)
    }

    /** Play [songs] from [index], recording the queue's provenance (Android
     *  vm.play(..., sourceKey = "playlist:<id>") + the source name the queue
     *  view shows). Plain entry points pass no provenance and clear it. */
    fun playSongs(songs: List<Song>, index: Int, sourceKey: String?, sourceName: String?) {
        // 源关闭门控（Android songBlockedLabel 的动作侧）：点播的歌所属
        // 源已停用时不可播（0148 起按歌的源判定，此前只有网易云一源）；
        // 未登录的 demo 回退内容（网易云形）只受网易云开关约束。行侧
        // 置灰视觉未移植（SongRow 无 dimmed 参数，见 0141 差异清单）。
        val target = songs.getOrNull(index)
        if (target != null) {
            val blocked = when (target.source) {
                MusicSource.NETEASE -> profile != null && !neteaseEnabled
                MusicSource.QQ -> !qqEnabled
                MusicSource.YOUTUBEMUSIC -> !youtubeEnabled
                MusicSource.LOCAL -> false
            }
            if (blocked) return
        }
        queueSourceKey = sourceKey
        queueSourceName = sourceName
        engine.playQueue(songs, index)
        playerTick++
    }
}
