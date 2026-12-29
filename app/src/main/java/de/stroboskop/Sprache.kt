// Stroboskop – Drehzahlmessung mit Handyleuchte oder Display
// Copyright (C) 2026 die Autor:innen von Stroboskop
// SPDX-License-Identifier: GPL-3.0-or-later
package de.stroboskop

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import java.util.Locale

/** Sprachwahl in der App. Ohne Auswahl: Deutsch, wenn die Systemsprache Deutsch ist, sonst Englisch. */
object Sprache {
    private fun ablage(c: Context) = c.getSharedPreferences("sprache", Context.MODE_PRIVATE)

    /** "de", "en" oder leer für die Systemsprache. */
    fun gewaehlt(c: Context): String = ablage(c).getString("code", "") ?: ""

    fun setze(a: Activity, code: String) = ablage(a).edit().putString("code", code).apply()

    fun code(gewaehlt: String, system: String) = gewaehlt.ifEmpty { if (system == "de") "de" else "en" }

    /**
     * Erste Sprache des Systems. Nicht aus den App-Ressourcen lesen: Dort zieht Android eine übersetzte
     * Zweitsprache vor (Französisch, Deutsch ergäbe Deutsch).
     */
    @Suppress("DEPRECATION")
    private fun systemsprache(c: Context): Locale {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val m = c.getSystemService(LocaleManager::class.java)
            val liste = m?.applicationLocales?.takeIf { !it.isEmpty } ?: m?.systemLocales
            if (liste != null && !liste.isEmpty) return liste[0]
        }
        val k = Resources.getSystem().configuration
        return (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) k.locales[0] else k.locale) ?: Locale.ENGLISH
    }

    fun anwenden(basis: Context): Context {
        val system = systemsprache(basis)
        val code = code(gewaehlt(basis), system.language)
        // Region behalten, wenn die Sprache passt (de-AT, en-GB)
        val ziel = if (system.language == code) system else Locale(code)
        val nurSprache = Configuration().apply { fontScale = 0f; setLocale(ziel) }   // 0 = Schriftgröße des Systems
        return basis.createConfigurationContext(nurSprache)
    }
}
