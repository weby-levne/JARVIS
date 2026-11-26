package com.jarvis.assistant.commands

sealed interface JarvisCommand {

    data class SetAlarm(
        val hour: Int,
        val minute: Int,
        val dateMillis: Long? = null,
        val label: String = "JARVIS"
    ) : JarvisCommand

    data class SetTimer(
        val durationMillis: Long,
        val label: String = "JARVIS"
    ) : JarvisCommand

    data object CancelTimer : JarvisCommand

    data class OpenApp(val appName: String) : JarvisCommand
    data class OpenAppScreen(val appName: String, val screen: String) : JarvisCommand
    data object GoHome : JarvisCommand
    data object OpenRecentApps : JarvisCommand
    data class SetTorch(val enabled: Boolean) : JarvisCommand
    data object OpenCamera : JarvisCommand
    data object TakeScreenshot : JarvisCommand
    data object LockScreen : JarvisCommand

    data class CallContact(val name: String) : JarvisCommand
    data class CallNumber(val number: String) : JarvisCommand
    data class FindContact(val name: String) : JarvisCommand
    data class GetContactNumber(val name: String) : JarvisCommand
    data class SendSms(val recipient: String, val message: String) : JarvisCommand
    data class ReadSms(val limit: Int = 10) : JarvisCommand
    data class HandleCall(val accept: Boolean) : JarvisCommand

    data class ComposeEmail(
        val recipient: String?,
        val subject: String?,
        val body: String?
    ) : JarvisCommand

    data object OpenWhatsApp : JarvisCommand
    data class WhatsAppChat(val contact: String) : JarvisCommand
    data class WhatsAppMessage(val contact: String, val message: String) : JarvisCommand
    data object OpenTelegram : JarvisCommand
    data class TelegramMessage(val contact: String, val message: String) : JarvisCommand

    data class SetAlarmEnabled(val label: String, val enabled: Boolean) : JarvisCommand
    data class CreateReminder(val title: String, val timeMillis: Long?) : JarvisCommand
    data class CreateCalendarEvent(
        val title: String,
        val startMillis: Long?,
        val endMillis: Long?,
        val location: String?
    ) : JarvisCommand
    data object GetUpcomingEvents : JarvisCommand
    data object GetDateTime : JarvisCommand

    data class SetVolume(val direction: VolumeDirection) : JarvisCommand
    data class SetRingerMode(val mode: RingerMode) : JarvisCommand
    data class OpenSettings(val setting: PhoneSetting) : JarvisCommand
    data class SetBrightness(val percent: Int) : JarvisCommand
    data class SetDoNotDisturb(val enabled: Boolean) : JarvisCommand
    data object OpenBatterySaver : JarvisCommand
    data object GetBatteryStatus : JarvisCommand
    data object GetStorageStatus : JarvisCommand
    data object GetDeviceName : JarvisCommand
    data object GetAndroidVersion : JarvisCommand
    data object GetInternetStatus : JarvisCommand
    data object GetWifiStatus : JarvisCommand
    data object GetBluetoothStatus : JarvisCommand
    data object GetLocation : JarvisCommand

    data object MediaPlay : JarvisCommand
    data object MediaPause : JarvisCommand
    data object MediaNext : JarvisCommand
    data object MediaPrevious : JarvisCommand
    data class OpenYouTube(val query: String? = null) : JarvisCommand
    data object OpenSpotify : JarvisCommand
    data class SearchMusic(val query: String) : JarvisCommand

    data class WebSearch(val query: String) : JarvisCommand
    data class OpenWebsite(val url: String) : JarvisCommand
    data class MapSearch(val place: String) : JarvisCommand
    data class StartNavigation(val destination: String) : JarvisCommand
    data class NearbySearch(val category: String) : JarvisCommand
    data class IdosSearch(
        val from: String?,
        val to: String?,
        val departureMillis: Long?
    ) : JarvisCommand
    data object GetWeather : JarvisCommand
    data class CurrentInformation(val query: String) : JarvisCommand

    data class Multiple(val commands: List<JarvisCommand>) : JarvisCommand
    data class Unknown(val originalText: String) : JarvisCommand
}

enum class VolumeDirection {
    UP, DOWN, MUTE
}

enum class RingerMode {
    NORMAL, VIBRATE, SILENT
}

enum class PhoneSetting {
    WIFI, BLUETOOTH, SOUND, DISPLAY, BATTERY, GENERAL
}
