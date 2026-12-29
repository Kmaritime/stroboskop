// Stroboskop – Drehzahlmessung mit Handyleuchte oder Display
// Copyright (C) 2026 die Autor:innen von Stroboskop
// SPDX-License-Identifier: GPL-3.0-or-later
package de.stroboskop

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.view.Choreographer
import android.view.View

/** Weiße Fläche, die für genau ein Bild aufleuchtet. */
class BlitzView(context: Context, private val melden: (Messung) -> Unit) : View(context),
    Choreographer.FrameCallback {
    var hertz = 20.0
    var bildrate = 60.0
        set(wert) { if (wert != field) { field = wert; echt = Bildrate(wert) } }
    var echt = Bildrate(60.0)
        private set
    private val takt = Bildtakt()
    private var laeuft = false
    private var hell = false
    private var letztes = 0L
    private var fensterStart = 0L
    private var anzahl = 0
    private var ausgelassen = 0

    fun start() {
        if (laeuft) return
        laeuft = true; letztes = 0; fensterStart = 0; anzahl = 0; ausgelassen = 0
        takt.zurueck()
        visibility = VISIBLE
        // Displays mit variabler Bildrate nicht herunterschalten lassen
        if (android.os.Build.VERSION.SDK_INT >= 35) requestedFrameRate = bildrate.toFloat()
        Choreographer.getInstance().postFrameCallback(this)
    }

    fun stopp() {
        laeuft = false; hell = false
        Choreographer.getInstance().removeFrameCallback(this)
        visibility = GONE
    }

    override fun doFrame(zeit: Long) {
        if (!laeuft) return
        val dt = if (letztes == 0L) 0.0 else (zeit - letztes) / 1e9
        letztes = zeit
        echt.dazu(dt)
        if (dt * bildrate > 1.5) ausgelassen += Math.round(dt * bildrate).toInt() - 1
        val neu = takt.blitz(dt, hertz)
        if (neu) anzahl++
        if (neu != hell) { hell = neu; invalidate() }
        // Von Blitz zu Blitz über 3 s messen, sonst verfälscht das Bildraster die Anzeige.
        if (neu && fensterStart == 0L) { fensterStart = zeit; anzahl = 0 }
        else if (neu && zeit - fensterStart >= 3_000_000_000L) {
            melden(Messung(anzahl * 1e9 / (zeit - fensterStart), echt.streuungMs(hertz), ausgelassen))
            fensterStart = zeit; anzahl = 0; ausgelassen = 0
        }
        Choreographer.getInstance().postFrameCallback(this)
    }

    override fun onDraw(c: Canvas) = c.drawColor(if (hell) Color.WHITE else Color.BLACK)
}
