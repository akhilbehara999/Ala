package com.meld.discovery

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.LaunchedEffect
import com.metrolist.shared.ui.components.SongListItem
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.metrolist.android.LocalMiniPlayerBottomInset
import com.metrolist.android.playback.LocalPlayerConnection
import com.metrolist.android.ui.component.tabContentTopPadding
import com.metrolist.android.ui.screens.HomeItemMenu
import com.metrolist.android.ui.utils.playSong
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.ala_all_languages
import com.metrolist.shared.generated.resources.ala_browse_languages
import com.metrolist.shared.generated.resources.ala_language_no_songs
import com.metrolist.shared.generated.resources.ala_language_search
import com.metrolist.shared.generated.resources.ala_latest_albums
import com.metrolist.shared.generated.resources.ala_no_languages
import com.metrolist.shared.generated.resources.ala_popular_in_india
import com.metrolist.shared.generated.resources.ala_recent_languages
import com.metrolist.shared.generated.resources.ala_recommended_language
import com.metrolist.shared.generated.resources.ala_trending_in_india
import com.metrolist.shared.generated.resources.ala_trending_tracks
import com.metrolist.shared.generated.resources.error_occurred
import com.metrolist.shared.generated.resources.new_releases
import com.metrolist.shared.generated.resources.try_again
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.settings.BlockedContent
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.YTGridItem
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.navigation.LocalRootContentActive
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

@Composable
internal fun IndianMusicShelves(
    refreshCount: Int,
    onItemClick: (YTItem) -> Unit,
    onShowMenu: (YTItem) -> Unit,
) {
    val database: MusicDatabase = koinInject()
    val recentEvents by remember(database) { database.dao().recentEventsForMusicDiscovery() }
        .collectAsStateWithLifecycle(emptyList())
    val discoveredJson = Settings.shared.alaDiscoveredSongLanguages
    val preferred by produceState<IndianMusicLanguage?>(null, recentEvents, discoveredJson) {
        value =
            withContext(Dispatchers.Default) {
                IndianMusic.preferredLanguage(recentEvents, IndianMusic.discoveredSongLanguages())
            }
    }
    val chart by produceState<IndiaChart?>(null, refreshCount) {
        value = withContext(Dispatchers.IO) { IndianMusic.attempt { IndianMusic.indiaChart(forceRefresh = refreshCount > 0) } }
    }
    val personalized by produceState<List<SongItem>>(emptyList(), preferred, refreshCount) {
        value = emptyList()
        preferred?.let { language ->
            value = withContext(Dispatchers.IO) { IndianMusic.attempt { IndianMusic.languageSongs(language) }.orEmpty() }
        }
    }
    Column {
        chart?.let {
            IndianSongShelf(
                title = stringResource(if (it.isChart) Res.string.ala_trending_in_india else Res.string.ala_popular_in_india),
                songs = BlockedContent.filterSongs(it.songs),
                onItemClick = onItemClick,
                onShowMenu = onShowMenu,
            )
        }
        preferred?.let { language ->
            IndianSongShelf(
                title = stringResource(Res.string.ala_recommended_language, language.name),
                songs = BlockedContent.filterSongs(personalized),
                onItemClick = onItemClick,
                onShowMenu = onShowMenu,
            )
        }
    }
}

@Composable
private fun IndianSongShelf(
    title: String,
    songs: List<SongItem>,
    onItemClick: (YTItem) -> Unit,
    onShowMenu: (YTItem) -> Unit,
) {
    if (songs.isEmpty()) return
    Text(
        title,
        style = MaterialTheme.typography.titleLarge,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
    )
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(songs.take(20), key = { it.id }) { song ->
            YTGridItem(
                item = song,
                imageSize = 140.dp,
                squareArtwork = true,
                onClick = { onItemClick(song) },
                onShowMenu = onShowMenu,
            )
        }
    }
}

@Composable
internal fun LanguagesScreen(
    onNavigateToAlbum: (String) -> Unit,
    onNavigateToArtist: (String) -> Unit,
) {
    var selectedCode by rememberSaveable { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    val selected = indianMusicLanguages.find { it.code == selectedCode }
    val player = LocalPlayerConnection.current
    val scope = rememberCoroutineScope()
    var menuSong by remember { mutableStateOf<YTItem?>(null) }
    val padding =
        PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = tabContentTopPadding(),
            bottom = LocalMiniPlayerBottomInset.current + 16.dp,
        )
    val active = LocalRootContentActive.current
    BackHandler(enabled = active && selected != null) {
        selectedCode = null
    }

    val languageListState = rememberLazyListState()
    AnimatedContent(targetState = selected, transitionSpec = {
        val direction = if (targetState == null) -1 else 1
        (slideInHorizontally(tween(220)) { direction * it / 9 } + fadeIn(tween(180))) togetherWith fadeOut(tween(100))
    }, label = "Language navigation") { languagePage ->
        if (languagePage == null) {
            val recents = Settings.shared.alaRecentLanguages.split(',')
            val matches =
                indianMusicLanguages.filter {
                    it.name.contains(query.trim(), ignoreCase = true) || it.nativeName.contains(query.trim(), ignoreCase = true)
                }
            val recentLanguages =
                if (query.isBlank()) {
                    recents.mapNotNull { code ->
                        matches.find { it.code == code }
                    }
                } else {
                    emptyList()
                }

            fun openLanguage(language: IndianMusicLanguage) {
                Settings.shared.alaRecentLanguages =
                    (listOf(language.code) + recents.filter { it.isNotBlank() && it != language.code }).take(5).joinToString(",")
                query = ""
                selectedCode = language.code
            }
            LazyColumn(state = languageListState, modifier = Modifier.fillMaxSize(), contentPadding = padding) {
                item {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                        label = { Text(stringResource(Res.string.ala_language_search)) },
                        singleLine = true,
                    )
                }
                if (recentLanguages.isNotEmpty()) {
                    item { LanguageHeading(stringResource(Res.string.ala_recent_languages)) }
                    items(recentLanguages, key = { "recent-${it.code}" }) { language ->
                        LanguageRow(language) { openLanguage(language) }
                    }
                }
                if (matches.isNotEmpty()) {
                    item { LanguageHeading(stringResource(Res.string.ala_all_languages)) }
                    items(matches, key = { it.code }) { language ->
                        LanguageRow(language) { openLanguage(language) }
                    }
                } else {
                    item { LanguageHeading(stringResource(Res.string.ala_no_languages)) }
                }
            }
        } else {
            var tracks by remember(languagePage) { mutableStateOf(emptyList<SongItem>()) }
            var attempts by remember(languagePage) { mutableIntStateOf(0) }
            var failed by remember(languagePage) { mutableStateOf(false) }
            var loading by remember(languagePage) { mutableStateOf(true) }
            LaunchedEffect(languagePage, attempts) {
                loading = true
                failed = false
                kotlinx.coroutines.delay(240)
                failed = IndianMusic.attempt {
                    withContext(Dispatchers.IO) {
                        IndianMusic.trendingSongs(languagePage) { tracks = it }
                    }
                } == null
                loading = false
            }
            val queue = BlockedContent.filterSongs(tracks)
            LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = padding) {
                item {
                    TextButton(onClick = { selectedCode = null }) {
                        Text(stringResource(Res.string.ala_browse_languages))
                    }
                    LanguageHeading(languagePage.nativeName + " · " + languagePage.name)
                }
                items(LanguageSection.entries, key = { it.name }) { section ->
                    var retry by remember { mutableIntStateOf(0) }
                    val result by produceState<Result<List<YTItem>>?>(null, languagePage, section, retry) {
                        value = null
                        val items =
                            IndianMusic.attempt {
                                withContext(Dispatchers.IO) { IndianMusic.languageShelf(languagePage, section) }
                            }
                        value = items?.let { Result.success(it) } ?: Result.failure(IllegalStateException())
                    }
                    LanguageHeading(
                        stringResource(
                            when (section) {
                                LanguageSection.TRENDING -> Res.string.ala_trending_tracks
                                LanguageSection.SONGS -> Res.string.new_releases
                                LanguageSection.ALBUMS -> Res.string.ala_latest_albums
                            },
                        ),
                    )
                    val cards = BlockedContent.filterItems(result?.getOrNull().orEmpty())
                    when {
                        result == null -> {
                            Box(Modifier.heightIn(min = 196.dp)) { CircularProgressIndicator(Modifier.padding(16.dp)) }
                        }

                        result?.isFailure == true -> {
                            TextButton(onClick = { retry++ }) { Text(stringResource(Res.string.try_again)) }
                        }

                        cards.isEmpty() -> {
                            Text(stringResource(Res.string.ala_language_no_songs))
                        }

                        else -> {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(cards, key = { it.id }) { card ->
                                    YTGridItem(
                                        item = card,
                                        imageSize = 140.dp,
                                        squareArtwork = true,
                                        onClick = {
                                            when (card) {
                                                is AlbumItem -> onNavigateToAlbum(card.id)
                                                is SongItem -> playSong(card, player, scope, cards.filterIsInstance<SongItem>())
                                                else -> Unit
                                            }
                                        },
                                        onShowMenu = { menuSong = it },
                                    )
                                }
                            }
                        }
                    }
                }
                item {
                    LanguageHeading("Top 100 · " + stringResource(Res.string.ala_trending_tracks))
                }
                itemsIndexed(queue, key = { _, song -> "rank-${song.id}" }) { index, song ->
                    SongListItem(
                        song = song,
                        index = index,
                        onClick = { playSong(song, player, scope, queue) },
                        onShowMenu = { menuSong = song },
                        onArtistClick = onNavigateToArtist,
                        onAlbumClick = onNavigateToAlbum,
                    )
                }
                item {
                    when {
                        loading -> CircularProgressIndicator(Modifier.padding(16.dp))
                        failed -> TextButton(onClick = { attempts++ }) { Text(stringResource(Res.string.try_again)) }
                        queue.isEmpty() -> Text(stringResource(Res.string.ala_language_no_songs))
                        else -> Unit
                    }
                }
            }
        }
    }
    HomeItemMenu(
        selectedItem = menuSong,
        onDismiss = { menuSong = null },
        onNavigateToAlbum = onNavigateToAlbum,
        onNavigateToArtist = onNavigateToArtist,
        onNavigateToPodcast = {},
        onSongMetadataUpdated = {},
        active = active,
    )
}

@Composable
private fun LanguageHeading(title: String) {
    Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(vertical = 12.dp))
}

@Composable
private fun LanguageRow(
    language: IndianMusicLanguage,
    onClick: () -> Unit,
) {
    ListItem(
        modifier = Modifier.clickable(onClick = onClick),
        headlineContent = { Text(language.name) },
        supportingContent = { Text(language.nativeName) },
        leadingContent = { Icon(MetrolistIcons.Outlined.Language, contentDescription = null) },
    )
}
