package com.jarvis.assistant.commands

import java.text.Normalizer
import java.util.Locale

class JarvisCommandParser {

    fun parse(input: String): JarvisCommand {
        val original = input.trim()
        if (original.isBlank()) return JarvisCommand.Unknown(original)

        val text = normalize(original)

        val parts = splitCommands(original)
        if (parts.size > 1) {
            val commands = parts.map { parseSingle(it) }
            if (commands.all { it !is JarvisCommand.Unknown }) {
                return JarvisCommand.Multiple(commands)
            }
        }

        return parseSingle(original)
    }

    private fun parseSingle(original: String): JarvisCommand {
        val text = normalize(original)

        fun has(vararg phrases: String) = phrases.any {
            text == normalize(it) || text.startsWith(normalize(it) + " ")
        }

        Regex("""(?:budik|alarm)\s+(?:na|at|for)?\s*(\d{1,2})(?::(\d{2}))?\s*(am|pm)?""")
            .find(text)?.let {
                var hour = it.groupValues[1].toIntOrNull() ?: return@let
                val minute = it.groupValues[2].toIntOrNull() ?: 0
                val period = it.groupValues[3]
                if (hour !in 0..23 || minute !in 0..59) return@let
                if (period == "pm" && hour in 1..11) hour += 12
                if (period == "am" && hour == 12) hour = 0
                return JarvisCommand.SetAlarm(hour, minute)
            }

        Regex("""(?:casovac|timer)\s+(?:na|for)?\s*(\d+)\s*(sekund|sekunda|sekundy|second|seconds|minut|minuta|minuty|minute|minutes|hodin|hodina|hodiny|hour|hours)""")
            .find(text)?.let {
                val amount = it.groupValues[1].toLongOrNull() ?: return@let
                val unit = it.groupValues[2]
                val multiplier = when {
                    unit.startsWith("sekund") || unit.startsWith("second") -> 1_000L
                    unit.startsWith("minut") || unit.startsWith("minute") -> 60_000L
                    else -> 3_600_000L
                }
                if (amount > 0 && amount <= 86_400_000L / multiplier) {
                    return JarvisCommand.SetTimer(amount * multiplier)
                }
            }

        if (has("zrus casovac", "cancel timer", "stop timer")) return JarvisCommand.CancelTimer
        if (has("zapni baterku", "zapni svitilnu", "turn on flashlight", "turn on torch")) return JarvisCommand.SetTorch(true)
        if (has("vypni baterku", "vypni svitilnu", "turn off flashlight", "turn off torch")) return JarvisCommand.SetTorch(false)
        if (has("otevri fotoaparat", "spust fotoaparat", "open camera", "take me to camera")) return JarvisCommand.OpenCamera
        if (has("udelej screenshot", "porid screenshot", "take screenshot", "capture screen")) return JarvisCommand.TakeScreenshot
        if (has("domu", "na domovskou obrazovku", "go home", "home screen")) return JarvisCommand.GoHome
        if (has("otevri posledni aplikace", "recent apps", "show recent apps")) return JarvisCommand.OpenRecentApps
        if (has("zamkni telefon", "lock my phone", "lock screen")) return JarvisCommand.LockScreen

        if (has("kolik je hodin", "jaky je cas", "what time is it", "tell me the time",
                "jake je datum", "kolikateho je dnes", "what is the date")) return JarvisCommand.GetDateTime
        if (has("stav baterie", "kolik mam baterie", "battery status", "battery level")) return JarvisCommand.GetBatteryStatus
        if (has("volne uloziste", "kolik mam mista", "storage status", "free storage")) return JarvisCommand.GetStorageStatus
        if (has("nazev telefonu", "jaky mam telefon", "device name")) return JarvisCommand.GetDeviceName
        if (has("verze androidu", "android version")) return JarvisCommand.GetAndroidVersion
        if (has("internet", "internet connection", "jsem online")) return JarvisCommand.GetInternetStatus
        if (has("stav wifi", "wifi status")) return JarvisCommand.GetWifiStatus
        if (has("stav bluetooth", "bluetooth status")) return JarvisCommand.GetBluetoothStatus
        if (has("moje poloha", "kde jsem", "my location", "where am i")) return JarvisCommand.GetLocation

        if (has("zesil zvuk", "zvys hlasitost", "volume up", "turn up volume")) return JarvisCommand.SetVolume(VolumeDirection.UP)
        if (has("ztis zvuk", "sniz hlasitost", "volume down", "turn down volume")) return JarvisCommand.SetVolume(VolumeDirection.DOWN)
        if (has("ztis telefon", "vypni zvuk", "mute phone", "mute volume")) return JarvisCommand.SetVolume(VolumeDirection.MUTE)
        if (has("vibrace", "zapni vibrace", "vibrate mode")) return JarvisCommand.SetRingerMode(RingerMode.VIBRATE)
        if (has("normalni zvuk", "zapni zvuk", "normal sound")) return JarvisCommand.SetRingerMode(RingerMode.NORMAL)
        if (has("usporny rezim", "battery saver", "open battery saver")) return JarvisCommand.OpenBatterySaver
        if (has("zapni nerusit", "turn on do not disturb")) return JarvisCommand.SetDoNotDisturb(true)
        if (has("vypni nerusit", "turn off do not disturb")) return JarvisCommand.SetDoNotDisturb(false)

        val brightness = Regex("""(?:jas|brightness)\s*(?:na|to)?\s*(\d{1,3})""").find(text)
        if (brightness != null) return JarvisCommand.SetBrightness(
            brightness.groupValues[1].toInt().coerceIn(0, 100)
        )

        if (has("wifi nastaveni", "nastaveni wifi", "open wifi settings")) return JarvisCommand.OpenSettings(PhoneSetting.WIFI)
        if (has("bluetooth nastaveni", "nastaveni bluetooth", "open bluetooth settings")) return JarvisCommand.OpenSettings(PhoneSetting.BLUETOOTH)
        if (has("nastaveni zvuku", "open sound settings")) return JarvisCommand.OpenSettings(PhoneSetting.SOUND)
        if (has("nastaveni displeje", "open display settings")) return JarvisCommand.OpenSettings(PhoneSetting.DISPLAY)
        if (has("nastaveni baterie", "open battery settings")) return JarvisCommand.OpenSettings(PhoneSetting.BATTERY)
        if (has("otevri nastaveni", "open settings")) return JarvisCommand.OpenSettings(PhoneSetting.GENERAL)

        if (has("prehraj hudbu", "play music", "pokračuj v hudbe", "resume music")) return JarvisCommand.MediaPlay
        if (has("pozastav hudbu", "pause music", "stop music")) return JarvisCommand.MediaPause
        if (has("dalsi skladba", "next song", "next track", "skip song")) return JarvisCommand.MediaNext
        if (has("predchozi skladba", "previous song", "previous track")) return JarvisCommand.MediaPrevious
        if (has("otevri youtube", "open youtube")) return JarvisCommand.OpenYouTube()
        if (has("otevri spotify", "open spotify")) return JarvisCommand.OpenSpotify

        Regex("""(?:vyhledej video na youtube|search youtube for)\s+(.+)""").find(text)?.let {
            return JarvisCommand.OpenYouTube(it.groupValues[1])
        }
        Regex("""(?:vyhledej skladbu|najdi pisnicku|search music for)\s+(.+)""").find(text)?.let {
            return JarvisCommand.SearchMusic(it.groupValues[1])
        }

        Regex("""(?:zavolej|volej|call|phone)\s+(?:na\s+)?(.+)""").find(text)?.let {
            val target = it.groupValues[1].trim()
            if (target.matches(Regex("""[+0-9][0-9 +()\-]{5,}"""))) return JarvisCommand.CallNumber(target)
            return JarvisCommand.CallContact(target)
        }

        Regex("""(?:najdi kontakt|vyhledej kontakt|find contact)\s+(.+)""").find(text)?.let {
            return JarvisCommand.FindContact(it.groupValues[1])
        }
        Regex("""(?:jake je cislo|telefonni cislo|number of)\s+(.+)""").find(text)?.let {
            return JarvisCommand.GetContactNumber(it.groupValues[1])
        }

        parseSms(original)?.let { return it }

        Regex("""(?:otevri|spust|open|launch)\s+whatsapp""").find(text)?.let {
            return JarvisCommand.OpenWhatsApp
        }
        Regex("""(?:otevri|spust|open|launch)\s+telegram""").find(text)?.let {
            return JarvisCommand.OpenTelegram
        }
        Regex("""(?:otevri|spust|open|launch)\s+spotify""").find(text)?.let {
            return JarvisCommand.OpenSpotify
        }

        Regex("""(?:otevri|spust|open|launch)\s+(.+)""").find(text)?.let {
            val app = it.groupValues[1].trim()
            if (app.isNotBlank()) return JarvisCommand.OpenApp(app)
        }

        Regex("""(?:vyhledej|hledej na internetu|search the web for|google)\s+(.+)""").find(text)?.let {
            return JarvisCommand.WebSearch(it.groupValues[1])
        }
        Regex("""(?:otevri webovou stranku|open website)\s+(.+)""").find(text)?.let {
            return JarvisCommand.OpenWebsite(it.groupValues[1])
        }
        Regex("""(?:naviguj do|navigace do|navigate to|directions to)\s+(.+)""").find(text)?.let {
            return JarvisCommand.StartNavigation(it.groupValues[1])
        }
        Regex("""(?:najdi na mape|hledej na mape|search maps for)\s+(.+)""").find(text)?.let {
            return JarvisCommand.MapSearch(it.groupValues[1])
        }
        Regex("""(?:najdi pobliz|nejblizsi|nearby)\s+(.+)""").find(text)?.let {
            return JarvisCommand.NearbySearch(it.groupValues[1])
        }
        Regex("""(?:spojeni|spojeni z|idos)\s+(?:z\s+)?(.+?)\s+(?:do|to)\s+(.+)""").find(text)?.let {
            return JarvisCommand.IdosSearch(it.groupValues[1], it.groupValues[2], null)
        }
        if (has("pocasi", "jake je pocasi", "weather")) return JarvisCommand.GetWeather
        Regex("""(?:aktualni informace o|current information about)\s+(.+)""").find(text)?.let {
            return JarvisCommand.CurrentInformation(it.groupValues[1])
        }

        return JarvisCommand.Unknown(original)
    }

    private fun parseSms(original: String): JarvisCommand.SendSms? {
        val patterns = listOf(
            Regex("""(?:napi[sš]|po[sš]li|ode[sš]li)\s+(?:sms\s+)?(.+?),?\s*(?:[zž]e|s\s+textem)\s+(.+)""", RegexOption.IGNORE_CASE),
            Regex("""send\s+(?:a\s+)?(?:text|sms)\s+to\s+(.+?)\s+(?:saying|that)\s+(.+)""", RegexOption.IGNORE_CASE)
        )

        for (pattern in patterns) {
            val match = pattern.find(original) ?: continue
            val recipient = match.groupValues[1].trim().trimEnd(',')
            val message = match.groupValues[2].trim()
            if (recipient.isNotBlank() && message.isNotBlank()) {
                return JarvisCommand.SendSms(recipient, message)
            }
        }
        return null
    }

    private fun splitCommands(input: String): List<String> {
        return input.split(
            Regex("""\s+(?:a potom|a pak|potom|pak|and then|then)\s+""", RegexOption.IGNORE_CASE)
        ).map { it.trim() }.filter { it.isNotBlank() }
    }

    private fun normalize(value: String): String {
        return Normalizer.normalize(value.lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .replace(Regex("""[^\p{L}\p{N}+():.%\- ]"""), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
