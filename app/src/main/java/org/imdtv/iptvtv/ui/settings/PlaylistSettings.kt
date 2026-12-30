package org.imdtv.iptvtv.ui.settings

import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.launch
import org.imdtv.iptvtv.R

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import org.imdtv.iptvtv.data.db.ProviderEntity
import org.imdtv.iptvtv.data.db.ProviderType
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import org.imdtv.iptvtv.ui.onLongOk
import org.imdtv.iptvtv.ui.onSwipe
import org.imdtv.iptvtv.ui.use24Hour

private val time get() = DateTimeFormatter.ofPattern(org.imdtv.iptvtv.ui.clock12Pattern(), Locale.UK)
private val dayTime get() = DateTimeFormatter.ofPattern("d MMM, " + org.imdtv.iptvtv.ui.clock12Pattern(), org.imdtv.iptvtv.ui.namesLocale)
private val time24 = DateTimeFormatter.ofPattern("HH:mm", Locale.UK)
private val dayTime24 get() = DateTimeFormatter.ofPattern("d MMM, HH:mm", org.imdtv.iptvtv.ui.namesLocale)

@Composable
fun updatedLabel(lastSync: Long?): String {
    val t = Instant.ofEpochMilli(lastSync ?: return stringResource(R.string.set_a_not_updated_yet)).atZone(ZoneId.systemDefault())
    return stringResource(R.string.set_a_updated_at, (if (t.toLocalDate() == LocalDate.now()) (if (use24Hour) time24 else time) else (if (use24Hour) dayTime24 else dayTime)).format(t).lowercase(Locale.UK))
}

private fun ProviderEntity.typeLabel() = when (type) { ProviderType.XTREAM -> "Xtream"; ProviderType.M3U -> "M3U"; ProviderType.DISPATCHARR -> "Dispatcharr"; ProviderType.STALKER -> "Stalker"; ProviderType.PLEX -> "Plex"; ProviderType.JELLYFIN -> "Jellyfin"; ProviderType.STREMIO -> "Stremio"; ProviderType.EMBY -> "Emby"; ProviderType.SMB -> "SMB" }

/** The Playlists group: Add playlist, then one row per playlist opening its page. */
@Composable
fun PlaylistGroupRows(vm: SettingsViewModel, first: Modifier, openers: MutableMap<Long, FocusRequester>, onAdd: () -> Unit, onOpen: (Long) -> Unit) {
    val providers by vm.providers.collectAsState()
    val activeId by vm.providerId.collectAsState()
    SettingsHeading(R.string.set_h_add_update, top = false)
    SettingRow(stringResource(R.string.set_a_add_playlist), stringResource(R.string.set_a_add_playlist_expl), null, first, onClick = onAdd)
    PlaylistUpdateRow(vm)
    SettingsHeading(R.string.set_h_your_playlists)
    val saved = providers.filter { it.type !in SERVER_TYPES } // media servers live under Media servers
    // Hold OK picks a playlist up (user, 29 Dec), as on Your Categories: this page's order leads until it's dropped.
    var moving by remember { mutableStateOf<Long?>(null) }
    var order by remember { mutableStateOf<List<Long>?>(null) }
    val rows = order?.let { o -> saved.sortedBy { o.indexOf(it.id) } } ?: saved
    fun drop() { moving = null; order?.let(vm::savePlaylistOrder) }
    fun step(id: Long, by: Int) { val ids = rows.map { it.id }; val i = ids.indexOf(id); val j = i + by
        if (i >= 0 && j in ids.indices) order = ids.toMutableList().apply { add(j, removeAt(i)) } }
    BackHandler(enabled = moving != null) { moving = null; order = null } // cancel: back where it was
    LaunchedEffect(saved) { if (moving == null) order = null }
    rows.forEach { p ->
        key(p.id) {
            val isMoving = moving == p.id
            val about = stringResource(if (p.id == activeId) R.string.set_a_playlist_row_in_use else R.string.set_a_playlist_row, p.typeLabel(), updatedLabel(p.lastSync))
            SettingRow((if (isMoving) "↕ " else "") + p.name,
                if (isMoving) stringResource(R.string.set_a_move_hint) else if (rows.size > 1) about + " · " + stringResource(R.string.set_a_hold_to_move) else about, if (isMoving) null else "›",
                // canFocus reads `moving` itself: the captured isMoving is stale when the lambda re-runs, which dropped focus.
                Modifier.focusRequester(openers.getOrPut(p.id) { FocusRequester() }).focusProperties { canFocus = moving == null || moving == p.id }
                    .onLongOk { if (moving == null && rows.size > 1) { order = rows.map { it.id }; moving = p.id } }
                    .onSwipe(horizontal = false, enabled = isMoving) { _, dy -> step(p.id, dy) }
                    .onPreviewKeyEvent { e ->
                        if (!isMoving) return@onPreviewKeyEvent false
                        val d = when (e.key) { Key.DirectionUp -> -1; Key.DirectionDown -> 1; Key.DirectionLeft, Key.DirectionRight -> 0; else -> return@onPreviewKeyEvent false }
                        if (d != 0 && e.type == KeyEventType.KeyDown) step(p.id, d)
                        true
                    }, moving = isMoving) { if (moving != null) drop() else onOpen(p.id) } // touch: any tap drops
        }
    }
}

/** Settings › Playlists & servers: one interval for every playlist (media servers have their own; CatalogueSyncWorker). */
@Composable
fun PlaylistUpdateRow(vm: SettingsViewModel) {
    val s by vm.settings.collectAsState()
    ChoiceRow(stringResource(R.string.set_a_update_playlists_every), stringResource(R.string.set_a_update_playlists_every_expl), org.imdtv.iptvtv.data.settings.EPG_INTERVALS,
        s.playlistUpdateHours, { androidx.compose.ui.res.pluralStringResource(R.plurals.set_a_hours, it, it) }, default = org.imdtv.iptvtv.data.settings.AppSettings().playlistUpdateHours) { h ->
        vm.update { it.copy(playlistUpdateHours = h) }
    }
    SwitchRow(stringResource(R.string.set_a_update_on_start), stringResource(R.string.set_a_update_playlists_on_start_expl), s.playlistUpdateOnStart) { on ->
        vm.update { it.copy(playlistUpdateOnStart = on) }
    }
}

/** One playlist: edit, use, update, delete (its EPG sources are under TV guide › EPG sources). Back closes it. */
@Composable
fun PlaylistPage(
    vm: SettingsViewModel, id: Long, modifier: Modifier, first: FocusRequester,
    onEdit: (Long) -> Unit, onDelete: (Long) -> Unit, onUse: (Long) -> Unit, onPeople: (Long, List<String>) -> Unit, onClose: () -> Unit,
) {
    BackHandler(onBack = onClose)
    val providers by vm.providers.collectAsState()
    // Shown as last seen once deleted, until it closes: the focused row vanishing threw focus to the group list.
    val seen = providers.firstOrNull { it.id == id }
    val last = remember { arrayOfNulls<ProviderEntity>(1) }
    val p = seen?.also { last[0] = it } ?: last[0]
    LaunchedEffect(seen == null) { if (seen == null && last[0] != null) onClose() } // deleted
    val deleting = id in vm.deletingPlaylists.collectAsState().value
    val update by vm.playlistUpdate.collectAsState()
    val activeId by vm.providerId.collectAsState()
    var confirmDelete by remember { mutableStateOf(false) }
    LaunchedEffect(id) { withFrameNanos { }; runCatching { first.requestFocus() } }
    if (p == null) return
    Column(modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(p.name, fontSize = 20.sp, color = Color.White, modifier = Modifier.padding(top = 6.dp, bottom = 18.dp))
        val plex = p.type.mediaServer // Plex, Jellyfin: no form to edit (signed in under Media servers), no live
        if (!plex) SettingRow(stringResource(R.string.set_a_edit), stringResource(R.string.set_a_edit_expl), null, Modifier.focusRequester(first)) { onEdit(id) }
        // Media servers: edited here, not deleted and added again (user, 26 Nov). Plex/Jellyfin/Emby/Stremio sign-ins stay as they are.
        if (plex) {
            EditRow(stringResource(R.string.set_a_name_hint), "", p.name, p.name, Modifier.focusRequester(first)) { n -> if (n.isNotBlank()) vm.editServer(id, false) { it.copy(name = n.trim()) } }
            if (p.type != org.imdtv.iptvtv.data.db.ProviderType.STREMIO)
                EditRow(stringResource(R.string.set_b_jf_address_row), "", p.url, p.url, keyboard = androidx.compose.ui.text.input.KeyboardType.Uri) { u ->
                    if (u.isNotBlank()) vm.editServer(id, true) { it.copy(url = u.trim()) }
                }
            if (p.url == STREMIO_ADDONS_URL) EditRow(stringResource(R.string.set_b_stremio_addon_another), "", null, "https://", keyboard = androidx.compose.ui.text.input.KeyboardType.Uri) { u ->
                org.imdtv.iptvtv.data.source.addonManifest(u)?.let { url -> vm.editServer(id, true) { it.copy(password = it.password.orEmpty().lines().plus(url).distinct().joinToString("\n")) } }
            }
            if (p.type == org.imdtv.iptvtv.data.db.ProviderType.SMB) {
                EditRow(stringResource(R.string.set_b_username), "", p.username.orEmpty().ifEmpty { null }, p.username.orEmpty()) { u -> vm.editServer(id, true) { it.copy(username = u.trim()) } }
                EditRow(stringResource(R.string.set_b_password), "", if (p.password.isNullOrEmpty()) null else "••••", "", secret = true) { pw -> vm.editServer(id, true) { it.copy(password = pw) } }
            }
        }
        // Off leaves it out of the categories list's other playlists. The one in use hands over to another switched-on
        // playlist first; when it's the only one, it stays on.
        // Media servers say "media server" where playlists say "playlist" (user, 15 Dec).
        SwitchRow(stringResource(if (plex) R.string.set_a_use_server else R.string.set_a_use_playlist), stringResource(when { !p.enabled -> if (plex) R.string.set_a_use_server_off else R.string.set_a_use_playlist_off; activeId == id -> if (plex) R.string.set_a_use_server_on else R.string.set_a_use_playlist_on; else -> R.string.set_a_use_playlist_listed }),
            p.enabled) { on ->
            if (on || activeId != id) vm.setEnabled(id, on)
            else providers.filter { it.id != id && it.enabled }.minByOrNull { it.type.mediaServer }?.let { vm.setEnabled(id, false); onUse(it.id) }
        }
        if (p.type == org.imdtv.iptvtv.data.db.ProviderType.XTREAM) AccountRow(vm, p)
        if (p.type == org.imdtv.iptvtv.data.db.ProviderType.DISPATCHARR && !p.password.isNullOrBlank()) ProfilesRow(vm, p) { onPeople(id, it) }
        SettingRow(stringResource(if (plex) R.string.set_a_update_server else R.string.set_a_update_playlist), update[id] ?: updatedLabel(p.lastSync), null) { vm.updatePlaylist(id) }
        listOf(org.imdtv.iptvtv.data.model.Kind.LIVE to R.string.set_a_kind_live, org.imdtv.iptvtv.data.model.Kind.MOVIE to R.string.set_a_kind_movies, org.imdtv.iptvtv.data.model.Kind.SERIES to R.string.set_a_kind_series).filter { !plex || it.first != org.imdtv.iptvtv.data.model.Kind.LIVE }.forEach { (kind, labelRes) ->
            val on = p.loads(kind)
            val label = stringResource(labelRes)
            // Greyed out and shown off while the playlist is switched off; the saved switches come back with it.
            SwitchRow(label, if (on) stringResource(if (plex) R.string.set_a_load_from_server else R.string.set_a_load_from_playlist, label) else stringResource(if (plex) R.string.set_a_not_loaded_from_server else R.string.set_a_not_loaded_from_playlist), on && p.enabled,
                enabled = p.enabled) { vm.setLoads(p, kind, it) }
        }
        // #183: the same time offsets as TV guide › EPG sources, where people look for them too.
        if (!plex && p.loads(org.imdtv.iptvtv.data.model.Kind.LIVE)) {
            val sources by remember(id) { vm.sources(id) }.collectAsState(emptyList())
            OffsetEntryRow(vm, stringResource(R.string.set_a_catchup_offset), stringResource(R.string.set_a_catchup_offset_expl), p.catchUpOffsetMinutes) { vm.setCatchUpOffset(id, it) }
            if (sources.size == 1) OffsetRow(vm, sources[0])
            else if (sources.size > 1) OffsetEntryRow(vm, stringResource(R.string.set_a_time_offset_all), stringResource(R.string.set_a_time_offset_all_expl),
                sources.map { it.offsetMinutes }.distinct().singleOrNull() ?: 0) { vm.setOffsetAll(id, it) }
        }
        SettingRow(
            stringResource(if (plex) R.string.set_a_delete_server else R.string.set_a_delete_playlist),
            when { deleting -> stringResource(R.string.set_a_deleting); confirmDelete -> stringResource(if (plex) R.string.set_a_delete_server_confirm else R.string.set_a_delete_playlist_confirm, p.name)
                else -> stringResource(if (plex) R.string.set_a_delete_server_expl else R.string.set_a_delete_playlist_expl) },
            null, busy = deleting,
        ) { if (deleting) Unit else if (confirmDelete) onDelete(id) else confirmDelete = true }

    }
}

/** Dispatcharr: OK reads the server's channel profiles and offers the ones not set up here ([onFound]). */
@Composable
private fun ProfilesRow(vm: SettingsViewModel, p: ProviderEntity, onFound: (List<String>) -> Unit) {
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var said by remember { mutableStateOf(R.string.dis_profiles_expl) }
    SettingRow(stringResource(R.string.dis_profiles), stringResource(said), null) {
        if (said != R.string.live_looking) scope.launch {
            said = R.string.live_looking
            val names = vm.newProfiles(p)
            said = if (names == null) R.string.dis_unreachable else if (names.isEmpty()) R.string.dis_profiles_none else R.string.dis_profiles_expl
            if (!names.isNullOrEmpty()) onFound(names)
        }
    }
}

/** #74: the Xtream login's name, status, expiry and connections, as the provider reports them; OK asks again. */
@Composable
private fun AccountRow(vm: SettingsViewModel, p: ProviderEntity) {
    var asked by remember { mutableStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    val a by androidx.compose.runtime.produceState<org.imdtv.iptvtv.data.source.XUserInfo?>(null, p.id, asked) { loading = true; value = vm.account(p); loading = false }
    val text = a.let { a -> when {
        loading -> stringResource(R.string.live_looking)
        a == null -> stringResource(R.string.set_a_account_unavailable)
        else -> listOfNotNull(p.username, a.status,
            a.expDate?.toLongOrNull()?.takeIf { it > 0 }?.let { stringResource(R.string.set_a_account_expires, fullDate(it * 1000)) } ?: stringResource(R.string.set_a_account_no_expiry),
            a.maxConnections?.takeIf { it > 0 }?.let { stringResource(R.string.set_a_account_connections, a.activeConnections ?: 0, it) }).joinToString("  ·  ")
    } }
    SettingRow(stringResource(R.string.set_a_account), text, null) { asked++ }
}

private fun fullDate(t: Long): String = java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy", org.imdtv.iptvtv.ui.namesLocale)
    .format(java.time.Instant.ofEpochMilli(t).atZone(java.time.ZoneId.systemDefault()))
