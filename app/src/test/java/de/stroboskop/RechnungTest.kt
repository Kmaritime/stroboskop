// Stroboskop – Drehzahlmessung mit Handyleuchte oder Display
// Copyright (C) 2026 die Autor:innen von Stroboskop
// SPDX-License-Identifier: GPL-3.0-or-later
package de.stroboskop

import org.junit.Assert.*
import org.junit.Test

class RechnungTest {
    @Test fun nachbarbilderErgebenDrehzahl() {
        for (soll in listOf(600.0, 1234.0, 2000.0, 3500.0)) for (n in 1..6) for (fehler in listOf(-0.003, 0.0, 0.003)) {
            val e = Rechnung.drehzahl(listOf(soll / n * (1 + fehler), soll / (n + 1) * (1 - fehler)))
            assertNotNull("$soll n=$n", e)
            assertEquals("$soll n=$n", soll, e!!.drehzahl, soll * 0.004)
            assertEquals(listOf(n, n + 1), e.teiler)
        }
    }
    @Test fun spracheOhneAuswahl() {
        assertEquals("de", Sprache.code("", "de"))
        for (s in listOf("en", "fr", "tr", "")) assertEquals("en", Sprache.code("", s))
        assertEquals("en", Sprache.code("en", "de"))
        assertEquals("de", Sprache.code("de", "fr"))
    }
    @Test fun einBildReichtNicht() {
        assertNull(Rechnung.drehzahl(listOf(1000.0)))
        assertNull(Rechnung.drehzahl(listOf(1000.0, 1003.0)))
    }
    @Test fun dreiBilderMitDoppeltemWert() {
        assertEquals(1500.0, Rechnung.drehzahl(listOf(750.0, 751.0, 500.0, 375.0))!!.drehzahl, 3.0)
    }
    @Test fun bildtaktHaeltMittlereRate() {
        for (bild in listOf(60.0, 90.0, 120.0)) for (hz in listOf(7.3, 20.0, 29.9)) {
            val t = Bildtakt()
            val n = (1..(bild * 100).toInt()).count { t.blitz(1 / bild, hz) }
            assertEquals(hz * 100, n.toDouble(), 2.0)
        }
    }
    @Test fun echteBildrateWirdErkannt() {
        val b = Bildrate(60.0)
        assertEquals(60.0, b.hertz, 0.0)
        repeat(200) { b.dazu((if (it % 20 == 0) 2 else 1) / 60.36) }   // mit ausgelassenen Bildern
        assertEquals(60.36, b.hertz, 1e-6)
        assertTrue(b.streuungMs(20.0) > 4)
        assertEquals(1207.2, b.ruhigeRate(20.0), 1e-6)
        assertEquals(0.0, b.streuungMs(1207.0 / 60), 0.0)
    }
    @Test fun bildtaktGleichmaessigBeiGanzemTeiler() {
        val t = Bildtakt(); t.blitz(0.0, 20.0)
        val b = (1..1200).filter { t.blitz(1 / 120.0, 20.0) }
        assertEquals(setOf(6), b.zipWithNext { x, y -> y - x }.toSet())
    }
}
