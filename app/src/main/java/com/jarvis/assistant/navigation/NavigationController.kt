package com.jarvis.assistant.navigation

import android.content.Context
import android.content.Intent
import android.net.Uri

class NavigationController(
    private val context: Context
) {

    fun searchWeb(query: String): String {
        if (query.isBlank()) return "Co mám vyhledat?"

        return openUrl(
            "https://www.google.com/search?q=${Uri.encode(query)}",
            "Vyhledávám na internetu: $query"
        )
    }

    fun openWebsite(address: String): String {
        val value = address.trim()
        if (value.isBlank()) return "Jakou stránku mám otevřít?"

        val url = if (
            value.startsWith("https://") ||
            value.startsWith("http://")
        ) {
            value
        } else {
            "https://$value"
        }

        return openUrl(url, "Otevírám stránku $value")
    }

    fun searchMaps(place: String): String {
        if (place.isBlank()) return "Jaké místo mám najít?"

        val uri = Uri.parse(
            "https://www.google.com/maps/search/?api=1&query=${Uri.encode(place)}"
        )

        return openUrl(uri.toString(), "Hledám místo: $place")
    }

    fun startNavigation(destination: String): String {
        if (destination.isBlank()) return "Kam chceš navigovat?"

        val uri = Uri.parse(
            "https://www.google.com/maps/dir/?api=1&destination=${Uri.encode(destination)}"
        )

        return openUrl(uri.toString(), "Otevírám navigaci do: $destination")
    }

    fun searchNearby(category: String): String {
        if (category.isBlank()) return "Co mám najít v okolí?"

        val uri = Uri.parse(
            "https://www.google.com/maps/search/?api=1&query=${Uri.encode(category)}"
        )

        return openUrl(uri.toString(), "Hledám v okolí: $category")
    }

    fun searchIdos(
        from: String?,
        to: String?
    ): String {
        if (from.isNullOrBlank() || to.isNullOrBlank()) {
            return "Potřebuji znát výchozí a cílovou zastávku nebo město."
        }

        val query = "IDOS spojení z $from do $to"

        return openUrl(
            "https://www.google.com/search?q=${Uri.encode(query)}",
            "Vyhledávám spojení z $from do $to."
        )
    }

    fun searchWeather(location: String? = null): String {
        val query = if (location.isNullOrBlank()) {
            "počasí dnes"
        } else {
            "počasí $location"
        }

        return openUrl(
            "https://www.google.com/search?q=${Uri.encode(query)}",
            "Vyhledávám aktuální počasí."
        )
    }

    fun searchCurrentInformation(query: String): String {
        if (query.isBlank()) return "Jaké informace hledáš?"

        return openUrl(
            "https://www.google.com/search?q=${Uri.encode(query)}",
            "Vyhledávám aktuální informace: $query"
        )
    }

    private fun openUrl(
        url: String,
        successMessage: String
    ): String {
        return try {
            val intent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse(url)
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            context.startActivity(intent)
            "$successMessage."
        } catch (_: Exception) {
            "Požadovanou stránku se nepodařilo otevřít."
        }
    }
}
