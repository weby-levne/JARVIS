package com.jarvis.assistant.conversation

import com.jarvis.assistant.commands.JarvisCommand
import com.jarvis.assistant.commands.JarvisCommandParser

sealed interface ConversationResult {

    data class Execute(
        val command: JarvisCommand
    ) : ConversationResult

    data class Ask(
        val question: String
    ) : ConversationResult

    data class Confirm(
        val command: JarvisCommand,
        val question: String
    ) : ConversationResult

    data class Unknown(
        val originalText: String
    ) : ConversationResult

    data class Cancelled(
        val message: String
    ) : ConversationResult
}

class ConversationManager(
    private val parser: JarvisCommandParser = JarvisCommandParser()
) {

    private var pendingConfirmation: JarvisCommand? = null
    private var pendingSmsRecipient: String? = null

    fun process(input: String): ConversationResult {
        val text = input.trim()
        if (text.isBlank()) {
            return ConversationResult.Ask("Co pro tebe mohu udělat?")
        }

        val normalized = normalize(text)

        if (isCancellation(normalized)) {
            reset()
            return ConversationResult.Cancelled("Dobře, požadavek jsem zrušil.")
        }

        pendingConfirmation?.let { command ->
            if (isPositive(normalized)) {
                pendingConfirmation = null
                return ConversationResult.Execute(command)
            }

            if (isNegative(normalized)) {
                pendingConfirmation = null
                return ConversationResult.Cancelled("Akci jsem neprovedl.")
            }

            return ConversationResult.Ask(
                "Mám akci provést? Odpověz ano, nebo ne."
            )
        }

        pendingSmsRecipient?.let { recipient ->
            if (normalized.startsWith("zprava ") ||
                normalized.startsWith("message ")
            ) {
                val message = text.substringAfter(" ", "").trim()
                if (message.isNotBlank()) {
                    pendingSmsRecipient = null
                    return confirm(
                        JarvisCommand.SendSms(recipient, message)
                    )
                }
            }

            if (normalized.startsWith("ze ") ||
                normalized.startsWith("s textem ")
            ) {
                val message = text.substringAfter(" ", "").trim()
                if (message.isNotBlank()) {
                    pendingSmsRecipient = null
                    return confirm(
                        JarvisCommand.SendSms(recipient, message)
                    )
                }
            }

            return ConversationResult.Ask(
                "Co mám napsat příjemci $recipient?"
            )
        }

        val command = parser.parse(text)

        if (command is JarvisCommand.Unknown) {
            val recipient = incompleteSmsRecipient(normalized)
            if (recipient != null) {
                pendingSmsRecipient = recipient
                return ConversationResult.Ask(
                    "Co mám napsat příjemci $recipient?"
                )
            }

            return ConversationResult.Unknown(text)
        }

        return route(command)
    }

    fun confirm(accepted: Boolean): ConversationResult {
        val command = pendingConfirmation
            ?: return ConversationResult.Ask("Nemám žádnou akci k potvrzení.")

        pendingConfirmation = null

        return if (accepted) {
            ConversationResult.Execute(command)
        } else {
            ConversationResult.Cancelled("Akci jsem neprovedl.")
        }
    }

    fun reset() {
        pendingConfirmation = null
        pendingSmsRecipient = null
    }

    private fun route(command: JarvisCommand): ConversationResult {
        return when (command) {
            is JarvisCommand.CallContact,
            is JarvisCommand.CallNumber,
            is JarvisCommand.SendSms,
            is JarvisCommand.WhatsAppMessage,
            is JarvisCommand.TelegramMessage,
            is JarvisCommand.ComposeEmail -> confirm(command)

            is JarvisCommand.Multiple -> {
                if (command.commands.any { isSensitive(it) }) {
                    confirm(command)
                } else {
                    ConversationResult.Execute(command)
                }
            }

            else -> ConversationResult.Execute(command)
        }
    }

    private fun confirm(command: JarvisCommand): ConversationResult {
        pendingConfirmation = command
        return ConversationResult.Confirm(
            command,
            "Tato akce může někoho kontaktovat nebo připravit zprávu. Opravdu chceš pokračovat?"
        )
    }

    private fun isSensitive(command: JarvisCommand): Boolean {
        return when (command) {
            is JarvisCommand.CallContact,
            is JarvisCommand.CallNumber,
            is JarvisCommand.SendSms,
            is JarvisCommand.WhatsAppMessage,
            is JarvisCommand.TelegramMessage,
            is JarvisCommand.ComposeEmail -> true

            is JarvisCommand.Multiple ->
                command.commands.any { isSensitive(it) }

            else -> false
        }
    }

    private fun incompleteSmsRecipient(text: String): String? {
        val patterns = listOf(
            Regex("""^(?:napis|posli sms|odesli sms|send sms to)\s+(.+)$"""),
            Regex("""^(?:write to|text)\s+(.+)$""")
        )

        for (pattern in patterns) {
            val match = pattern.find(text) ?: continue
            val recipient = match.groupValues[1].trim()
            if (recipient.isNotBlank()) return recipient
        }

        return null
    }

    private fun isPositive(text: String): Boolean {
        return text in setOf(
            "ano", "jo", "jasne", "urcite", "potvrzuji",
            "proved", "udel to", "yes", "yeah", "sure",
            "confirm", "do it"
        )
    }

    private fun isNegative(text: String): Boolean {
        return text in setOf(
            "ne", "nechci", "neprovadej", "zamitnout",
            "no", "nope", "cancel", "dont"
        )
    }

    private fun isCancellation(text: String): Boolean {
        return text in setOf(
            "zrus", "zrus to", "storno", "stop",
            "cancel", "cancel it", "never mind"
        )
    }

    private fun normalize(value: String): String {
        return java.text.Normalizer.normalize(
            value.lowercase(java.util.Locale.ROOT),
            java.text.Normalizer.Form.NFD
        )
            .replace(Regex("\\p{Mn}+"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
