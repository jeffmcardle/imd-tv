package org.imdtv.iptvtv.ui.live

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import org.imdtv.iptvtv.R
import org.imdtv.iptvtv.data.catalogue.displayName
import org.imdtv.iptvtv.data.db.ChannelEntity
import org.imdtv.iptvtv.data.repo.GuideProgramme
import org.imdtv.iptvtv.ui.ChannelLogo
import org.imdtv.iptvtv.ui.FocusBox
import org.imdtv.iptvtv.ui.onLongOk
import org.imdtv.iptvtv.ui.sports.sportsBackground
import org.imdtv.iptvtv.ui.theme.LocalTheme
import org.imdtv.iptvtv.ui.theme.glass

private const val COLS = 4
/** Channels whose programmes are looked up together, a few screens' worth. */
private const val CHUNK = 40

/**
 * Appearance › Live TV › Channel Tiles: the category list on the left, its channels as big tiles (logo, name, what's on).
 * No preview: OK plays full screen. Hold OK, typed numbers and the category list work as in the guide.
 */
@Composable
fun TileGuideScreen(vm: LiveViewModel, nav: @Composable () -> Unit, onFullScreen: (ChannelEntity) -> Unit, menuFocus: FocusRequester, pingMs: Int? = null) {
    val state = remember { GuideState(vm, 0, LazyListState(), false, previews = false) }
    val entry by vm.entry.collectAsState()
    val channels by vm.channels.collectAsState()
    val rail by vm.rail.collectAsState()
    val now by vm.now.collectAsState()
    val strip by vm.strip.collectAsState()
    val logoSource by vm.logoSource.collectAsState()
    val colors = LocalTheme.current.colors
    val grid = rememberLazyGridState()
    LaunchedEffect(vm.openRail) { if (vm.openRail) { vm.openRail = false; state.railOpen = true } }

    suspend fun show(i: Int) { state.focusIndex = i; grid.scrollToItem((i - COLS).coerceAtLeast(0)); state.refocus() }
    // A category opened, or back from full screen: on the channel watched, else the first.
    LaunchedEffect(entry?.key) { show(Timeline.rowFor(vm.listing.first { it.first == entry?.key }.second.map { it.id }, vm.focused.value?.id)) }
    LaunchedEffect(Unit) { vm.jumps.collectLatest { ch ->
        val ids = vm.listing.first { l -> l.first == vm.entry.value?.key && l.second.any { it.id == ch.id } }.second.map { it.id }
        state.heldFocus = null; show(ids.indexOf(ch.id))
    } }
    LaunchedEffect(channels) { if (state.refocusOnChange) { state.refocusOnChange = false; state.focusIndex = state.focusIndex.coerceIn(0, (channels.size - 1).coerceAtLeast(0)); state.refocus() } }
    LaunchedEffect(state.refocusTick, channels.isNotEmpty(), state.railOpen) {
        withFrameNanos { }
        runCatching {
            val held = state.heldFocus
            if (state.railOpen) state.railFocus.requestFocus() else if (held != null) held.requestFocus() else if (channels.isNotEmpty()) state.rowFocus.requestFocus()
        }
    }

    // What's on, for the part of the list on screen: a category can hold thousands.
    val onNow = remember(entry?.key) { mutableStateMapOf<Long, GuideProgramme>() }
    val chunk by remember { derivedStateOf { grid.firstVisibleItemIndex / CHUNK } }
    LaunchedEffect(channels, chunk, now) {
        vm.programmesNow(channels.drop(chunk * CHUNK).take(CHUNK * 2)).forEach { (id, l) -> l.firstOrNull { it.start <= now && now < it.stop }.let { if (it == null) onNow.remove(id) else onNow[id] = it } }
    }

    Box(Modifier.fillMaxSize().sportsBackground()) {
        Box(Modifier.padding(start = 24.dp, top = 22.dp)) { nav() }
        if (rail?.isEmpty() == true) Text(stringResource(if (vm.hasChannels.collectAsState().value) R.string.live_all_hidden else R.string.live_no_channels), fontSize = 16.sp, color = Color.White, modifier = Modifier.padding(start = 310.dp, top = 200.dp))
        Text(entry?.titleText().orEmpty() + (pingMs?.let { "   " + org.imdtv.iptvtv.ui.pingLabel(it) } ?: ""), fontSize = 13.sp, color = colors.muted, maxLines = 1, modifier = Modifier.padding(start = 312.dp, top = 76.dp))
        LazyVerticalGrid(GridCells.Fixed(COLS), Modifier.backOpensRail(vm, state).padding(start = 304.dp, top = 94.dp).fillMaxSize(), grid,
            contentPadding = PaddingValues(start = 8.dp, top = 6.dp, end = 24.dp, bottom = 24.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            itemsIndexed(channels, key = { _, ch -> ch.id }) { i, ch ->
                ChannelTile(ch, ch.displayName(strip), onNow[ch.id], now, logoSource, (if (i == state.focusIndex) Modifier.focusRequester(state.rowFocus) else Modifier).onPreviewKeyEvent { e ->
                    // A held Left stops at the first column; a fresh one goes to the categories.
                    if (vm.numberKey(e, false)) true
                    else if (e.key != Key.DirectionLeft || i % COLS != 0) false
                    else { if (e.type == KeyEventType.KeyDown && e.nativeKeyEvent.repeatCount == 0) state.railOpen = true; true }
                }.onLongOk { state.focusIndex = i; state.menu = GuideMenu.Channel(ch) }, onFocused = { vm.focused.value = ch; state.focusIndex = i }) { state.onOk(ch, onFullScreen) }
            }
        }
        CategoryRail(vm, state, menuFocus, Modifier.padding(start = 24.dp, top = 80.dp, bottom = 12.dp), docked = true)
        GuideMenus(vm, state)
    }
}

@Composable
private fun ChannelTile(ch: ChannelEntity, name: String, p: GuideProgramme?, now: Long, logos: List<org.imdtv.iptvtv.data.settings.LogoKind>, modifier: Modifier, onFocused: () -> Unit, onClick: () -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    FocusBox(onClick = onClick, onFocused = onFocused, modifier = modifier) { f ->
        Column(Modifier.fillMaxWidth().clip(shape).glass(shape, blur = false).background(if (f) Color.White else Color(0x26FFFFFF)).border(1.dp, if (f) Color.White else Color(0x33FFFFFF), shape).padding(10.dp)) {
            // The logo keeps its dark backing on a highlighted tile: many are white.
            Box(Modifier.fillMaxWidth().height(66.dp).clip(RoundedCornerShape(6.dp)).background(Color(if (f) 0xE61B2244 else 0x331B2244)).padding(6.dp)) { ChannelLogo(ch, logos, Modifier.fillMaxSize()) }
            val fg = if (f) Color.Black else Color.White
            // With no programme to show, a long name has both lines.
            // Sport: a line for who plays, on every tile so they stay the same height.
            val matchups = org.imdtv.iptvtv.ui.LocalSportsMatchups.current
            Column(Modifier.padding(top = 6.dp).height(if (matchups) 52.dp else 36.dp)) {
                Text(name, fontSize = 15.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold, color = fg, maxLines = if (p == null) 2 else 1, overflow = if (f && p != null) TextOverflow.Clip else TextOverflow.Ellipsis,
                    modifier = if (f && p != null) Modifier.marquee(3) else Modifier)
                if (p != null) Text(p.title, fontSize = 12.sp, lineHeight = 16.sp, color = fg.copy(alpha = .75f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (matchups) p?.matchup?.let { Text(it, fontSize = 12.sp, lineHeight = 16.sp, color = fg.copy(alpha = .75f), maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
            Box(Modifier.padding(top = 4.dp).fillMaxWidth().height(3.dp).background(if (p == null) Color.Transparent else fg.copy(alpha = .2f))) {
                if (p != null) Box(Modifier.fillMaxWidth(org.imdtv.iptvtv.ui.home.progressOf(p, now)).height(3.dp).background(fg))
            }
        }
    }
}
