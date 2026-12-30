package org.imdtv.iptvtv.ui

import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.res.stringResource
import org.imdtv.iptvtv.R

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.tv.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import org.imdtv.iptvtv.data.db.ChannelEntity
import org.imdtv.iptvtv.data.logos.shownLogos
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import org.imdtv.iptvtv.data.settings.LogoKind

/** Appearance > Channel numbers, provided once at the root. */
val LocalShowNumbers = androidx.compose.runtime.staticCompositionLocalOf { true }
/** Settings › Channels & categories › Hold to jump (#35). */
val LocalRailHoldJump = androidx.compose.runtime.staticCompositionLocalOf { true }
/** #203: the channel count beside each category name. */
val LocalShowCategoryCounts = androidx.compose.runtime.staticCompositionLocalOf { true }
/** The resolution, frame rate and sound tags in the player. */
val LocalPlayerTags = androidx.compose.runtime.staticCompositionLocalOf { true }
/** Settings › Remote: Left/Right skip in films and catch-up while the controls are hidden. */
val LocalArrowsSkip = androidx.compose.runtime.staticCompositionLocalOf { true }
/** #188: the hold-key hint texts in the guides and category lists. */
val LocalShowNavHints = androidx.compose.runtime.staticCompositionLocalOf { true }
/** #129: the rail's hold jump is on Left/Right; their short presses then act on release. */
val LocalRailHoldSides = androidx.compose.runtime.staticCompositionLocalOf { false }

/** Appearance › Live TV › Sports: Show the Matchup. */
val LocalSportsMatchups = androidx.compose.runtime.staticCompositionLocalOf { false }
/** Appearance › Title size: multiply a title's sp by this (font scale itself stays pinned to 1.0). */
val LocalTitleScale = androidx.compose.runtime.staticCompositionLocalOf { 1f }
/** Appearance › Movies & Series › Title size: the same for movie and series titles. */
val LocalVodTitleScale = androidx.compose.runtime.staticCompositionLocalOf { 1f }
/** Movies & Series › TMDB ratings: the user's key while it's on (the score line on posters), else null. */
val LocalTmdbKey = androidx.compose.runtime.staticCompositionLocalOf<String?> { null }

/** Appearance › Live TV › Channel logo size (#80). */
/** Pause at each end of a scrolling description (Appearance › Live TV). */
val LocalDescScrollMs = androidx.compose.runtime.staticCompositionLocalOf { 3_000L }
val LocalLogoScale = androidx.compose.runtime.staticCompositionLocalOf { 1f }
/** #207: Appearance › Live TV › Even Logo Sizes and Logos on the Left. */
val LocalLogoEven = androidx.compose.runtime.staticCompositionLocalOf { false }
val LocalLogoLeft = androidx.compose.runtime.staticCompositionLocalOf { false }

/** Fits, but never over half the space's area: a square logo then looks no bigger than a wide one. A space wider than 3:1 counts
 *  as 3:1, so what else is in the row (a catch-up clock, a longer number) doesn't change the size. */
internal object EvenLogos : ContentScale {
    override fun computeScaleFactor(srcSize: androidx.compose.ui.geometry.Size, dstSize: androidx.compose.ui.geometry.Size): androidx.compose.ui.layout.ScaleFactor {
        val fit = minOf(dstSize.width / srcSize.width, dstSize.height / srcSize.height)
        val even = kotlin.math.sqrt(minOf(dstSize.width, dstSize.height * 3) * dstSize.height / 2 / (srcSize.width * srcSize.height))
        return minOf(fit, even).let { androidx.compose.ui.layout.ScaleFactor(it, it) }
    }
}

/** Cuts a logo's see-through border off: with it, Even Logo Sizes measured the border too and the logo came out small (beta, 28 Dec). */
internal object TrimBorder : coil.transform.Transformation {
    override val cacheKey = "trim-border"
    override suspend fun transform(input: android.graphics.Bitmap, size: coil.size.Size): android.graphics.Bitmap {
        if (!input.hasAlpha()) return input
        val px = IntArray(input.width * input.height).also { input.getPixels(it, 0, input.width, 0, 0, input.width, input.height) }
        val b = visibleBounds(px, input.width) ?: return input
        return android.graphics.Bitmap.createBitmap(input, b[0], b[1], b[2] - b[0], b[3] - b[1])
    }
}

/** Left, top, right, bottom (the last two past the end) of what can be seen in ARGB [px], [w] wide; null = nothing. */
internal fun visibleBounds(px: IntArray, w: Int): IntArray? {
    var l = w; var t = -1; var r = 0; var b = 0
    for (i in px.indices) if (px[i] ushr 24 > 16) { // fainter than that is a shadow's edge
        val x = i % w; val y = i / w
        if (t < 0) t = y
        b = y + 1; if (x < l) l = x; if (x >= r) r = x + 1
    }
    return if (t < 0) null else intArrayOf(l, t, r, b)
}

/** Playback › Catch-up; off hides every catch-up control (clock icons, past programmes, Restart, held Left). */
var catchUpOn by androidx.compose.runtime.mutableStateOf(true)
val org.imdtv.iptvtv.data.db.ChannelEntity.hasCatchUp get() = catchUpOn && archiveDays != null

/** A header's logo, [width] x [height] at the Medium size; [maxScale]: how much bigger its header has room for. */
@Composable
fun HeaderLogo(ch: ChannelEntity, source: List<LogoKind>, width: androidx.compose.ui.unit.Dp, height: androidx.compose.ui.unit.Dp, maxScale: Float = Float.MAX_VALUE, fontSize: TextUnit = 16.sp) {
    val k = logoScale(LocalLogoScale.current, maxScale)
    ChannelLogo(ch, source, Modifier.size(width * k, height * k).padding(4.dp), fontSize)
}

/** [size] as far as [room] allows: a header with less room shrinks the steps, so Large is still between Medium and X-Large. */
internal fun logoScale(size: Float, room: Float) =
    if (size <= 1f) size else 1f + (size - 1f) * ((room - 1f) / (org.imdtv.iptvtv.data.settings.LogoSize.XLARGE.scale - 1f)).coerceIn(0f, 1f)

/** The channel's logo per the Channel logos setting; the number tile while loading, on error and when there is none. */
@Composable
fun ChannelLogo(ch: ChannelEntity, source: List<LogoKind>, modifier: Modifier = Modifier, fontSize: TextUnit = 16.sp,
    /** Shown instead of the number tile while loading or on error. */ fallback: (@Composable () -> Unit)? = null) {
    val tile = fallback ?: @Composable {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text((ch.customNumber ?: ch.number)?.toString()?.takeIf { LocalShowNumbers.current } ?: stringResource(R.string.live_logo_tv), fontSize = fontSize, fontWeight = FontWeight.Bold, color = Color.White)
        }
    }
    LocalPlaylistColours.current[ch.providerId]?.let { dot ->
        Box(modifier) {
            androidx.compose.runtime.CompositionLocalProvider(LocalPlaylistColours provides emptyMap()) { ChannelLogo(ch, source, Modifier.fillMaxSize(), fontSize, fallback) }
            PlaylistDot(dot, Modifier.align(Alignment.BottomEnd))
        }
        return
    }
    val urls = shownLogos(ch, source)
    var tried by remember(urls) { mutableIntStateOf(0) } // failed loads so far: e.g. tv-logos unreachable → playlist logo
    val url = urls.getOrNull(tried)
    if (url == null) Box(modifier) { tile() }
    else SubcomposeAsyncImage(if (LocalLogoEven.current) androidx.compose.ui.platform.LocalContext.current.let { c -> remember(url) { coil.request.ImageRequest.Builder(c).data(url).transformations(TrimBorder).build() } } else url, null, modifier, alignment = if (LocalLogoLeft.current) Alignment.CenterStart else Alignment.Center,
        contentScale = if (LocalLogoEven.current) EvenLogos else ContentScale.Fit, loading = { tile() }, error = { tile() },
        onError = { if (tried < urls.size) tried++ })
}

/** Playlist Colours: each playlist's own colour by its id; empty with the setting off. */
val LocalPlaylistColours = androidx.compose.runtime.staticCompositionLocalOf<Map<Long, androidx.compose.ui.graphics.Color>> { emptyMap() }
private val PLAYLIST_COLOURS = listOf(0xFF4FC3F7, 0xFFFFB300, 0xFF66BB6A, 0xFFF06292, 0xFFBA68C8, 0xFFFF7043, 0xFF26A69A, 0xFFD4E157).map { androidx.compose.ui.graphics.Color(it) }
/** In the order they were added, so moving one in Settings doesn't recolour the rest. shortcut: a ninth playlist shares the first's colour, add colours if anyone has that many. */
fun playlistColours(ids: List<Long>) = ids.sorted().withIndex().associate { (i, id) -> id to PLAYLIST_COLOURS[i % PLAYLIST_COLOURS.size] }

/** Dark edged, so it shows on a logo of its own colour. */
@Composable
fun PlaylistDot(colour: androidx.compose.ui.graphics.Color, modifier: Modifier = Modifier) =
    Box(modifier.size(9.dp).background(androidx.compose.ui.graphics.Color(0xCC000000), androidx.compose.foundation.shape.CircleShape).padding(1.5.dp).background(colour, androidx.compose.foundation.shape.CircleShape))
