// Stroboskop – Drehzahlmessung mit Handyleuchte oder Display
// Copyright (C) 2026 die Autor:innen von Stroboskop
// SPDX-License-Identifier: GPL-3.0-or-later
import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "de.stroboskop"
    compileSdk = 35
    defaultConfig {
        applicationId = "io.github.kmaritime.stroboskop"
        minSdk = 21          // Android 5; die Leuchte gibt es ab Android 6 (setTorchMode)
        targetSdk = 35
        versionCode = 4
        versionName = "1.3"
    }
    // Eigener Schlüssel, falls vorhanden (liegt nie im Repository); sonst der Debug-Schlüssel des Rechners.
    val signatur = file(System.getenv("STROBOSKOP_SIGNING") ?: "${System.getProperty("user.home")}/.config/stroboskop/signing.properties")
    if (signatur.exists()) signingConfigs.create("release") {
        val p = Properties().apply { signatur.inputStream().use { load(it) } }
        storeFile = file(p.getProperty("storeFile"))
        storePassword = p.getProperty("storePassword")
        keyAlias = p.getProperty("keyAlias")
        keyPassword = p.getProperty("storePassword")
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { buildConfig = true }
    kotlinOptions { jvmTarget = "17" }
}

dependencies { testImplementation("junit:junit:4.13.2") }
