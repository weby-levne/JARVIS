package com.jarvis.assistant.commands

import android.content.Context
import com.jarvis.assistant.calendar.CalendarController
import com.jarvis.assistant.communication.CommunicationController
import com.jarvis.assistant.device.AppController
import com.jarvis.assistant.device.DeviceController
import com.jarvis.assistant.media.MediaController
import com.jarvis.assistant.navigation.LocationController
import com.jarvis.assistant.navigation.NavigationController
import com.jarvis.assistant.time.TimeController

class JarvisCommandExecutor(context: Context) {

    private val app = AppController(context)
    private val device = DeviceController(context)
    private val communication = CommunicationController(context)
    private val media = MediaController(context)
    private val navigation = NavigationController(context)
    private val location = LocationController(context)
    private val calendar = CalendarController(context)
    private val time = TimeController(context)

    fun execute(command: JarvisCommand): String {
        return try {
            when (command) {
                is JarvisCommand.SetAlarm ->
                    time.setAlarm(command.hour, command.minute, command.label)

                is JarvisCommand.SetTimer ->
                    time.setTimer(command.durationMillis, command.label)

                JarvisCommand.CancelTimer ->
                    "Zrušení časovače závisí na aplikaci Hodiny. Otevři ji a zruš aktivní časovač."

                is JarvisCommand.OpenApp ->
                    app.openApp(command.appName)

                is JarvisCommand.OpenAppScreen ->
                    app.openApp(command.appName)

                JarvisCommand.GoHome ->
                    app.openHomeScreen()

                JarvisCommand.OpenRecentApps ->
                    "Otevření přehledu posledních aplikací není běžným aplikacím Androidu povoleno."

                is JarvisCommand.SetTorch ->
                    device.setTorch(command.enabled)

                JarvisCommand.OpenCamera ->
                    app.openCamera()

                JarvisCommand.TakeScreenshot ->
                    "Pořízení snímku obrazovky vyžaduje systémové oprávnění nebo potvrzení uživatele. Tato funkce zatím není propojena."

                JarvisCommand.LockScreen ->
                    "Uzamčení telefonu vyžaduje oprávnění správce zařízení nebo speciální systémovou službu. Tato funkce zatím není propojena."

                is JarvisCommand.CallContact ->
                    communication.prepareCallContact(command.name)

                is JarvisCommand.CallNumber ->
                    communication.prepareCall(command.number)

                is JarvisCommand.FindContact -> {
                    val contacts = communication.findContacts(command.name)
                    if (contacts.isEmpty()) {
                        "Kontakt ${command.name} jsem nenašel."
                    } else {
                        contacts.take(10).joinToString(
                            separator = "\n",
                            prefix = "Nalezené kontakty:\n"
                        ) { "${it.name}: ${it.phoneNumber}" }
                    }
                }

                is JarvisCommand.GetContactNumber ->
                    communication.getContactNumber(command.name)

                is JarvisCommand.SendSms ->
                    communication.prepareSms(command.recipient, command.message)

                is JarvisCommand.ReadSms ->
                    "Čtení SMS zatím není propojeno. Vyžaduje zvláštní oprávnění Androidu."

                is JarvisCommand.HandleCall ->
                    "Přijímání a odmítání hovorů je omezené na výchozí telefonní aplikaci a systémová oprávnění."

                is JarvisCommand.ComposeEmail ->
                    communication.prepareEmail(
                        command.recipient,
                        command.subject,
                        command.body
                    )

                JarvisCommand.OpenWhatsApp ->
                    communication.openWhatsApp()

                is JarvisCommand.WhatsAppChat ->
                    app.openWhatsAppChat(command.contact)

                is JarvisCommand.WhatsAppMessage ->
                    communication.prepareWhatsAppMessage(
                        command.contact,
                        command.message
                    )

                JarvisCommand.OpenTelegram ->
                    communication.openTelegram()

                is JarvisCommand.TelegramMessage ->
                    communication.prepareTelegramMessage(
                        command.contact,
                        command.message
                    )

                is JarvisCommand.SetAlarmEnabled ->
                    "Zapínání a vypínání existujících budíků závisí na konkrétní aplikaci Hodiny."

                is JarvisCommand.CreateReminder ->
                    calendar.createReminder(command.title, command.timeMillis)

                is JarvisCommand.CreateCalendarEvent ->
                    calendar.createEvent(
                        command.title,
                        command.startMillis,
                        command.endMillis,
                        command.location
                    )

                JarvisCommand.GetUpcomingEvents ->
                    calendar.getUpcomingEvents()

                JarvisCommand.GetDateTime ->
                    time.getDateTime()

                is JarvisCommand.SetVolume ->
                    device.setVolume(command.direction)

                is JarvisCommand.SetRingerMode ->
                    device.setRingerMode(command.mode)

                is JarvisCommand.OpenSettings ->
                    device.openSettings(command.setting)

                is JarvisCommand.SetBrightness ->
                    device.setBrightness(command.percent)

                is JarvisCommand.SetDoNotDisturb ->
                    device.setDoNotDisturb(command.enabled)

                JarvisCommand.OpenBatterySaver ->
                    device.openBatterySaver()

                JarvisCommand.GetBatteryStatus ->
                    device.getBatteryStatus()

                JarvisCommand.GetStorageStatus ->
                    device.getStorageStatus()

                JarvisCommand.GetDeviceName ->
                    device.getDeviceName()

                JarvisCommand.GetAndroidVersion ->
                    device.getAndroidVersion()

                JarvisCommand.GetInternetStatus ->
                    device.getInternetStatus()

                JarvisCommand.GetWifiStatus ->
                    device.getWifiStatus()

                JarvisCommand.GetBluetoothStatus ->
                    device.getBluetoothStatus()

                JarvisCommand.GetLocation ->
                    location.getCurrentLocation()

                JarvisCommand.MediaPlay ->
                    media.play()

                JarvisCommand.MediaPause ->
                    media.pause()

                JarvisCommand.MediaNext ->
                    media.next()

                JarvisCommand.MediaPrevious ->
                    media.previous()

                is JarvisCommand.OpenYouTube ->
                    app.openYouTube(command.query)

                JarvisCommand.OpenSpotify ->
                    app.openSpotify()

                is JarvisCommand.SearchMusic ->
                    app.searchMusic(command.query)

                is JarvisCommand.WebSearch ->
                    navigation.searchWeb(command.query)

                is JarvisCommand.OpenWebsite ->
                    navigation.openWebsite(command.url)

                is JarvisCommand.MapSearch ->
                    navigation.searchMaps(command.place)

                is JarvisCommand.StartNavigation ->
                    navigation.startNavigation(command.destination)

                is JarvisCommand.NearbySearch ->
                    navigation.searchNearby(command.category)

                is JarvisCommand.IdosSearch ->
                    navigation.searchIdos(command.from, command.to)

                JarvisCommand.GetWeather ->
                    navigation.searchWeather()

                is JarvisCommand.CurrentInformation ->
                    navigation.searchCurrentInformation(command.query)

                is JarvisCommand.Multiple ->
                    command.commands.joinToString("\n") { execute(it) }

                is JarvisCommand.Unknown ->
                    "Tomuto příkazu zatím nerozumím: ${command.originalText}"
            }
        } catch (exception: Exception) {
            "Příkaz se nepodařilo provést: ${exception.localizedMessage ?: "neznámá chyba"}"
        }
    }
}
