package com.meld.discovery

import com.metrolist.innertubex.InnerTube
import com.metrolist.shared.api.YouTubeRepository
import com.metrolist.shared.db.entities.EventWithSong
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.SearchFilter
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.model.isNonMusicalVideo
import com.metrolist.shared.model.isPodcast
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.GlobalYouTube
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.lang.Character.UnicodeScript

internal data class IndianMusicLanguage(
    val code: String,
    val name: String,
    val nativeName: String,
    val script: UnicodeScript? = null,
)

// Music catalog choices, independent of the languages used to translate the UI.
internal val indianMusicLanguages =
    listOf(
        IndianMusicLanguage("as", "Assamese", "অসমীয়া"),
        IndianMusicLanguage("bn", "Bengali", "বাংলা"),
        IndianMusicLanguage("bho", "Bhojpuri", "भोजपुरी"),
        IndianMusicLanguage("brx", "Bodo", "बड़ो"),
        IndianMusicLanguage("doi", "Dogri", "डोगरी"),
        IndianMusicLanguage("gu", "Gujarati", "ગુજરાતી", UnicodeScript.GUJARATI),
        IndianMusicLanguage("bgc", "Haryanvi", "हरियाणवी"),
        IndianMusicLanguage("hi", "Hindi", "हिन्दी"),
        IndianMusicLanguage("kn", "Kannada", "ಕನ್ನಡ", UnicodeScript.KANNADA),
        IndianMusicLanguage("ks", "Kashmiri", "کٲشُر"),
        IndianMusicLanguage("kok", "Konkani", "कोंकणी"),
        IndianMusicLanguage("mai", "Maithili", "मैथिली"),
        IndianMusicLanguage("ml", "Malayalam", "മലയാളം", UnicodeScript.MALAYALAM),
        IndianMusicLanguage("mni", "Manipuri", "ꯃꯤꯇꯩ ꯂꯣꯟ", UnicodeScript.MEETEI_MAYEK),
        IndianMusicLanguage("mr", "Marathi", "मराठी"),
        IndianMusicLanguage("lus", "Mizo", "Mizo ṭawng"),
        IndianMusicLanguage("ne", "Nepali", "नेपाली"),
        IndianMusicLanguage("or", "Odia", "ଓଡ଼ିଆ", UnicodeScript.ORIYA),
        IndianMusicLanguage("pa", "Punjabi", "ਪੰਜਾਬੀ", UnicodeScript.GURMUKHI),
        IndianMusicLanguage("raj", "Rajasthani", "राजस्थानी"),
        IndianMusicLanguage("sa", "Sanskrit", "संस्कृतम्"),
        IndianMusicLanguage("sat", "Santali", "ᱥᱟᱱᱛᱟᱲᱤ", UnicodeScript.OL_CHIKI),
        IndianMusicLanguage("sd", "Sindhi", "سنڌي"),
        IndianMusicLanguage("ta", "Tamil", "தமிழ்", UnicodeScript.TAMIL),
        IndianMusicLanguage("te", "Telugu", "తెలుగు", UnicodeScript.TELUGU),
        IndianMusicLanguage("tcy", "Tulu", "ತುಳು"),
        IndianMusicLanguage("ur", "Urdu", "اردو"),
    )

internal data class IndiaChart(
    val songs: List<SongItem>,
    val isChart: Boolean,
)

internal enum class LanguageSection { TRENDING, SONGS, ALBUMS }

internal object IndianMusic {
    private val repository by lazy {
        val innerTube = InnerTube(GlobalYouTube.client)
        innerTube.locale = GlobalYouTube.innerTube.locale.copy(gl = "IN")
        innerTube.regionOverrideActive = true
        YouTubeRepository(innerTube)
    }

    private var chartCache: Pair<Long, IndiaChart>? = null

    suspend fun indiaChart(forceRefresh: Boolean): IndiaChart {
        if (!forceRefresh) {
            chartCache?.let { (expiresAt, chart) ->
                if (System.currentTimeMillis() < expiresAt) return chart
            }
        }
        val items =
            attempt {
                repository.getHomePageData(browseId = "FEmusic_charts", setLogin = false).sections.flatMap { it.items }
            }.orEmpty()
        val songs = items.filterIsInstance<SongItem>().musicSongs()
        val chartSongs =
            songs.ifEmpty {
                items
                    .filterIsInstance<PlaylistItem>()
                    .take(4)
                    .firstNotNullOfOrNull { playlist ->
                        if (!playlist.title.contains("India", ignoreCase = true)) {
                            null
                        } else {
                            attempt { repository.getPlaylistPageData(playlist.id).songs.musicSongs() }
                                ?.takeIf { it.isNotEmpty() }
                        }
                    }.orEmpty()
            }
        val chart =
            if (chartSongs.isNotEmpty()) {
                IndiaChart(chartSongs, isChart = true)
            } else {
                val regional =
                    listOf("hi", "te", "ta", "pa", "ml").mapNotNull { code ->
                        indianMusicLanguages.find { it.code == code }
                    }
                val groups =
                    coroutineScope {
                        regional
                            .map { language ->
                                async { attempt { languageSongs(language) }.orEmpty().take(5) }
                            }.awaitAll()
                    }
                IndiaChart((0 until 5).flatMap { index -> groups.mapNotNull { it.getOrNull(index) } }.musicSongs(), isChart = false)
            }
        if (chart.songs.isNotEmpty()) {
            val maxAge = if (chart.isChart) 30 * 60_000L else 5 * 60_000L
            chartCache = (System.currentTimeMillis() + maxAge) to chart
        }
        return chart.takeIf { it.songs.isNotEmpty() } ?: chartCache?.second ?: chart
    }

    private val shelves = android.util.LruCache<String, Pair<Long, List<YTItem>>>(48)

    suspend fun languageShelf(
        language: IndianMusicLanguage,
        section: LanguageSection,
    ): List<YTItem> {
        val key = "${language.code}/${section.name}"
        shelves.get(key)?.let { (time, items) ->
            if (android.os.SystemClock.elapsedRealtime() - time < 15 * 60_000L) return items
        }
        val year =
            java.util.Calendar
                .getInstance()
                .get(java.util.Calendar.YEAR)
        val terms =
            when (section) {
                LanguageSection.TRENDING -> "viral trending songs"
                LanguageSection.SONGS -> "new songs $year"
                LanguageSection.ALBUMS -> "new albums $year"
            }
        val results =
            repository
                .searchFiltered(
                    query = "${language.name} $terms ${language.nativeName}",
                    filter = if (section == LanguageSection.ALBUMS) SearchFilter.ALBUM else SearchFilter.SONG,
                    allowOfflineFallback = false,
                ).items
        val items =
            if (section == LanguageSection.ALBUMS) {
                results.filterIsInstance<AlbumItem>().distinctBy { it.id }.sortedByDescending { it.year?.toIntOrNull() }
            } else {
                results.filterIsInstance<SongItem>().musicSongs().also { rememberSongs(language, it) }
            }
        if (items.isNotEmpty()) shelves.put(key, android.os.SystemClock.elapsedRealtime() to items)
        return items
    }

    suspend fun trendingSongs(language: IndianMusicLanguage, publish: (List<SongItem>) -> Unit) {
        val key = "${language.code}/100"
        shelves.get(key)?.let { (time, items) ->
            if (android.os.SystemClock.elapsedRealtime() - time < 15 * 60_000L) {
                publish(items.filterIsInstance<SongItem>())
                return
            }
        }
        val songs = linkedMapOf<String, SongItem>()
        for (terms in listOf("viral trending songs", "top hits", "popular music")) {
            val seen = mutableSetOf<String?>()
            var token: String? = null
            while (seen.size < 8 && seen.add(token)) {
                val page = repository.searchFiltered(
                    query = "${language.name} $terms ${language.nativeName}",
                    filter = SearchFilter.SONG,
                    continuation = token,
                    allowOfflineFallback = false,
                )
                check(!page.onlineSearchFailed)
                val before = songs.size
                for (song in page.items.filterIsInstance<SongItem>().musicSongs()) {
                    songs.putIfAbsent(song.id, song)
                    if (songs.size == 100) break
                }
                if (before != songs.size) publish(songs.values.toList())
                if (songs.size == 100 || before == songs.size) break
                token = page.continuation ?: break
            }
            if (songs.size == 100) break
        }
        if (songs.isNotEmpty()) {
            val tracks = songs.values.toList()
            rememberSongs(language, tracks)
            shelves.put(key, android.os.SystemClock.elapsedRealtime() to tracks)
        }
    }

    suspend fun languageSongs(language: IndianMusicLanguage): List<SongItem> =
        languageShelf(language, LanguageSection.TRENDING).filterIsInstance<SongItem>()

    @Synchronized
    private fun rememberSongs(
        language: IndianMusicLanguage,
        songs: List<SongItem>,
    ) {
        if (songs.isNotEmpty()) {
            val discovered = discoveredSongLanguages().toMutableMap()
            songs.forEach { song ->
                val key = song.id
                val existing = discovered[key]
                discovered.remove(key)
                discovered[key] =
                    when {
                        existing == null || existing == language.code -> language.code
                        else -> ""
                    }
            }
            Settings.shared.alaDiscoveredSongLanguages =
                Json.encodeToString(
                    discovered.entries
                        .toList()
                        .takeLast(1200)
                        .associate { it.toPair() },
                )
        }
    }

    fun preferredLanguage(
        events: List<EventWithSong>,
        discovered: Map<String, String>,
    ): IndianMusicLanguage? {
        val playsByLanguage =
            events
                .asSequence()
                .filter { it.event.playTime > 0 }
                .mapNotNull { entry ->
                    val title =
                        entry.songs
                            .lastOrNull()
                            ?.song
                            ?.title
                            .orEmpty()
                    val scriptMatch =
                        indianMusicLanguages.firstOrNull { language ->
                            language.script?.let { script -> title.any { UnicodeScript.of(it.code) == script } } == true
                        }
                    discovered[entry.event.songId]?.takeIf { it.isNotEmpty() }
                        ?: scriptMatch?.code
                }.groupingBy { it }
                .eachCount()
        val mostPlayed = playsByLanguage.maxByOrNull { it.value }?.takeIf { it.value >= 2 }?.key
        return indianMusicLanguages.find { it.code == mostPlayed }
    }

    fun discoveredSongLanguages(): Map<String, String> =
        runCatching { Json.decodeFromString<Map<String, String>>(Settings.shared.alaDiscoveredSongLanguages) }.getOrDefault(emptyMap())

    private fun List<SongItem>.musicSongs(): List<SongItem> =
        filterNot { it.isPodcast || it.isNonMusicalVideo || it.isUnavailable }.distinctBy { it.id }

    suspend fun <T> attempt(block: suspend () -> T): T? =
        try {
            block()
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            null
        }
}
