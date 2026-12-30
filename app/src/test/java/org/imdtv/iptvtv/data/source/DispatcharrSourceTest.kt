package org.imdtv.iptvtv.data.source

import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test

class DispatcharrSourceTest {
    private val server = MockWebServer()

    @Before fun setUp() = server.start()
    @After fun tearDown() = server.shutdown()

    @Test fun baseIsCutToSchemeHostPort() {
        assertEquals("http://10.0.0.5:9191", dispatcharrBase("http://10.0.0.5:9191/output/m3u?cachedlogos=false"))
        assertEquals("http://10.0.0.5:9191", dispatcharrBase("10.0.0.5:9191/"))
        assertEquals("https://tv.example.org", dispatcharrBase("https://tv.example.org/"))
        assertEquals("http://10.0.0.5:9191", dispatcharrBase("  http://10.0.0.5:9191  "))
    }

    @Test fun channelsComeFromTheM3uOutput() = runTest {
        val base = server.url("/").toString().trimEnd('/')
        server.enqueue(MockResponse().setBody("#EXTM3U\n#EXTINF:-1 tvg-chno=\"7\" tvg-id=\"news.uk\" group-title=\"News\",News 24\n$base/proxy/ts/stream/abc-uuid\n"))
        val src = DispatcharrSource("$base/output/m3u?x=1", OkHttpClient(), null)
        val ch = src.liveChannels().single()
        assertEquals("$base/proxy/ts/stream/abc-uuid", ch.streamUrl)
        assertEquals(7, ch.number)
        assertEquals(listOf("$base/output/epg"), src.epgUrls())
        assertEquals("/output/m3u", server.takeRequest().path)
    }

    @Test fun forbiddenOutputIsBlocked() {
        server.enqueue(MockResponse().setResponseCode(403))
        val src = DispatcharrSource(server.url("/").toString(), OkHttpClient(), null)
        assertThrows(DispatcharrBlocked::class.java) { kotlinx.coroutines.runBlocking { src.liveChannels() } }
    }

    @Test fun aChannelProfileIsInBothOutputLinks() = runTest {
        val base = server.url("/").toString().trimEnd('/')
        server.enqueue(MockResponse().setBody("#EXTM3U\n#EXTINF:-1,News 24\n$base/proxy/ts/stream/abc-uuid\n"))
        // The typed address is still cut back to the host first.
        val src = DispatcharrSource("$base/output/m3u?x=1", OkHttpClient(), null, "Living Room/2")
        assertEquals("News 24", src.liveChannels().single().name)
        assertEquals("/output/m3u/Living%20Room%2F2", server.takeRequest().path)
        assertEquals(listOf("$base/output/epg/Living%20Room%2F2"), src.epgUrls())
        assertEquals("http://h/output/epg/kids", dispatcharrOutput("http://h", "epg", "kids"))
    }

    @Test fun anUnknownProfileSaysSo() {
        server.enqueue(MockResponse().setResponseCode(404))
        val src = DispatcharrSource(server.url("/").toString(), OkHttpClient(), null, "Nobody")
        val e = assertThrows(DispatcharrNoProfile::class.java) { kotlinx.coroutines.runBlocking { src.liveChannels() } }
        assertEquals(org.imdtv.iptvtv.R.string.dis_no_profile, e.resId)
        assertEquals(listOf<Any>("Nobody"), e.args)
        // Without a profile a 404 is any other failed request.
        server.enqueue(MockResponse().setResponseCode(404))
        assertThrows(UiIOException::class.java) { kotlinx.coroutines.runBlocking { DispatcharrSource(server.url("/").toString(), OkHttpClient(), null).liveChannels() } }
    }
}
