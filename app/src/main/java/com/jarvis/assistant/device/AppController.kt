package com.jarvis.assistant.device

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.MediaStore
import android.speech.RecognizerIntent

class AppController(
    private val context: Context
) {

    fun openApp(name: String): String {
        val normalized = name.trim().lowercase()

        val knownPackages = mapOf(
            "youtube" to "com.google.android.youtube",
            "spotify" to "com.spotify.music",
            "whatsapp" to "com.whatsapp",
            "telegram" to "org.telegram.messenger",
            "gmail" to "com.google.android.gm",
            "mapy" to "com.google.android.apps.maps",
            "google maps" to "com.google.android.apps.maps"
        )

        val knownPackage = knownPackages[normalized]

        if (knownPackage != null) {
            return launchPackage(knownPackage, name)
        }

        val packageManager = context.packageManager
        val launcherIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }

        val apps = packageManager.queryIntentActivities(
            launcherIntent,
            PackageManager.MATCH_ALL
        )

        val match = apps.firstOrNull {
            it.loadLabel(packageManager).toString()
                .equals(name, ignoreCase = true)
        } ?: apps.firstOrNull {
            it.loadLabel(packageManager).toString()
                .contains(name, ignoreCase = true)
        }

        if (match == null) {
            return "Aplikaci $name jsem nenašel."
        }

        val launchIntent = packageManager.getLaunchIntentForPackage(
            match.activityInfo.packageName
        ) ?: return "Aplikaci $name nelze otevřít."

        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(launchIntent)

        return "Otevírám ${match.loadLabel(packageManager)}."
    }

    fun openYouTube(query: String? = null): String {
        return if (query.isNullOrBlank()) {
            launchPackage("com.google.android.youtube", "YouTube")
        } else {
            openUrl(
                "https://www.youtube.com/results?search_query=${Uri.encode(query)}",
                "Vyhledávám na YouTube: $query"
            )
        }
    }

    fun openSpotify(): String {
        return launchPackage("com.spotify.music", "Spotify")
    }

    fun searchMusic(query: String): String {
        return openUrl(
            "https://open.spotify.com/search/${Uri.encode(query)}",
            "Vyhledávám hudbu: $query"
        )
    }

    fun openWhatsAppChat(contact: String): String {
        val uri = Uri.parse("https://wa.me/?text=${Uri.encode("")}")

        return try {
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                setPackage("com.whatsapp")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            "Otevírám WhatsApp. Konkrétní chat vyžaduje telefonní číslo kontaktu."
        } catch (_: Exception) {
            "WhatsApp není nainstalovaný nebo ho nelze otevřít."
        }
    }

    fun openTelegram(): String {
        return launchPackage("org.telegram.messenger", "Telegram")
    }

    fun openMaps(place: String): String {
        val uri = Uri.parse(
            "geo:0,0?q=${Uri.encode(place)}"
        )

        return try {
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            "Vyhledávám v Mapách: $place."
        } catch (_: Exception) {
            openUrl(
                "https://www.google.com/maps/search/?api=1&query=${Uri.encode(place)}",
                "Otevírám mapy: $place"
            )
        }
    }

    fun navigateTo(destination: String): String {
        return openUrl(
            "https://www.google.com/maps/dir/?api=1&destination=${Uri.encode(destination)}",
            "Spouštím navigaci do: $destination"
        )
    }

    fun webSearch(query: String): String {
        return openUrl(
            "https://www.google.com/search?q=${Uri.encode(query)}",
            "Vyhledávám: $query"
        )
    }

    fun openWebsite(address: String): String {
        val normalized = address.trim()
        val url = if (
            normalized.startsWith("https://") ||
            normalized.startsWith("http://")
        ) {
            normalized
        } else {
            "https://$normalized"
        }

        return openUrl(url, "Otevírám stránku $address.")
    }

    fun openHomeScreen(): String {
        return try {
            val intent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_HOME)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            "Otevírám domovskou obrazovku."
        } catch (_: Exception) {
            "Domovskou obrazovku se nepodařilo otevřít."
        }
    }

    fun openCamera(): String {
        return try {
            val intent = Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            "Otevírám fotoaparát."
        } catch (_: Exception) {
            "Fotoaparát se nepodařilo otevřít."
        }
    }

    private fun launchPackage(
        packageName: String,
        displayName: String
    ): String {
        return try {
            val intent = context.packageManager
                .getLaunchIntentForPackage(packageName)
                ?: return "$displayName není nainstalovaný."

            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)

            "Otevírám $displayName."
        } catch (_: Exception) {
            "$displayName se nepodařilo otevřít."
        }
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
            "Odkaz se nepodařilo otevřít."
        }
    }
}
