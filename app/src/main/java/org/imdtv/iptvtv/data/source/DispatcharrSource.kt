package org.imdtv.iptvtv.data.source

import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import org.imdtv.iptvtv.R
import java.io.IOException

/** A typed Dispatcharr address cut back to scheme://host[:port] (a pasted /output/m3u?… link, trailing slash or no scheme). */
fun dispatcharrBase(address: String): String {
    val a = address.trim().let { if ("://" in it) it else "http://$it" }
    val u = a.toHttpUrlOrNull() ?: return a.trimEnd('/')
    return u.newBuilder().encodedPath("/").query(null).fragment(null).build().toString().trimEnd('/')
}

/** The server's [output] ("m3u" or "epg"), of one channel [profile] or (empty) of every channel. */
fun dispatcharrOutput(base: String, output: String, profile: String): String =
    "$base/output/$output" + if (profile.isEmpty()) "" else "http://x/".toHttpUrl().newBuilder().addPathSegment(profile).build().encodedPath

/** The server's channel profiles [names] that no playlist [here] of the server at [url] has yet, then "" (every channel) if none has that. */
fun newProfiles(names: List<String>, here: List<org.imdtv.iptvtv.data.db.ProviderEntity>, url: String): List<String> =
    (names + "").distinct() - here.filter { it.type == org.imdtv.iptvtv.data.db.ProviderType.DISPATCHARR && it.url == url }.mapTo(HashSet()) { it.channelProfile }

/** The server has no channel profile of that name: HTTP 404 from its outputs. */
class DispatcharrNoProfile(profile: String) : IOException("Dispatcharr output: HTTP 404, no such channel profile"), UiMessage {
    override val resId: Int? = R.string.dis_no_profile
    override val args: List<Any> = listOf(profile)
}

/** Dispatcharr's network access setting (M3U/EPG) refused this box: HTTP 403 from its outputs. */
class DispatcharrBlocked : IOException("Dispatcharr output: HTTP 403"), UiMessage {
    override val resId: Int? = R.string.dis_blocked
    override val args: List<Any> = emptyList()
}

/** Dispatcharr: channels and guide from the server's own M3U and XMLTV outputs (no login needed for either). */
class DispatcharrSource(server: String, http: OkHttpClient, userAgent: String?, private val profile: String = "", private val base: String = dispatcharrBase(server),
                        private val m3u: M3uSource = M3uSource(dispatcharrOutput(base, "m3u", profile), listOf(dispatcharrOutput(base, "epg", profile)), http, userAgent)) : PlaylistSource by m3u {

    private suspend fun <T> output(f: suspend () -> T): T = try { f() } catch (e: UiIOException) {
        val code = e.args.firstOrNull().takeIf { e.resId == R.string.set_b_m3u_request_failed }
        throw if (code == 403) DispatcharrBlocked() else if (code == 404 && profile.isNotEmpty()) DispatcharrNoProfile(profile) else e
    }

    override suspend fun liveCategories() = output { m3u.liveCategories() }
    override suspend fun liveChannels() = output { m3u.liveChannels() }
    override suspend fun vodCategories() = output { m3u.vodCategories() }
    override suspend fun movies() = output { m3u.movies() }
    override suspend fun seriesCategories() = output { m3u.seriesCategories() }
    override suspend fun series() = output { m3u.series() }
}
