package com.jarvis.assistant.navigation

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat

class LocationController(
    private val context: Context
) {

    fun getCurrentLocation(): String {
        if (!hasLocationPermission()) {
            return "Pro zjištění polohy potřebuji povolení k poloze."
        }

        val manager = context.getSystemService(
            Context.LOCATION_SERVICE
        ) as LocationManager

        return try {
            val providers = manager.getProviders(true)

            val location = providers
                .mapNotNull { provider ->
                    try {
                        manager.getLastKnownLocation(provider)
                    } catch (_: SecurityException) {
                        null
                    }
                }
                .maxByOrNull { it.time }

            if (location == null) {
                return "Aktuální poloha zatím není dostupná. Zapni určování polohy a zkus to znovu."
            }

            val accuracy = location.accuracy.toInt()

            "Poloha telefonu:\n" +
                "Zeměpisná šířka: ${location.latitude}\n" +
                "Zeměpisná délka: ${location.longitude}\n" +
                "Přesnost přibližně: $accuracy metrů."
        } catch (_: SecurityException) {
            "Android nedovolil přístup k poloze."
        } catch (_: Exception) {
            "Polohu se nepodařilo zjistit."
        }
    }

    fun openLocationInMaps(): String {
        if (!hasLocationPermission()) {
            return "Pro zobrazení aktuální polohy potřebuji povolení k poloze."
        }

        val manager = context.getSystemService(
            Context.LOCATION_SERVICE
        ) as LocationManager

        return try {
            val location = manager.getProviders(true)
                .mapNotNull { provider ->
                    try {
                        manager.getLastKnownLocation(provider)
                    } catch (_: SecurityException) {
                        null
                    }
                }
                .maxByOrNull { it.time }
                ?: return "Aktuální poloha není dostupná."

            val uri = Uri.parse(
                "geo:${location.latitude},${location.longitude}?q=${location.latitude},${location.longitude}"
            )

            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            context.startActivity(intent)
            "Otevírám tvoji polohu v Mapách."
        } catch (_: Exception) {
            "Mapy se nepodařilo otevřít."
        }
    }

    fun openLocationSettings(): String {
        return try {
            val intent = Intent(
                Settings.ACTION_LOCATION_SOURCE_SETTINGS
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            context.startActivity(intent)
            "Otevírám nastavení polohy."
        } catch (_: Exception) {
            "Nastavení polohy se nepodařilo otevřít."
        }
    }

    private fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        return fine || coarse
    }
}
