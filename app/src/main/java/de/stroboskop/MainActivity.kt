// Stroboskop – Drehzahlmessung mit Handyleuchte oder Display
// Copyright (C) 2026 die Autor:innen von Stroboskop
// SPDX-License-Identifier: GPL-3.0-or-later
package de.stroboskop

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.content.res.ColorStateList
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.*

class MainActivity : Activity() {
    private companion object {
        const val MIN = 120.0
        const val MAX = 3600.0
        val GRUND = Color.parseColor("#0D1013")
        val FLAECHE = Color.parseColor("#1C2229")
        val TEXT = Color.parseColor("#E8ECF0")
        val LEISE = Color.parseColor("#9AA6B2")
        val AKZENT = Color.parseColor("#FFB020")
        val ROT = Color.parseColor("#FF6B5E")
    }

    private val uhr = Handler(Looper.getMainLooper())
    private lateinit var leuchte: Leuchte
    private lateinit var blitz: BlitzView
    private lateinit var zahl: TextView
    private lateinit var status: TextView
    private lateinit var ergebnis: TextView
    private lateinit var liste: LinearLayout
    private lateinit var regler: SeekBar
    private lateinit var startKnopf: Button
    private lateinit var suchKnopf: Button
    private lateinit var mitLeuchte: Button
    private lateinit var mitDisplay: Button
    private lateinit var dauerZeile: View
    private lateinit var dauerText: TextView

    private var rate = 1200.0            // Blitze pro Minute
    private var display = false
    private var laeuft = false
    private var sucht = false
    private var bildrate = 60.0
    private val gemerkt = mutableListOf<Double>()

    private val obergrenze get() = if (display) minOf(MAX, blitz.echt.hertz * 30) else MAX
    private fun dp(x: Int) = (x * resources.displayMetrics.density).toInt()

    override fun attachBaseContext(basis: Context) = super.attachBaseContext(Sprache.anwenden(basis))

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        volumeControlStream = android.media.AudioManager.STREAM_MUSIC
        hoechsteBildrate()
        leuchte = Leuchte(this,
            { m -> runOnUiThread { if (laeuft && !display) zeigeMessung(m) } },
            { t -> runOnUiThread { stopp(); meldung(t, true) } })
        blitz = BlitzView(this) { m -> if (laeuft && display) zeigeMessung(m) }
        blitz.visibility = View.GONE
        setContentView(oberflaeche())
        val p = getPreferences(MODE_PRIVATE)
        rate = p.getFloat("rate", 1200f).toDouble()
        leuchte.blitzMs = p.getInt("dauer", 2)
        waehle(p.getBoolean("display", false) || !leuchte.vorhanden)
        zeigeDauer()
        p.getString("gemerkt", "")!!.split(";").mapNotNullTo(gemerkt) { it.toDoubleOrNull() }
        zeigeListe()
        if (!p.getBoolean("gewarnt", false)) warnung()
    }

    /** Höchste Bildrate bei unveränderter Auflösung anfordern. */
    @Suppress("DEPRECATION")
    private fun hoechsteBildrate() {
        val d = windowManager.defaultDisplay
        bildrate = d.refreshRate.toDouble()
        if (Build.VERSION.SDK_INT >= 35) window.setFrameRatePowerSavingsBalanced(false)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return
        val jetzt = d.mode
        val beste = d.supportedModes.filter {
            it.physicalWidth == jetzt.physicalWidth && it.physicalHeight == jetzt.physicalHeight
        }.maxByOrNull { it.refreshRate } ?: jetzt
        window.attributes = window.attributes.also { it.preferredDisplayModeId = beste.modeId }
    }

    @Suppress("DEPRECATION")
    private fun leseBildrate() {
        bildrate = windowManager.defaultDisplay.refreshRate.toDouble()
        blitz.bildrate = bildrate
    }

    /** Manche Displays wechseln die Bildrate im Betrieb (Energiesparen, Wärme, 60/90/120 Hz). */
    private val displayWaechter = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(id: Int) {}
        override fun onDisplayRemoved(id: Int) {}
        override fun onDisplayChanged(id: Int) {
            val alt = bildrate
            leseBildrate()
            if (alt != bildrate && display) { grenzen() }
        }
    }

    private fun warnung() {
        AlertDialog.Builder(this)
            .setTitle(R.string.warn_titel)
            .setMessage(R.string.warn_text)
            .setCancelable(false)
            .setPositiveButton(R.string.verstanden) { _, _ ->
                getPreferences(MODE_PRIVATE).edit().putBoolean("gewarnt", true).apply()
            }.show()
    }

    // ---------- Oberfläche ----------

    private fun text(s: String, groesse: Float, farbe: Int = TEXT) = TextView(this).apply {
        text = s; textSize = groesse; setTextColor(farbe)
    }

    private fun knopf(s: String, farbe: Int = FLAECHE, schrift: Int = TEXT, tun: () -> Unit) = Button(this).apply {
        text = s; isAllCaps = false; textSize = 16f; stateListAnimator = null
        minWidth = 0; minimumWidth = 0; setPadding(dp(4), 0, dp(4), 0)
        maxLines = 1; passeAn(this, 10, 16)
        faerbe(this, farbe, schrift)
        setOnClickListener { tun() }
    }

    /** Schrift an die Breite anpassen: kleine Displays und große Schrifteinstellung. */
    private fun passeAn(t: TextView, min: Int, max: Int) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            t.setAutoSizeTextTypeUniformWithConfiguration(min, max, 1, TypedValue.COMPLEX_UNIT_SP)
        else t.setTextSize(TypedValue.COMPLEX_UNIT_DIP, if (resources.configuration.screenWidthDp < 340) max * 0.8f else max.toFloat())
    }

    private fun faerbe(k: Button, farbe: Int, schrift: Int) {
        k.background = RippleDrawable(ColorStateList.valueOf(0x40FFFFFF),
            GradientDrawable().apply { setColor(farbe); cornerRadius = dp(8).toFloat() }, null)
        k.setTextColor(schrift)
    }

    private fun zeile(vararg v: View, hoehe: Int = 48) = LinearLayout(this).apply {
        v.forEachIndexed { i, k ->
            addView(k, LinearLayout.LayoutParams(0, dp(hoehe), 1f).apply { if (i > 0) leftMargin = dp(8) })
        }
    }

    private fun LinearLayout.dazu(v: View, oben: Int = 0) =
        addView(v, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(oben) })

    private fun oberflaeche(): View {
        mitLeuchte = knopf(getString(R.string.leuchte)) { waehle(false) }
        mitDisplay = knopf(getString(R.string.display)) { waehle(true) }

        dauerText = text("", 14f, LEISE)
        val dauerRegler = SeekBar(this).apply {
            max = 9; progress = getPreferences(MODE_PRIVATE).getInt("dauer", 2) - 1
            contentDescription = getString(R.string.blitzdauer)
            beiAenderung { leuchte.blitzMs = it + 1; zeigeDauer() }
        }
        dauerZeile = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            dazu(dauerText); dazu(dauerRegler, 4)
        }
        ergebnis = text("", 18f)
        liste = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        val inhalt = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
            dazu(zeile(mitLeuchte, mitDisplay))
            dazu(dauerZeile, 16)
            dazu(text(getString(R.string.gemerkte), 16f).apply { typeface = Typeface.DEFAULT_BOLD }, 20)
            dazu(ergebnis, 6)
            dazu(liste, 8)
            dazu(text(getString(R.string.so_misst_du), 16f).apply { typeface = Typeface.DEFAULT_BOLD }, 24)
            dazu(text(getString(R.string.anleitung), 15f, LEISE).apply { setLineSpacing(0f, 1.15f) }, 6)
            dazu(text(getString(R.string.sprache), 16f).apply { typeface = Typeface.DEFAULT_BOLD }, 24)
            dazu(zeile(*listOf("" to getString(R.string.sprache_system), "de" to "Deutsch", "en" to "English").map { (code, name) ->
                val gewaehlt = code == Sprache.gewaehlt(this@MainActivity)
                knopf(name, if (gewaehlt) AKZENT else FLAECHE, if (gewaehlt) Color.BLACK else TEXT) {
                    if (!gewaehlt) { Sprache.setze(this@MainActivity, code); recreate() }
                }.apply { isSelected = gewaehlt }
            }.toTypedArray()), 8)
            dazu(text(getString(R.string.ueber, BuildConfig.VERSION_NAME), 13f, LEISE), 24)
            dazu(knopf(getString(R.string.lizenz_anzeigen)) { zeigeLizenz() }.apply { minHeight = dp(48) }, 8)
        }
        val oben = FrameLayout(this).apply {
            addView(ScrollView(context).apply { addView(inhalt) }, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
            addView(blitz, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        }

        val klein = resources.configuration.screenHeightDp < 600
        zahl = text("", if (klein) 34f else 52f, AKZENT).apply {
            gravity = Gravity.CENTER; typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            fontFeatureSettings = "tnum"; includeFontPadding = false
        }
        status = text("", 13f, LEISE).apply { gravity = Gravity.CENTER; setLines(2) }
        regler = SeekBar(this).apply {
            contentDescription = getString(R.string.blitzrate)
            beiAenderung { suche(false); setze(MIN + it) }
        }
        suchKnopf = knopf(getString(R.string.suchlauf)) { suche(!sucht) }
        startKnopf = knopf(getString(R.string.start)) { if (laeuft) stopp() else start() }
        val unten = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(GRUND); setPadding(dp(12), dp(10), dp(12), dp(12))
            dazu(zahl)
            dazu(status, 2)
            dazu(regler, 4)
            dazu(zeile(*listOf(-100, -10, -1, 1, 10, 100).map { s ->
                knopf(if (s < 0) "−${-s}" else "+$s") { suche(false); setze(rate + s) }
            }.toTypedArray()), 8)
            dazu(zeile(suchKnopf, knopf(getString(R.string.merken)) { merke() }, startKnopf, hoehe = if (klein) 48 else 56), 8)
        }
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.BLACK)
            addView(oben, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
            addView(unten, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
            setOnApplyWindowInsetsListener { v, i -> raender(v, i); i }
        }
    }

    private fun zeigeLizenz() {
        val lizenz = assets.open("LICENSE.txt").bufferedReader().use { it.readText() }
        val feld = text(lizenz, 12f).apply { setPadding(dp(20), dp(12), dp(20), dp(12)) }
        AlertDialog.Builder(this).setTitle(R.string.lizenz_titel)
            .setView(ScrollView(this).apply { addView(feld) })
            .setPositiveButton(R.string.schliessen, null).show()
    }

    @Suppress("DEPRECATION")
    private fun raender(v: View, i: WindowInsets) = v.setPadding(i.systemWindowInsetLeft,
        i.systemWindowInsetTop, i.systemWindowInsetRight, i.systemWindowInsetBottom)

    private fun SeekBar.beiAenderung(tun: (Int) -> Unit) =
        setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar, wert: Int, vomNutzer: Boolean) { if (vomNutzer) tun(wert) }
            override fun onStartTrackingTouch(s: SeekBar) {}
            override fun onStopTrackingTouch(s: SeekBar) {}
        })

    // ---------- Bedienung ----------

    private fun waehle(mitDemDisplay: Boolean) {
        val lief = laeuft
        stopp()
        display = mitDemDisplay
        faerbe(mitLeuchte, if (display) FLAECHE else AKZENT, if (display) TEXT else Color.BLACK)
        faerbe(mitDisplay, if (display) AKZENT else FLAECHE, if (display) Color.BLACK else TEXT)
        mitLeuchte.isEnabled = leuchte.vorhanden
        if (!leuchte.vorhanden) { mitLeuchte.setText(R.string.keine_leuchte); mitLeuchte.setTextColor(LEISE) }
        dauerZeile.visibility = if (display) View.GONE else View.VISIBLE
        grenzen()
        if (lief) start()
    }

    private fun grenzen() {
        leseBildrate()
        regler.max = (obergrenze - MIN).toInt()
        setze(rate)
        if (!laeuft) meldung(if (display)
            getString(R.string.display_info, bildrate, obergrenze) +
                if (leuchte.vorhanden) "\n" + getString(R.string.leuchte_schaerfer) else ""
        else getString(R.string.bereit), false)
    }

    private fun setze(neu: Double) {
        rate = neu.coerceIn(MIN, obergrenze)
        leuchte.hertz = rate / 60
        blitz.hertz = rate / 60
        zahl.text = getString(R.string.rate, rate)
        regler.progress = Math.round(rate - MIN).toInt()
    }

    private fun start() {
        laeuft = true
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (display) {
            window.attributes = window.attributes.also { it.screenBrightness = 1f }
            grenzen()
            blitz.start()
        } else leuchte.start()
        meldung(getString(R.string.blitzt_mit, rate / 60), false)
        faerbe(startKnopf, ROT, Color.BLACK); startKnopf.setText(R.string.stopp)
    }

    private fun stopp() {
        suche(false)
        laeuft = false
        leuchte.stopp(); blitz.stopp()
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.attributes = window.attributes.also {
            it.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        }
        faerbe(startKnopf, AKZENT, Color.BLACK); startKnopf.setText(R.string.start)
        meldung(getString(R.string.bereit), false)
    }

    private val schritt = object : Runnable {
        override fun run() {
            if (!sucht) return
            setze(rate * (1 - 0.0015))          // rund 1,5 % pro Sekunde
            if (rate <= MIN) suche(false) else uhr.postDelayed(this, 100)
        }
    }

    private fun suche(an: Boolean) {
        if (an == sucht) return
        sucht = an
        uhr.removeCallbacks(schritt)
        suchKnopf.setText(if (an) R.string.halt else R.string.suchlauf)
        if (an) { if (!laeuft) start(); uhr.post(schritt) }
    }

    private fun merke() {
        suche(false)
        gemerkt.add(rate)
        zeigeListe()
        val e = Rechnung.drehzahl(gemerkt)
        Toast.makeText(this, if (e != null) getString(R.string.drehzahl, e.drehzahl)
            else getString(R.string.rate_gemerkt, rate), Toast.LENGTH_LONG).show()
    }

    private fun zeigeListe() {
        getPreferences(MODE_PRIVATE).edit().putString("gemerkt", gemerkt.joinToString(";")).apply()
        liste.removeAllViews()
        val e = Rechnung.drehzahl(gemerkt)
        ergebnis.setTextColor(if (e != null) AKZENT else LEISE)
        ergebnis.textSize = if (e != null) 24f else 15f
        ergebnis.text = when {
            e != null -> getString(R.string.drehzahl, e.drehzahl)
            gemerkt.isEmpty() -> getString(R.string.noch_keine)
            gemerkt.max() / gemerkt.min() < 1.02 -> getString(R.string.weiter_senken)
            else -> getString(R.string.passt_nicht)
        }
        gemerkt.forEachIndexed { i, r ->
            val was = when (val t = e?.teiler?.get(i)) {
                null -> getString(R.string.rate, r)
                1 -> getString(R.string.volle_drehzahl, r)
                else -> getString(R.string.teil_drehzahl, r, t)
            }
            liste.addView(LinearLayout(this).apply {
                gravity = Gravity.CENTER_VERTICAL
                addView(text(was, 16f), LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
                addView(knopf(getString(R.string.loeschen)) { gemerkt.removeAt(i); zeigeListe() },
                    LinearLayout.LayoutParams(dp(96), dp(48)))
            }, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { bottomMargin = dp(6) })
        }
    }

    private fun zeigeDauer() {
        dauerText.text = getString(R.string.dauer_text, leuchte.blitzMs)
    }

    private fun zeigeMessung(m: Messung) {
        if (display) regler.max = (obergrenze - MIN).toInt()   // echte Bildrate ist jetzt bekannt
        val zuLangsam = m.ausgelassen > 0 && m.hertz < rate / 60 * 0.97 && !sucht
        meldung(getString(R.string.messung, rate / 60, m.hertz, m.streuungMs) +
            if (zuLangsam) (if (display) "\n" + getString(R.string.bilder_fehlen)
                else "\n" + getString(R.string.zu_schnell))
            else if (display && m.streuungMs > 0) "\n" + getString(R.string.springt, blitz.echt.ruhigeRate(rate / 60))
            else "", zuLangsam)
    }

    private fun meldung(s: String, warnung: Boolean) {
        status.text = s; status.setTextColor(if (warnung) ROT else LEISE)
    }

    /** Lautstärketasten: fein nachstellen, gedrückt halten geht schneller. */
    override fun dispatchKeyEvent(e: KeyEvent): Boolean {
        val richtung = when (e.keyCode) {
            KeyEvent.KEYCODE_VOLUME_UP -> 1
            KeyEvent.KEYCODE_VOLUME_DOWN -> -1
            else -> return super.dispatchKeyEvent(e)
        }
        if (e.action == KeyEvent.ACTION_DOWN) { suche(false); setze(rate + richtung * if (e.repeatCount > 15) 5 else 1) }
        return true
    }

    override fun onResume() {
        super.onResume()
        leuchte.neuSuchen()
        mitLeuchte.isEnabled = leuchte.vorhanden
        if (leuchte.vorhanden) mitLeuchte.setText(R.string.leuchte)
        (getSystemService(DISPLAY_SERVICE) as DisplayManager).registerDisplayListener(displayWaechter, uhr)
        uhr.postDelayed({ if (!laeuft) grenzen() }, 500)
    }

    override fun onPause() {
        (getSystemService(DISPLAY_SERVICE) as DisplayManager).unregisterDisplayListener(displayWaechter)
        stopp()
        getPreferences(MODE_PRIVATE).edit().putFloat("rate", rate.toFloat())
            .putBoolean("display", display).putInt("dauer", leuchte.blitzMs).apply()
        super.onPause()
    }
}
