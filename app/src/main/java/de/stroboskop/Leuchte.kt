// Stroboskop – Drehzahlmessung mit Handyleuchte oder Display
// Copyright (C) 2026 die Autor:innen von Stroboskop
// SPDX-License-Identifier: GPL-3.0-or-later
package de.stroboskop

import android.annotation.SuppressLint
import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Build
import android.os.Process
import java.util.concurrent.locks.LockSupport
import kotlin.math.sqrt

/** Messwerte der letzten Sekunde. */
data class Messung(val hertz: Double, val streuungMs: Double, val ausgelassen: Int)

/**
 * Blitzt die Kameraleuchte aus einem eigenen Thread nach absolutem Zeitraster.
 * Braucht Android 6; auf älteren Geräten ist [vorhanden] falsch und es bleibt das Display.
 */
@SuppressLint("NewApi")   // ohne id (vor Android 6) startet nie ein Lauf
class Leuchte(
    private val context: Context,
    private val melden: (Messung) -> Unit,
    private val fehler: (String) -> Unit,
) {
    private val kamera = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    private var id: String? = suche()

    /** Erste Kamera mit Leuchte, hinten bevorzugt. Einzelne defekte Kamera-Einträge werden übersprungen. */
    private fun suche(): String? {
        if (kamera == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return null
        val ids = try { kamera.cameraIdList } catch (_: Exception) { return null }
        val mitBlitz = ids.mapNotNull { i ->
            val c = try { kamera.getCameraCharacteristics(i) } catch (_: Exception) { return@mapNotNull null }
            if (c.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) != true) null
            else i to c.get(CameraCharacteristics.LENS_FACING)
        }
        return (mitBlitz.firstOrNull { it.second == CameraCharacteristics.LENS_FACING_BACK }
            ?: mitBlitz.firstOrNull())?.first
    }

    /** Erneut suchen, falls der Kameradienst beim ersten Mal nicht bereit war. */
    fun neuSuchen() { if (id == null) id = suche() }

    val vorhanden get() = id != null
    @Volatile var hertz = 20.0
    @Volatile var blitzMs = 2
    private var lauf: Lauf? = null

    fun start() {
        val cam = id ?: return
        if (lauf != null) return
        lauf = Lauf(kamera ?: return, cam).also { it.start() }
    }

    fun stopp() {
        val alt = lauf ?: return
        lauf = null
        alt.aktiv = false
        LockSupport.unpark(alt)
        alt.join(500)   // sonst könnte ein alter Thread die Leuchte nach einem Neustart ausschalten
    }

    private inner class Lauf(val kamera: CameraManager, val cam: String) : Thread("Leuchte") {
        @Volatile var aktiv = true

        override fun run() {
            Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_DISPLAY)
            try {
                schleife()
            } catch (e: Exception) {
                if (aktiv) fehler(context.getString(R.string.leuchte_fehler, e.message ?: e.javaClass.simpleName))
            } finally {
                try { kamera.setTorchMode(cam, false) } catch (_: Exception) {}
            }
        }

        private fun schleife() {
            var soll = System.nanoTime() + 20_000_000L
            var fensterStart = 0L
            var anzahl = 0; var ausgelassen = 0
            var summe = 0.0; var quadrat = 0.0
            while (aktiv) {
                warteBis(soll)
                if (!aktiv) return
                kamera.setTorchMode(cam, true)
                val an = System.nanoTime()
                // Höchstens die halbe Periode, sonst bleibt die Leuchte bei hoher Rate an.
                warteBis(an + minOf(blitzMs * 1_000_000L, (0.5e9 / hertz).toLong()))
                kamera.setTorchMode(cam, false)

                if (fensterStart == 0L) fensterStart = an
                else {
                    val verzug = (an - soll) / 1e6
                    anzahl++; summe += verzug; quadrat += verzug * verzug
                    val dauer = an - fensterStart
                    if (dauer >= 1_000_000_000L) {
                        val mittel = summe / anzahl
                        melden(Messung(anzahl * 1e9 / dauer,
                            sqrt(maxOf(0.0, quadrat / anzahl - mittel * mittel)), ausgelassen))
                        fensterStart = an; anzahl = 0; ausgelassen = 0; summe = 0.0; quadrat = 0.0
                    }
                }
                // Zu spät: Blitze auslassen, aber im Raster bleiben, damit das Bild nicht springt.
                val periode = (1e9 / hertz).toLong()
                soll += periode
                val jetzt = System.nanoTime()
                while (soll < jetzt) { soll += periode; ausgelassen++ }
            }
        }

        private fun warteBis(ziel: Long) {
            while (aktiv) {
                val rest = ziel - System.nanoTime()
                if (rest <= 0) return
                if (rest > 2_500_000L) LockSupport.parkNanos(rest - 2_000_000L)   // letzte 2 ms aktiv warten
            }
        }
    }
}
