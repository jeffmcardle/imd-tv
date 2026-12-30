package org.imdtv.iptvtv.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.imdtv.iptvtv.data.settings.ThemeId
import org.imdtv.iptvtv.data.settings.ThemeColour
import org.imdtv.iptvtv.data.settings.themeIdOf

class ThemesTest {
    @Test fun oldNamesReadAsCelestialGlass() {
        listOf("SKY_GLASS", "MIDNIGHT", "PLEZY", "CUSTOM", "nonsense", null)
            .forEach { assertEquals(it, ThemeId.CELESTIAL_GLASS, themeIdOf(it)) }
    }

    @Test fun liquidGlassNameNowReads() = assertEquals(ThemeId.LIQUID_GLASS, themeIdOf("LIQUID_GLASS"))

    /** Liquid Glass's dark-letter logo: on its light looks only (on Theme mode › Dark "TV" couldn't be seen). */
    @Test fun darkLogoOnlyOnLightBackgrounds() {
        ThemeColour.entries.forEach { c ->
            assertTrue(c.name, org.imdtv.iptvtv.ui.darkLogo(themeOf(ThemeId.LIQUID_GLASS, c)))
            ThemeId.entries.filter { it != ThemeId.CELESTIAL_RETRO }.forEach { id -> assertTrue("$id $c", !org.imdtv.iptvtv.ui.darkLogo(themeOf(id, c, dark = true))) }
        }
        val black = org.imdtv.iptvtv.data.settings.CustomColours(null, 0xFF101010, null, null)
        assertTrue(!org.imdtv.iptvtv.ui.darkLogo(themeOf(ThemeId.LIQUID_GLASS, ThemeColour.CUSTOM, custom = black)))
    }

    /** The default colour keeps Celestial Glass exactly as it was signed off. */
    @Test fun defaultColourKeepsGlass() = assertEquals(colorsOf(ThemeId.CELESTIAL_GLASS), colorsOf(ThemeId.CELESTIAL_GLASS, ThemeColour.DEFAULT))

    /** Reddit, 25 Dec: the pop-up menus stayed blue whatever the colours. White text is drawn on it, so it stays dark. */
    @Test fun menusFollowTheChosenColours() {
        val navy = androidx.compose.ui.graphics.Color(0xFF101A3A)
        ThemeId.entries.forEach { assertEquals(it.name, navy, themeOf(it).menuColor()) }
        val white = org.imdtv.iptvtv.data.settings.CustomColours(null, 0xFFFFFFFF, null, null)
        for (id in listOf(ThemeId.CELESTIAL_GLASS, ThemeId.CELESTIAL_STREAM, ThemeId.COBALT_GLASS, ThemeId.LIQUID_GLASS, ThemeId.TV_FRIEND, ThemeId.GAMESTATION)) {
            ThemeColour.entries.drop(1).filter { it != ThemeColour.CUSTOM }.forEach { c -> assertTrue("$id $c", themeOf(id, c).menuColor() != navy) }
            assertTrue(id.name, themeOf(id, ThemeColour.CUSTOM, custom = white).menuColor().let { it.red < .45f })
        }
    }

    @Test fun colourChangesGlassAndLiquidBackgrounds() {
        // Custom with no colours typed is the theme's own (#92); Gamestation takes the colours since #86.
        ThemeColour.entries.drop(1).filter { it != ThemeColour.CUSTOM }.forEach { c ->
            assertTrue(c.name, colorsOf(ThemeId.CELESTIAL_GLASS, c).bg != colorsOf(ThemeId.CELESTIAL_GLASS).bg)
            assertTrue(c.name, colorsOf(ThemeId.LIQUID_GLASS, c).bg != colorsOf(ThemeId.LIQUID_GLASS).bg)
            assertTrue(c.name, colorsOf(ThemeId.GAMESTATION, c).bg != colorsOf(ThemeId.GAMESTATION).bg)
        }
        assertEquals(colorsOf(ThemeId.GAMESTATION), colorsOf(ThemeId.GAMESTATION, ThemeColour.CUSTOM))
        val custom = colorsOf(ThemeId.GAMESTATION, ThemeColour.CUSTOM, custom = org.imdtv.iptvtv.data.settings.CustomColours(0xFFE5A00D, 0xFF6A1020, null, null))
        assertEquals(androidx.compose.ui.graphics.Color(0xFFE5A00D), custom.focus)
        assertEquals(androidx.compose.ui.graphics.Color(0xFF6A1020), custom.bg[1])
    }

    @Test fun colourIgnoredByOtherThemes() = assertEquals(colorsOf(ThemeId.XCUBE_180), colorsOf(ThemeId.XCUBE_180, ThemeColour.RED))

    /** Theme mode › Dark: every colour's background is darker than its light version, in both glass themes. */
    @Test fun darkIsDarkerForEveryColour() {
        fun sum(c: ThemeColors) = c.bg.sumOf { (it.red + it.green + it.blue).toDouble() }
        for (id in listOf(ThemeId.CELESTIAL_GLASS, ThemeId.COBALT_GLASS, ThemeId.LIQUID_GLASS, ThemeId.TV_FRIEND)) ThemeColour.entries.forEach { c ->
            assertTrue("$id $c", sum(colorsOf(id, c, dark = true)) < sum(colorsOf(id, c)))
            assertTrue("$id $c", colorsOf(id, c, dark = true).bg.all { it.alpha == 1f })
        }
    }

    /** dark = false is today's output exactly (default argument and explicit false). */
    @Test fun lightIsUnchanged() {
        assertEquals(colorsOf(ThemeId.CELESTIAL_GLASS), colorsOf(ThemeId.CELESTIAL_GLASS, ThemeColour.DEFAULT, dark = false))
        ThemeId.entries.forEach { id -> ThemeColour.entries.forEach { c -> assertEquals("$id $c", colorsOf(id, c), colorsOf(id, c, false)) } }
        assertEquals(androidx.compose.ui.graphics.Color(0xFF0A1753), colorsOf(ThemeId.CELESTIAL_GLASS).bg[0])
    }

    @Test fun darkIgnoredByOtherThemes() = listOf(ThemeId.CELESTIAL_PLUS, ThemeId.CELESTIAL_RETRO, ThemeId.XCUBE_180, ThemeId.TELETEXT)
        .forEach { assertEquals(it.name, colorsOf(it, ThemeColour.RED), colorsOf(it, ThemeColour.RED, dark = true)) }

    /** TV Friend's default is Celestial Glass's blue, and it follows the colour picked. */
    @Test fun tvFriendFollowsCelestialColours() {
        assertEquals(colorsOf(ThemeId.CELESTIAL_GLASS).onFocus, colorsOf(ThemeId.TV_FRIEND).onFocus)
        assertTrue(colorsOf(ThemeId.TV_FRIEND, ThemeColour.RED).bg[0] != colorsOf(ThemeId.TV_FRIEND).bg[0])
    }

    /** Cobalt Glass: white text on its cobalt highlight, whatever the preset; a light custom accent gets black. */
    @Test fun cobaltHighlightStaysReadable() {
        val white = androidx.compose.ui.graphics.Color.White
        ThemeColour.entries.forEach { c -> colorsOf(ThemeId.COBALT_GLASS, c).let { assertEquals(c.name, white, it.onFocus); assertTrue(c.name, it.focus.red + it.focus.green + it.focus.blue < 1.8f) } }
        val yellow = org.imdtv.iptvtv.data.settings.CustomColours(0xFFFFE000, null, null, null)
        assertEquals(androidx.compose.ui.graphics.Color.Black, colorsOf(ThemeId.COBALT_GLASS, ThemeColour.CUSTOM, custom = yellow).onFocus)
    }

    @Test fun everyThemeHasColours() {
        ThemeId.entries.forEach { assertTrue(it.name, colorsOf(it).bg.size >= 2) }
    }

    @Test fun interForTheGlassThemesTvFriendAndCelestialQ() = assertEquals(
        setOf(ThemeId.CELESTIAL_GLASS, ThemeId.CELESTIAL_STREAM, ThemeId.COBALT_GLASS, ThemeId.LIQUID_GLASS, ThemeId.TV_FRIEND, ThemeId.CELESTIAL_Q), ThemeId.entries.filter { themeFont(it) == Inter }.toSet())
}
