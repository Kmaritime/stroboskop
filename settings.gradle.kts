// Stroboskop – Drehzahlmessung mit Handyleuchte oder Display
// Copyright (C) 2026 die Autor:innen von Stroboskop
// SPDX-License-Identifier: GPL-3.0-or-later
pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
dependencyResolutionManagement { repositories { google(); mavenCentral() } }
rootProject.name = "stroboskop"
include(":app")
