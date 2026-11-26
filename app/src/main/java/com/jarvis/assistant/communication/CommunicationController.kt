package com.jarvis.assistant.communication

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import androidx.core.content.ContextCompat

data class JarvisContact(
    val name: String,
    val phoneNumber: String
)

class CommunicationController(
    private val context: Context
) {

    fun findContacts(name: String): List<JarvisContact> {
        if (!hasContactsPermission()) return emptyList()

        val contacts = mutableListOf<JarvisContact>()

        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        )

        val selection =
            "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?"

        val cursor = context.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            projection,
            selection,
            arrayOf("%${name.trim()}%"),
            "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
        )

        cursor?.use {
            val nameIndex = it.getColumnIndex(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME
            )
            val numberIndex = it.getColumnIndex(
                ContactsContract.CommonDataKinds.Phone.NUMBER
            )

            while (it.moveToNext()) {
                val contactName = it.getString(nameIndex) ?: continue
                val number = it.getString(numberIndex) ?: continue

                contacts.add(
                    JarvisContact(contactName, number)
                )
            }
        }

        return contacts.distinctBy { it.phoneNumber }
    }

    fun getContactNumber(name: String): String {
        if (!hasContactsPermission()) {
            return "Pro vyhledání kontaktu potřebuji povolení ke kontaktům."
        }

        val contacts = findContacts(name)

        return when (contacts.size) {
            0 -> "Kontakt $name jsem nenašel."
            1 -> "${contacts[0].name} má číslo ${contacts[0].phoneNumber}."
            else -> contacts.joinToString(
                separator = "\n",
                prefix = "Našel jsem více kontaktů:\n"
            ) {
                "${it.name}: ${it.phoneNumber}"
            }
        }
    }

    fun prepareCall(number: String): String {
        val cleanNumber = number.trim()

        if (!isValidPhoneNumber(cleanNumber)) {
            return "Telefonní číslo není platné."
        }

        return try {
            val intent = Intent(
                Intent.ACTION_DIAL,
                Uri.fromParts("tel", cleanNumber, null)
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            context.startActivity(intent)
            "Otevírám vytáčení čísla $cleanNumber. Hovor potvrď v telefonu."
        } catch (_: Exception) {
            "Vytáčení se nepodařilo otevřít."
        }
    }

    fun prepareCallContact(name: String): String {
        if (!hasContactsPermission()) {
            return "Pro vyhledání kontaktu potřebuji povolení ke kontaktům."
        }

        val contacts = findContacts(name)

        return when (contacts.size) {
            0 -> "Kontakt $name jsem nenašel."
            1 -> prepareCall(contacts[0].phoneNumber)
            else -> contacts.joinToString(
                separator = "\n",
                prefix = "Našel jsem více kontaktů. Vyber číslo:\n"
            ) {
                "${it.name}: ${it.phoneNumber}"
            }
        }
    }

    fun prepareSms(recipient: String, message: String): String {
        if (recipient.isBlank() || message.isBlank()) {
            return "Příjemce i text zprávy musí být vyplněné."
        }

        val contactNumber = if (hasContactsPermission()) {
            findContacts(recipient).let { contacts ->
                if (contacts.size == 1) contacts.first().phoneNumber
                else recipient
            }
        } else {
            recipient
        }

        return try {
            val intent = Intent(
                Intent.ACTION_SENDTO,
                Uri.fromParts("smsto", contactNumber, null)
            ).apply {
                putExtra("sms_body", message)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            context.startActivity(intent)
            "Připravil jsem SMS pro $recipient. Zkontroluj ji a odešli."
        } catch (_: Exception) {
            "SMS aplikaci se nepodařilo otevřít."
        }
    }

    fun prepareEmail(
        recipient: String?,
        subject: String?,
        body: String?
    ): String {
        return try {
            val intent = Intent(Intent.ACTION_SENDTO).apply {
                data = Uri.parse("mailto:")
                recipient?.takeIf { it.isNotBlank() }?.let {
                    putExtra(Intent.EXTRA_EMAIL, arrayOf(it))
                }
                subject?.let {
                    putExtra(Intent.EXTRA_SUBJECT, it)
                }
                body?.let {
                    putExtra(Intent.EXTRA_TEXT, it)
                }
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            context.startActivity(intent)
            "Otevírám přípravu e-mailu."
        } catch (_: Exception) {
            "E-mailovou aplikaci se nepodařilo otevřít."
        }
    }

    fun openWhatsApp(): String {
        return openPackage(
            "com.whatsapp",
            "WhatsApp"
        )
    }

    fun openTelegram(): String {
        return openPackage(
            "org.telegram.messenger",
            "Telegram"
        )
    }

    fun prepareWhatsAppMessage(
        phoneNumber: String,
        message: String
    ): String {
        if (!isValidPhoneNumber(phoneNumber) || message.isBlank()) {
            return "Telefonní číslo nebo zpráva nejsou platné."
        }

        val digits = phoneNumber.filter { it.isDigit() }

        return try {
            val uri = Uri.parse(
                "https://wa.me/$digits?text=${Uri.encode(message)}"
            )

            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                setPackage("com.whatsapp")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            context.startActivity(intent)
            "Připravil jsem zprávu ve WhatsApp. Před odesláním ji zkontroluj."
        } catch (_: Exception) {
            "WhatsApp není nainstalovaný nebo se nepodařilo otevřít chat."
        }
    }

    fun prepareTelegramMessage(
        username: String,
        message: String
    ): String {
        if (username.isBlank() || message.isBlank()) {
            return "Uživatelské jméno a zpráva musí být vyplněné."
        }

        val cleanUsername = username.removePrefix("@")

        return try {
            val uri = Uri.parse(
                "https://t.me/$cleanUsername?text=${Uri.encode(message)}"
            )

            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            context.startActivity(intent)
            "Otevírám Telegram s připravenou zprávou. Zkontroluj ji před odesláním."
        } catch (_: Exception) {
            "Telegram se nepodařilo otevřít."
        }
    }

    private fun openPackage(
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

    private fun hasContactsPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun isValidPhoneNumber(number: String): Boolean {
        val normalized = number.replace(Regex("""[\s()-]"""), "")
        return normalized.matches(Regex("""\+?[0-9]{6,20}"""))
    }
}
