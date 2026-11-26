package com.jarvis.assistant.permissions

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

enum class JarvisPermission(
    val androidPermission: String?
) {
    MICROPHONE(Manifest.permission.RECORD_AUDIO),
    CONTACTS(Manifest.permission.READ_CONTACTS),
    CAMERA(Manifest.permission.CAMERA),
    PHONE(Manifest.permission.CALL_PHONE),
    SMS_READ(Manifest.permission.READ_SMS),
    SMS_SEND(Manifest.permission.SEND_SMS),
    CALENDAR_READ(Manifest.permission.READ_CALENDAR),
    CALENDAR_WRITE(Manifest.permission.WRITE_CALENDAR),
    LOCATION_FINE(Manifest.permission.ACCESS_FINE_LOCATION),
    LOCATION_COARSE(Manifest.permission.ACCESS_COARSE_LOCATION),
    NOTIFICATIONS(
        if (Build.VERSION.SDK_INT >= 33) {
            Manifest.permission.POST_NOTIFICATIONS
        } else {
            null
        }
    ),
    BLUETOOTH_CONNECT(
        if (Build.VERSION.SDK_INT >= 31) {
            Manifest.permission.BLUETOOTH_CONNECT
        } else {
            null
        }
    ),
    NONE(null)
}

enum class SpecialPermission {
    WRITE_SETTINGS,
    NOTIFICATION_POLICY,
    NOTIFICATION_LISTENER,
    ACCESSIBILITY,
    DEVICE_ADMIN
}

class PermissionManager(
    private val context: Context
) {

    fun isGranted(permission: JarvisPermission): Boolean {
        val androidPermission = permission.androidPermission
            ?: return when (permission) {
                JarvisPermission.NOTIFICATIONS ->
                    NotificationManagerCompat.from(context).areNotificationsEnabled()

                else -> true
            }

        return ContextCompat.checkSelfPermission(
            context,
            androidPermission
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun missingPermissions(
        permissions: Collection<JarvisPermission>
    ): List<String> {
        return permissions
            .distinct()
            .filterNot(::isGranted)
            .mapNotNull { it.androidPermission }
    }

    fun hasAll(
        permissions: Collection<JarvisPermission>
    ): Boolean {
        return permissions.all(::isGranted)
    }

    fun isSpecialPermissionGranted(
        permission: SpecialPermission
    ): Boolean {
        return when (permission) {
            SpecialPermission.WRITE_SETTINGS ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    Settings.System.canWrite(context)
                } else {
                    true
                }

            SpecialPermission.NOTIFICATION_POLICY -> {
                val manager = context.getSystemService(
                    Context.NOTIFICATION_SERVICE
                ) as NotificationManager

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    manager.isNotificationPolicyAccessGranted
                } else {
                    true
                }
            }

            SpecialPermission.NOTIFICATION_LISTENER ->
                isNotificationListenerEnabled()

            SpecialPermission.ACCESSIBILITY ->
                isAccessibilityEnabled()

            SpecialPermission.DEVICE_ADMIN ->
                false
        }
    }

    fun createPermissionSettingsIntent(
        permission: SpecialPermission
    ): Intent {
        val action = when (permission) {
            SpecialPermission.WRITE_SETTINGS ->
                Settings.ACTION_MANAGE_WRITE_SETTINGS

            SpecialPermission.NOTIFICATION_POLICY ->
                Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS

            SpecialPermission.NOTIFICATION_LISTENER ->
                Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS

            SpecialPermission.ACCESSIBILITY ->
                Settings.ACTION_ACCESSIBILITY_SETTINGS

            SpecialPermission.DEVICE_ADMIN ->
                Settings.ACTION_SECURITY_SETTINGS
        }

        return Intent(action).apply {
            if (permission == SpecialPermission.WRITE_SETTINGS) {
                data = Uri.parse("package:${context.packageName}")
            }
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun openApplicationSettings(): Intent {
        return Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${context.packageName}")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    private fun isNotificationListenerEnabled(): Boolean {
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners"
        ) ?: return false

        return enabled.split(":").any {
            it.contains(context.packageName)
        }
    }

    private fun isAccessibilityEnabled(): Boolean {
        val enabled = Settings.Secure.getInt(
            context.contentResolver,
            Settings.Secure.ACCESSIBILITY_ENABLED,
            0
        ) == 1

        if (!enabled) return false

        val services = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false

        return services.contains(context.packageName, ignoreCase = true)
    }
}
