package com.jarvis.assistant.ai

import com.jarvis.assistant.security.ApiKeyStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

data class GeminiMessage(
    val role: String,
    val text: String
)

class GeminiClient(
    private val apiKeyStore: ApiKeyStore
) {

    companion object {
        const val MODEL = "gemini-3.8-flash"

        private const val ENDPOINT =
            "https://generativelanguage.googleapis.com/v1beta/models/$MODEL:generateContent"

        private const val SYSTEM_INSTRUCTION = """
You are JARVIS, a personal AI assistant running on an Android phone.

Your personality:
- Speak naturally, intelligently and helpfully.
- Be friendly, calm, confident and concise.
- Respond in the language used by the user.
- Understand Czech and English and switch automatically.
- Address the user naturally without overusing their name.
- Give clear answers and practical instructions.
- Never claim to have performed an Android action unless the application confirms it.

Important:
- You are the online intelligence of JARVIS.
- Android device operations are handled separately by JARVIS.
- If an operation requires a device permission or user confirmation, explain that clearly.
- Never invent current information or pretend to have internet access beyond the information provided to you.
"""

        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .callTimeout(60, TimeUnit.SECONDS)
        .build()

    suspend fun generateReply(
        prompt: String,
        history: List<GeminiMessage> = emptyList()
    ): String = withContext(Dispatchers.IO) {

        val normalizedPrompt = prompt.trim()
        require(normalizedPrompt.isNotEmpty()) {
            "Zpráva nesmí být prázdná."
        }

        val apiKey = apiKeyStore.getApiKey()
            ?: throw IllegalStateException(
                "Gemini API klíč není nastaven. Přidej ho v nastavení JARVISu."
            )

        val contents = JSONArray()

        history.takeLast(20).forEach { message ->
            val role = when (message.role.lowercase()) {
                "assistant", "model" -> "model"
                "user" -> "user"
                else -> return@forEach
            }

            if (message.text.isNotBlank()) {
                contents.put(
                    JSONObject()
                        .put("role", role)
                        .put(
                            "parts",
                            JSONArray().put(
                                JSONObject().put("text", message.text)
                            )
                        )
                )
            }
        }

        contents.put(
            JSONObject()
                .put("role", "user")
                .put(
                    "parts",
                    JSONArray().put(
                        JSONObject().put("text", normalizedPrompt)
                    )
                )
        )

        val requestBody = JSONObject()
            .put(
                "systemInstruction",
                JSONObject().put(
                    "parts",
                    JSONArray().put(
                        JSONObject().put("text", SYSTEM_INSTRUCTION.trimIndent())
                    )
                )
            )
            .put("contents", contents)
            .put(
                "generationConfig",
                JSONObject()
                    .put("temperature", 0.7)
                    .put("maxOutputTokens", 4096)
            )
            .toString()
            .toRequestBody(JSON_MEDIA_TYPE)

        val request = Request.Builder()
            .url(ENDPOINT)
            .header("x-goog-api-key", apiKey)
            .header("Content-Type", "application/json")
            .post(requestBody)
            .build()

        httpClient.newCall(request).execute().use { response ->
            val responseText = response.body?.string().orEmpty()

            if (!response.isSuccessful) {
                val apiMessage = try {
                    JSONObject(responseText)
                        .optJSONObject("error")
                        ?.optString("message")
                } catch (_: Exception) {
                    null
                }

                throw IOException(
                    apiMessage?.takeIf { it.isNotBlank() }
                        ?: "Gemini API vrátilo chybu HTTP ${response.code}."
                )
            }

            val json = try {
                JSONObject(responseText)
            } catch (_: Exception) {
                throw IOException("Gemini vrátilo neplatnou odpověď.")
            }

            val candidates = json.optJSONArray("candidates")
                ?: throw IOException("Gemini nevrátilo žádnou odpověď.")

            if (candidates.length() == 0) {
                throw IOException("Gemini nevrátilo žádnou odpověď.")
            }

            val parts = candidates
                .optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts")
                ?: throw IOException("Odpověď Gemini neobsahuje text.")

            val answer = buildString {
                for (index in 0 until parts.length()) {
                    val part = parts.optJSONObject(index) ?: continue
                    val text = part.optString("text", "")
                    if (text.isNotBlank()) {
                        if (isNotEmpty()) append('\n')
                        append(text)
                    }
                }
            }.trim()

            if (answer.isEmpty()) {
                throw IOException("Gemini vrátilo prázdnou odpověď.")
            }

            answer
        }
    }
}
