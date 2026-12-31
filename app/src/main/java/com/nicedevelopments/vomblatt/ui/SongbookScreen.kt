package com.nicedevelopments.vomblatt.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.LibraryBooks
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nicedevelopments.vomblatt.R
import com.nicedevelopments.vomblatt.data.Song
import com.nicedevelopments.vomblatt.data.Songbook
import com.nicedevelopments.vomblatt.ui.theme.LocalInk
import com.nicedevelopments.vomblatt.ui.theme.Type
import kotlinx.coroutines.launch

/** Suche, Bereich und Stelle in der Liste – bleiben stehen, während man ein Lied spielt. */
class SongbookState(val chips: LazyListState) {
    var query by mutableStateOf("")
    /** Bereiche nebeneinander, null = alle. */
    var areas by mutableStateOf(listOf<String?>(null))
    val pager = PagerState { areas.size }
    /** Trefferliste der Suche. */
    val hits = LazyListState()
    private val lists = HashMap<String?, LazyListState>()
    fun list(area: String?) = lists.getOrPut(area) { LazyListState() }
}

@Composable
fun rememberSongbookState(): SongbookState {
    val chips = rememberLazyListState()
    return remember { SongbookState(chips) }
}

private fun areaName(area: String): Int = when (area) {
    "rock" -> R.string.songs_rock
    "folk" -> R.string.songs_folk
    "jazz" -> R.string.songs_jazz
    "ragtime" -> R.string.songs_ragtime
    "latin" -> R.string.songs_latin
    "celtic" -> R.string.songs_celtic
    "gospel" -> R.string.songs_gospel
    "classic" -> R.string.songs_classic
    "world" -> R.string.songs_world
    else -> R.string.songs_xmas
}

/** Eintrag in der Bibliothek, führt ins Liederbuch. */
@Composable
internal fun SongbookCard(count: Int, onClick: () -> Unit) {
    val ink = LocalInk.current
    Row(
        Modifier.fillMaxWidth().padding(bottom = 14.dp).lifted(RoundedCornerShape(18.dp)).clip(RoundedCornerShape(18.dp)).background(ink.surface)
            .clickable(role = Role.Button, onClick = onClick).heightIn(min = 68.dp).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(ink.accentSoft), contentAlignment = Alignment.Center) {
            Icon(Icons.AutoMirrored.Outlined.LibraryBooks, null, tint = ink.accentText)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.songbook), style = Type.item, color = ink.ink)
            Text(pluralStringResource(R.plurals.songs, count, count), style = Type.label, color = ink.ink2)
        }
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = ink.ink3)
    }
}

@Composable
fun SongbookScreen(songs: List<Song>, state: SongbookState, /** Ohne Premium: Lieder, von denen es nur eine Hörprobe gibt, stehen für sich unter den anderen. */ locked: Boolean, onBack: () -> Unit, onOpen: (Song) -> Unit) {
    val ink = LocalInk.current
    val focus = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    remember(songs) { state.areas = listOf<String?>(null) + Songbook.AREAS.filter { a -> songs.any { it.area == a } } }
    // gesucht wird im ganzen Liederbuch
    val found = remember(songs, state.query) {
        val q = plain(state.query.trim())
        if (q.isEmpty()) emptyList() else songs.filter { q in plain(it.title) || q in plain(it.credit) }
    }
    // der gewählte Bereich bleibt oben zu sehen, auch beim Wischen
    LaunchedEffect(state.pager.targetPage) {
        val row = state.chips.layoutInfo; val at = row.visibleItemsInfo.firstOrNull { it.index == state.pager.targetPage }
        if (at == null || at.offset < 0 || at.offset + at.size > row.viewportEndOffset - row.afterContentPadding) state.chips.animateScrollToItem(state.pager.targetPage, -row.viewportEndOffset / 4)
    }
    androidx.activity.compose.BackHandler(state.query.isNotEmpty()) { state.query = ""; focus.clearFocus() }
    Column(Modifier.fillMaxSize().background(ink.bg).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconAction(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back), onBack)
            Text(stringResource(R.string.songbook), style = Type.title, color = ink.ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(start = 4.dp).semantics { heading() })
        }
        Box(Modifier.padding(horizontal = 20.dp)) { SearchField(state.query, { state.query = it; scope.launch { state.hits.scrollToItem(0) } }) { focus.clearFocus() } }
        if (state.query.isBlank()) LazyRow(
            Modifier.fillMaxWidth().padding(bottom = 6.dp), state.chips,
            contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            itemsIndexed(state.areas) { i, a ->
                val on = state.pager.targetPage == i
                Box(
                    Modifier.clip(RoundedCornerShape(22.dp)).background(if (on) ink.ink else ink.surface)
                        .selectable(on, role = Role.Tab) { focus.clearFocus(); scope.launch { state.pager.animateScrollToPage(i) } }.heightIn(min = 44.dp).padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center,
                ) { Text(stringResource(if (a == null) R.string.songs_all else areaName(a)), style = Type.label, color = if (on) ink.bg else ink.ink, maxLines = 1) }
            }
        }
        if (state.query.isBlank()) HorizontalPager(state.pager, Modifier.weight(1f).fillMaxWidth(), verticalAlignment = Alignment.Top, key = { state.areas[it] ?: "" }) { page ->
            val area = state.areas[page]
            SongList(remember(songs, area) { if (area == null) songs else songs.filter { it.area == area } }, state.list(area), locked, Modifier.fillMaxSize()) { focus.clearFocus(); onOpen(it) }
        } else SongList(found, state.hits, locked, Modifier.weight(1f).fillMaxWidth()) { focus.clearFocus(); onOpen(it) }
    }
}

@Composable
private fun SongList(songs: List<Song>, list: LazyListState, locked: Boolean, modifier: Modifier, onOpen: (Song) -> Unit) {
    val ink = LocalInk.current
    val all = remember(songs, locked) { Songbook.freeFirst(songs, locked) }
    val free = remember(all, locked) { if (locked) all.takeWhile { it.hear == null } else all }
    LazyColumn(
        modifier, list,
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()),
    ) {
        if (songs.isEmpty()) item { Text(stringResource(R.string.no_results), style = Type.body, color = ink.ink2, modifier = Modifier.padding(top = 24.dp)) }
        items(free, key = { it.id }) { SongRow(it, onOpen) }
        if (free.size < all.size) {
            item(key = "premium") {
                Row(Modifier.padding(start = 4.dp, top = if (free.isEmpty()) 4.dp else 22.dp, bottom = 8.dp).semantics(mergeDescendants = true) { heading() }, verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Lock, null, tint = ink.ink2, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(7.dp))
                    Text(stringResource(R.string.pro_title), style = Type.label, color = ink.ink2)
                }
            }
            items(all.drop(free.size), key = { it.id }) { SongRow(it, onOpen) }
        }
    }
}

@Composable
private fun SongRow(s: Song, onOpen: (Song) -> Unit) {
    val ink = LocalInk.current
            Row(
                Modifier.fillMaxWidth().padding(vertical = 4.dp).lifted(RoundedCornerShape(14.dp), 2.dp).clip(RoundedCornerShape(14.dp)).background(ink.surface)
                    .clickable(role = Role.Button) { onOpen(s) }.heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(s.title, style = Type.item, color = if (s.fresh && com.nicedevelopments.vomblatt.BuildConfig.DEBUG) ink.warn else ink.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (s.credit.isNotEmpty()) Text(s.credit, style = Type.label, color = ink.ink2, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
}
