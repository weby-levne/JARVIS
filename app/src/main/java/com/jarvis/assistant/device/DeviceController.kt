package com.jarvis.assistant.device

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.Settings
import android.app.NotificationManager
import android.provider.Settings.System.SCREEN_BRIGHTNESS
import android.provider.Settings.System.canWrite
import com.jarvis.assistant.commands.PhoneSetting
import com.jarvis.assistant.commands.RingerMode
import com.jarvis.assistant.commands.VolumeDirection
import com.jarvis.assistant.permissions.PermissionManager
import com.jarvis.assistant.permissions.SpecialPermission
import java.util.Locale

class DeviceController(
    private val context: Context,
    private val permissionManager: PermissionManager =
        PermissionManager(context)
) {

    fun setVolume(direction: VolumeDirection): String {
        val audio = context.getSystemService(
            Context.AUDIO_SERVICE
        ) as AudioManager

        val stream = AudioManager.STREAM_MUSIC

        when (direction) {
            VolumeDirection.UP -> audio.adjustStreamVolume(
                stream,
                AudioManager.ADJUST_RAISE,
                AudioManager.FLAG_SHOW_UI
            )

            VolumeDirection.DOWN -> audio.adjustStreamVolume(
                stream,
                AudioManager.ADJUST_LOWER,
                AudioManager.FLAG_SHOW_UI
            )

            VolumeDirection.MUTE -> audio.adjustStreamVolume(
                stream,
                AudioManager.ADJUST_MUTE,
                AudioManager.FLAG_SHOW_UI
            )
        }

        return when (direction) {
            VolumeDirection.UP -> "Zvyšuji hlasitost."
            VolumeDirection.DOWN -> "Snižuji hlasitost."
            VolumeDirection.MUTE -> "Ztišuji média."
        }
    }

    fun setRingerMode(mode: RingerMode): String {
        val audio = context.getSystemService(
            Context.AUDIO_SERVICE
        ) as AudioManager

        if (
            mode != RingerMode.NORMAL &&
            !permissionManager.isSpecialPermissionGranted(
                SpecialPermission.NOTIFICATION_POLICY
            )
        ) {
            openSpecialSettings(SpecialPermission.NOTIFICATION_POLICY)
            return "Pro změnu režimu Nerušit potřebuji přístup k zásadám oznámení. Otevřel jsem nastavení."
        }

        return try {
            when (mode) {
                RingerMode.NORMAL -> audio.ringerMode =
                    AudioManager.RINGER_MODE_NORMAL

                RingerMode.VIBRATE -> audio.ringerMode =
                    AudioManager.RINGER_MODE_VIBRATE

                RingerMode.SILENT -> audio.ringerMode =
                    AudioManager.RINGER_MODE_SILENT
            }

            when (mode) {
                RingerMode.NORMAL -> "Zapínám normální zvuk."
                RingerMode.VIBRATE -> "Zapínám vibrace."
                RingerMode.SILENT -> "Zapínám tichý režim."
            }
        } catch (_: SecurityException) {
            "Android nedovolil změnit režim zvuku."
        }
    }

    fun setTorch(enabled: Boolean): String {
        return try {
            val cameraManager = context.getSystemService(
                Context.CAMERA_SERVICE
            ) as CameraManager

            val cameraId = cameraManager.cameraIdList.firstOrNull {
                cameraManager.getCameraCharacteristics(it)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return "Telefon nemá dostupnou svítilnu."

            cameraManager.setTorchMode(cameraId, enabled)

            if (enabled) "Svítilna je zapnutá."
            else "Svítilna je vypnutá."
        } catch (_: SecurityException) {
            "Android nedovolil ovládat svítilnu. Zkontroluj oprávnění fotoaparátu."
        } catch (_: Exception) {
            "Svítilnu se nepodařilo ovládat."
        }
    }

    fun setBrightness(percent: Int): String {
        if (!canWrite(context)) {
            openSpecialSettings(SpecialPermission.WRITE_SETTINGS)
            return "Nejdříve povol JARVISu změnu systémových nastavení."
        }

        return try {
            val brightness = percent.coerceIn(1, 100) * 255 / 100

            Settings.System.putInt(
                context.contentResolver,
                SCREEN_BRIGHTNESS,
                brightness
            )

            "Jas displeje nastaven na ${percent.coerceIn(1, 100)} procent."
        } catch (_: Exception) {
            "Jas displeje se nepodařilo změnit."
        }
    }

    fun setDoNotDisturb(enabled: Boolean): String {
        val manager = context.getSystemService(
            Context.NOTIFICATION_SERVICE
        ) as NotificationManager

        if (
            !permissionManager.isSpecialPermissionGranted(
                SpecialPermission.NOTIFICATION_POLICY
            )
        ) {
            openSpecialSettings(SpecialPermission.NOTIFICATION_POLICY)
            return "Pro ovládání režimu Nerušit povol JARVISu přístup k zásadám oznámení."
        }

        return try {
            manager.setInterruptionFilter(
                if (enabled) {
                    NotificationManager.INTERRUPTION_FILTER_NONE
                } else {
                    NotificationManager.INTERRUPTION_FILTER_ALL
                }
            )

            if (enabled) {
                "Zapínám režim Nerušit."
            } else {
                "Vypínám režim Nerušit."
            }
        } catch (_: SecurityException) {
            "Android nedovolil změnit režim Nerušit."
        }
    }

    fun getBatteryStatus(): String {
        val battery = context.registerReceiver(
            null,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        ) ?: return "Stav baterie není dostupný."

        val level = battery.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = battery.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        val status = battery.getIntExtra(BatteryManager.EXTRA_STATUS, -1)

        if (level < 0 || scale <= 0) {
            return "Stav baterie není dostupný."
        }

        val percentage = level * 100 / scale

        val charging = when (status) {
            BatteryManager.BATTERY_STATUS_CHARGING -> "Telefon se nabíjí."
            BatteryManager.BATTERY_STATUS_FULL -> "Baterie je plně nabitá."
            else -> "Telefon se nenabíjí."
        }

        return "Baterie je nabitá na $percentage procent. $charging"
    }

    fun getStorageStatus(): String {
        return try {
            val stat = StatFs(Environment.getDataDirectory().path)
            val freeBytes = stat.availableBytes
            val totalBytes = stat.totalBytes

            "Volné místo: ${formatBytes(freeBytes)} z ${formatBytes(totalBytes)}."
        } catch (_: Exception) {
            "Informace o úložišti nejsou dostupné."
        }
    }

    fun getDeviceName(): String {
        return "${Build.MANUFACTURER} ${Build.MODEL}"
    }

    fun getAndroidVersion(): String {
        return "Android ${Build.VERSION.RELEASE}, API ${Build.VERSION.SDK_INT}."
    }

    fun getInternetStatus(): String {
        val manager = context.getSystemService(
            Context.CONNECTIVITY_SERVICE
        ) as ConnectivityManager

        val network = manager.activeNetwork
            ?: return "Telefon není připojen k síti."

        val capabilities = manager.getNetworkCapabilities(network)
            ?: return "Připojení k internetu není dostupné."

        val hasInternet = capabilities.hasCapability(
            NetworkCapabilities.NET_CAPABILITY_INTERNET
        )

        val validated = capabilities.hasCapability(
            NetworkCapabilities.NET_CAPABILITY_VALIDATED
        )

        return when {
            hasInternet && validated -> "Telefon má funkční připojení k internetu."
            hasInternet -> "Síť je připojená, ale internet není ověřený."
            else -> "Internet není dostupný."
        }
    }

    fun getWifiStatus(): String {
        val manager = context.getSystemService(
            Context.CONNECTIVITY_SERVICE
        ) as ConnectivityManager

        val network = manager.activeNetwork
            ?: return "Wi-Fi není právě používána."

        val capabilities = manager.getNetworkCapabilities(network)
            ?: return "Stav Wi-Fi není dostupný."

        return if (
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
        ) {
            "Telefon je připojen přes Wi-Fi."
        } else {
            "Telefon nepoužívá Wi-Fi připojení."
        }
    }

    fun getBluetoothStatus(): String {
        return try {
            val adapter = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = context.getSystemService(
                    Context.BLUETOOTH_SERVICE
                ) as android.bluetooth.BluetoothManager
                manager.adapter
            } else {
                @Suppress("DEPRECATION")
                android.bluetooth.BluetoothAdapter.getDefaultAdapter()
            }

            when {
                adapter == null -> "Bluetooth není v telefonu dostupný."
                adapter.isEnabled -> "Bluetooth je zapnutý."
                else -> "Bluetooth je vypnutý."
            }
        } catch (_: SecurityException) {
            "Pro zjištění stavu Bluetooth je potřeba oprávnění Bluetooth."
        }
    }

    fun openSettings(setting: PhoneSetting): String {
        val action = when (setting) {
            PhoneSetting.WIFI -> Settings.ACTION_WIFI_SETTINGS
            PhoneSetting.BLUETOOTH -> Settings.ACTION_BLUETOOTH_SETTINGS
            PhoneSetting.SOUND -> Settings.ACTION_SOUND_SETTINGS
            PhoneSetting.DISPLAY -> Settings.ACTION_DISPLAY_SETTINGS
            PhoneSetting.BATTERY -> Settings.ACTION_BATTERY_SAVER_SETTINGS
            PhoneSetting.GENERAL -> Settings.ACTION_SETTINGS
        }

        return openSystemActivity(action)
    }

    fun openBatterySaver(): String {
        return openSystemActivity(Settings.ACTION_BATTERY_SAVER_SETTINGS)
    }

    private fun openSpecialSettings(
        permission: SpecialPermission
    ) {
        context.startActivity(
            permissionManager.createPermissionSettingsIntent(permission)
        )
    }

    private fun openSystemActivity(action: String): String {
        return try {
            val intent = Intent(action).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            "Otevírám nastavení telefonu."
        } catch (_: Exception) {
            "Požadované nastavení se nepodařilo otevřít."
        }
    }

    private fun formatBytes(bytes: Long): String {
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        var value = bytes.toDouble()
        var index = 0

        while (value >= 1024 && index < units.lastIndex) {
            value /= 1024
            index++
        }

        return String.format(Locale.getDefault(), "%.1f %s", value, units[index])
    }
}
