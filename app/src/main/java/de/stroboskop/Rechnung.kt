// Stroboskop – Drehzahlmessung mit Handyleuchte oder Display
// Copyright (C) 2026 die Autor:innen von Stroboskop
// SPDX-License-Identifier: GPL-3.0-or-later
package de.stroboskop

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Ein einzelner Punkt steht still, wenn zwischen zwei Blitzen genau n ganze Umdrehungen liegen:
 * Blitzrate = Drehzahl / n. Ein Bild allein verrät n nicht, zwei benachbarte schon.
 * Alle Werte in 1/min.
 */
object Rechnung {
    const val MAX_N = 7

    data class Ergebnis(val drehzahl: Double, val teiler: List<Int>, val abweichungProzent: Double)

    /** Kleinste Drehzahl, zu der alle gemerkten Raten als Drehzahl/n passen; null = passt nicht. */
    fun drehzahl(raten: List<Double>, toleranz: Double = 0.012): Ergebnis? {
        if (raten.size < 2) return null
        val hoechste = raten.max()
        for (n in 1..MAX_N) {
            val kandidat = hoechste * n
            val teiler = raten.map { (kandidat / it).roundToInt() }
            if (teiler.distinct().size < 2) continue
            val passt = raten.zip(teiler).all { (r, t) -> abs(r * t / kandidat - 1) <= toleranz }
            if (!passt) continue
            val einzeln = raten.zip(teiler).map { (r, t) -> r * t }
            val mittel = einzeln.average()
            return Ergebnis(mittel, teiler, einzeln.maxOf { abs(it / mittel - 1) } * 100)
        }
        return null
    }
}

/** Verteilt Blitze auf Bildwechsel. Die mittlere Rate stimmt exakt, der Einzelblitz liegt im Bildraster. */
class Bildtakt {
    private var phase = 1.0
    fun zurueck() { phase = 1.0 }
    fun blitz(dtSekunden: Double, hertz: Double): Boolean {
        phase += dtSekunden * hertz
        if (phase < 1.0 - 1e-6) return false
        phase = maxOf(0.0, phase - Math.floor(phase + 1e-6))
        return true
    }
}

/** Misst die echte Bildrate. Manche Displays melden 60 Hz und laufen mit 60,4. */
class Bildrate(private val gemeldet: Double) {
    private var zeit = 0.0
    private var bilder = 0L
    val hertz get() = if (bilder >= 60) bilder / zeit else gemeldet

    fun dazu(dtSekunden: Double) {
        val n = Math.round(dtSekunden * gemeldet)
        if (n in 1..3) { zeit += dtSekunden; bilder += n }
    }

    /** Streuung der Blitze im Bildraster: 0, wenn (fast) genau ganze Bilder zwischen den Blitzen liegen. */
    fun streuungMs(blitzHertz: Double): Double {
        val teiler = hertz / blitzHertz
        return if (Math.abs(teiler - Math.round(teiler)) < 0.002) 0.0 else 1000 / hertz / Math.sqrt(12.0)
    }

    /** Nächstgelegene Rate in 1/min, bei der der Blitz nicht zwischen Bildern springt. */
    fun ruhigeRate(blitzHertz: Double) = hertz / maxOf(2L, Math.round(hertz / blitzHertz)) * 60
}
