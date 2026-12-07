package com.anpaiss.bigfields

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone
import kotlin.math.pow

class FieldStyleTest {

    private fun luminance(c: Int): Double {
        fun ch(v: Int): Double {
            val s = v / 255.0
            return if (s <= 0.03928) s / 12.92 else ((s + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * ch((c shr 16) and 0xFF) + 0.7152 * ch((c shr 8) and 0xFF) + 0.0722 * ch(c and 0xFF)
    }

    private fun contrast(a: Int, b: Int): Double {
        val (hi, lo) = listOf(luminance(a), luminance(b)).sortedDescending()
        return (hi + 0.05) / (lo + 0.05)
    }

    @Test fun `every style and zone meets WCAG AA for number and label`() {
        for (style in FieldStyle.entries) {
            for (zone in listOf(null, 1, 2, 3, 4, 5)) {
                val c = style.colorsFor(zone)
                assertTrue("$style z$zone number", contrast(c.value, c.fill) >= 4.5)
                assertTrue("$style z$zone label", contrast(c.label, c.fill) >= 4.5)
            }
        }
    }

    @Test fun `power zones above five use the zone five colours`() {
        for (style in FieldStyle.entries) {
            assertEquals(style.colorsFor(5), style.colorsFor(7))
        }
    }

    @Test fun `the zone colours only fields that have a zone and a value`() {
        val look = Prefs.Look(FieldStyle.VIVID, true)
        val utc = TimeZone.getTimeZone("UTC")
        val hr = Catalog.byTypeId("hr")!!
        val speed = Catalog.byTypeId("speed")!!
        val plain = FieldStyle.VIVID.colorsFor(null)
        assertEquals(FieldStyle.VIVID.colorsFor(4),
            FieldFrames.frame(hr, 170.0, 4, look, Units(), Align.RIGHT, 0L, utc).colors)
        assertEquals(plain, FieldFrames.frame(hr, null, 4, look, Units(), Align.RIGHT, 0L, utc).colors)
        assertEquals(plain, FieldFrames.frame(speed, 8.0, 4, look, Units(), Align.RIGHT, 0L, utc).colors)
    }

    @Test fun `big ice change in, half the risk here and half the next zone's, END to the end of the route`() {
        val utc = TimeZone.getTimeZone("UTC")
        val ice = Catalog.byTypeId("ice-next")!!
        for (style in listOf(FieldStyle.VIVID, FieldStyle.PASTEL)) {
            val look = Prefs.Look(style, true)
            val c = FieldFrames.frame(ice, 350.0, 5, look, Units(), Align.CENTER, 0L, utc, zoneLeft = 3).colors
            assertEquals(style.colorsFor(3).fill, c.fill)
            assertTrue(c.fillRight != null && c.fillRight != c.fill)
            // the number crosses both halves: readable on each
            assertTrue("$style", contrast(c.value, c.fill) >= 4.5 && contrast(c.value, c.fillRight!!) >= 4.5)
            for (l in 3..5) for (r in 3..5) style.colorsForSplit(l, r).let { s ->
                assertTrue("$style $l|$r", contrast(s.value, s.fill) >= 4.5 && contrast(s.value, s.fillRight ?: s.fill) >= 4.5)
            }
            // same zone both sides: one colour
            assertEquals(style.colorsFor(4), FieldFrames.frame(ice, 350.0, 4, look, Units(), Align.CENTER, 0L, utc, zoneLeft = 4).colors)
            // no change to the end: END in the colour of here
            val end = FieldFrames.frame(ice, null, null, look, Units(), Align.CENTER, 0L, utc, zoneLeft = 4, none = true)
            assertEquals("END", end.text)
            assertEquals(style.colorsFor(4), end.colors)
        }
        // the Karoo styles colour the ice fields as Vivid, the others stay monochrome
        val dark = Prefs.Look(FieldStyle.KAROO_DARK, true)
        assertEquals(FieldStyle.VIVID.colorsForSplit(3, 5), FieldFrames.frame(ice, 350.0, 5, dark, Units(), Align.CENTER, 0L, utc, zoneLeft = 3).colors)
        assertEquals(FieldStyle.VIVID.colorsFor(5), FieldFrames.frame(Catalog.byTypeId("ice-now")!!, 2.0, 5, dark, Units(), Align.CENTER, 0L, utc).colors)
        assertEquals(FieldStyle.KAROO_DARK.colorsFor(null), FieldFrames.frame(Catalog.byTypeId("hr")!!, 170.0, 4, dark, Units(), Align.CENTER, 0L, utc).colors)
        // no ice data at all: still "--"
        val look = Prefs.Look(FieldStyle.VIVID, true)
        assertEquals("--", FieldFrames.frame(ice, null, null, look, Units(), Align.CENTER, 0L, utc, zoneLeft = null, none = true).text)
    }

    @Test fun `label joins name and unit`() {
        val look = Prefs.Look(FieldStyle.KAROO_DARK, true)
        val utc = TimeZone.getTimeZone("UTC")
        assertEquals("SPEED  KM/H",
            FieldFrames.frame(Catalog.byTypeId("speed")!!, 8.0, null, look, Units(), Align.RIGHT, 0L, utc).label)
        assertEquals("RIDE TIME",
            FieldFrames.frame(Catalog.byTypeId("ride-time")!!, 8.0, null, look, Units(), Align.RIGHT, 0L, utc).label)
    }

    @Test fun `the banner band follows the option and is the same for every field`() {
        val utc = TimeZone.getTimeZone("UTC")
        for (room in listOf(true, false)) {
            val look = Prefs.Look(FieldStyle.KAROO_DARK, true, bannerRoom = room)
            for (m in Catalog.all) {
                assertEquals(m.typeId, room,
                    FieldFrames.frame(m, m.sample, null, look, Units(), Align.RIGHT, 0L, utc).bannerBand)
            }
        }
    }

    @Test fun `four layouts for label and band`() {
        val utc = TimeZone.getTimeZone("UTC")
        val speed = Catalog.byTypeId("speed")!!
        val layouts = listOf(true, false).flatMap { label -> listOf(true, false).map { band ->
            layoutFor(FieldFrames.frame(speed, 8.0, null, Prefs.Look(FieldStyle.VIVID, label, band),
                Units(), Align.RIGHT, 0L, utc))
        } }
        assertEquals(4, layouts.toSet().size)
    }
}
