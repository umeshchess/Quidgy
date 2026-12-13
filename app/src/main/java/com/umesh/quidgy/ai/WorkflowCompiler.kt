package com.umesh.quidgy.ai

import com.umesh.quidgy.core.CompilationResponse
import com.umesh.quidgy.core.WorkflowJson
import com.umesh.quidgy.widget.WidgetFontStyle
import com.umesh.quidgy.widget.WidgetTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.UUID

/**
 * Compiles a natural-language user prompt into a [CompilationResponse]
 * by calling the Gemini REST API with thinking enabled over [HttpURLConnection] on [Dispatchers.IO].
 */
class WorkflowCompiler {

    suspend fun compile(
        prompt: String,
        apiKey: String,
        model: String = DEFAULT_MODEL,
    ): Result<CompilationResponse> =
        withContext(Dispatchers.IO) {
            val trimmedPrompt = prompt.trim()
            if (trimmedPrompt.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("Prompt cannot be empty"))
            }

            val trimmedKey = apiKey.trim()
            if (trimmedKey.isEmpty()) {
                return@withContext Result.failure(
                    IllegalStateException("Gemini API key is not set. Tap Settings to add your key."),
                )
            }

            val resolvedModel = model.trim().ifEmpty { DEFAULT_MODEL }

            runCatching {
                val encodedModel = URLEncoder.encode(resolvedModel, "UTF-8")
                val encodedKey = URLEncoder.encode(trimmedKey, "UTF-8")
                val endpoint = URL(
                    "https://generativelanguage.googleapis.com/v1beta/models/$encodedModel:generateContent?key=$encodedKey",
                )
                val requestBody = buildRequestJson(trimmedPrompt)

                val connection = (endpoint.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                    connectTimeout = 15_000
                    readTimeout = 45_000
                    doOutput = true
                }

                try {
                    connection.outputStream.bufferedWriter(Charsets.UTF_8).use { writer ->
                        writer.write(requestBody)
                    }

                    val statusCode = connection.responseCode
                    val responseStream = if (statusCode in 200..299) {
                        connection.inputStream
                    } else {
                        connection.errorStream
                    }
                    val responseText = responseStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                        .orEmpty()

                    if (statusCode !in 200..299) {
                        val apiMessage = extractErrorMessage(responseText)
                        throw IllegalStateException(
                            apiMessage ?: "Gemini API request failed (HTTP $statusCode)",
                        )
                    }

                    val responseJsonText = extractCandidateText(responseText)
                        ?: throw IllegalStateException("Gemini returned an empty response")

                    val cleanedJson = stripMarkdownFences(responseJsonText)
                    val parsed = WorkflowJson.serializer.decodeFromString(
                        CompilationResponse.serializer(),
                        cleanedJson,
                    )

                    if (!parsed.supported) {
                        val reason = parsed.reason.trim().ifEmpty {
                            "This request cannot be performed with Quidgy's offline widget actions."
                        }
                        return@runCatching CompilationResponse(
                            supported = false,
                            reason = reason,
                            workflow = null,
                        )
                    }

                    val workflow = parsed.workflow
                        ?: throw IllegalStateException("Generated response marked supported=true without a workflow")

                    if (workflow.onSteps.isEmpty()) {
                        throw IllegalStateException("Generated workflow contained no executable steps")
                    }

                    val normalizedId = workflow.id.ifBlank {
                        "workflow_${UUID.randomUUID().toString().take(8)}"
                    }
                    val normalizedLabel = workflow.label.ifBlank { "Quidgy Shortcut" }
                    val normalizedPreset = WidgetTheme.fromName(
                        workflow.stylePreset.ifBlank { workflow.theme },
                    ).name
                    val normalizedFont = WidgetFontStyle.fromName(workflow.fontStyle).name
                    CompilationResponse(
                        supported = true,
                        reason = parsed.reason.trim(),
                        workflow = workflow.copy(
                            id = normalizedId,
                            label = normalizedLabel,
                            stylePreset = normalizedPreset,
                            theme = normalizedPreset,
                            fontStyle = normalizedFont,
                        ),
                    )
                } finally {
                    connection.disconnect()
                }
            }
        }

    private fun buildRequestJson(userPrompt: String): String {
        return buildJsonObject {
            putJsonObject("system_instruction") {
                putJsonArray("parts") {
                    addJsonObject {
                        put("text", SYSTEM_INSTRUCTION)
                    }
                }
            }
            putJsonArray("contents") {
                addJsonObject {
                    put("role", "user")
                    putJsonArray("parts") {
                        addJsonObject {
                            put("text", userPrompt)
                        }
                    }
                }
            }
            putJsonObject("generationConfig") {
                put("responseMimeType", "application/json")
                putJsonObject("thinkingConfig") {
                    put("thinkingLevel", "MEDIUM")
                }
            }
        }.toString()
    }

    private fun extractCandidateText(responseBody: String): String? {
        if (responseBody.isBlank()) return null
        val root = json.parseToJsonElement(responseBody).jsonObject
        val candidates = root["candidates"]?.jsonArray ?: return null
        val firstCandidate = candidates.firstOrNull()?.jsonObject ?: return null
        val parts = firstCandidate["content"]?.jsonObject?.get("parts")?.jsonArray ?: return null
        for (partElement in parts) {
            val partObj = partElement.jsonObject
            val isThought = partObj["thought"]?.jsonPrimitive?.booleanOrNull == true
            if (isThought) continue
            val text = partObj["text"]?.jsonPrimitive?.contentOrNull
            if (!text.isNullOrBlank()) {
                return text
            }
        }
        return null
    }

    private fun extractErrorMessage(responseBody: String): String? {
        if (responseBody.isBlank()) return null
        return runCatching {
            val root = json.parseToJsonElement(responseBody).jsonObject
            root["error"]?.jsonObject?.get("message")?.jsonPrimitive?.contentOrNull
        }.getOrNull()
    }

    private fun stripMarkdownFences(raw: String): String {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("```")) return trimmed
        return trimmed
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
    }

    companion object {
        const val DEFAULT_MODEL = "gemini-3.5-flash-lite"

        private val json = Json { ignoreUnknownKeys = true }

        val SYSTEM_INSTRUCTION = """
            You are Quidgy's offline shortcut compiler.
            Analyze the user's request carefully using Android's real APIs and Settings tables (Settings.Secure, Settings.System, Settings.Global).
            Respond with a single valid JSON object matching this exact wrapper schema:
            {
              "supported": <true or false>,
              "reason": "<short explanation>",
              "workflow": {
                "id": "<short_snake_case_id>",
                "label": "<short 1-3 word widget label>",
                "isToggle": <true or false>,
                "stylePreset": "<EDITORIAL_LIGHT | EDITORIAL_DARK | NOTHING_MONO | SAGE_MATTE | TERRACOTTA>",
                "fontStyle": "<SERIF | SANS | MONO | CURSIVE>",
                "onSteps": [ { "action": "<ActionType>", "params": { "<key>": "<string_value>" } } ],
                "offSteps": [ { "action": "<ActionType>", "params": { "<key>": "<string_value>" } } ]
              }
            }
            When "supported" is false, set "workflow" to null and explain why clearly in "reason".

            Use ONLY these supported ActionType enum values and their exact param keys:
            - TOGGLE_NETWORK_MODE: {}
            - SET_FLASHLIGHT: {"enabled": "true" | "false"}
            - SET_DND: {"enabled": "true" | "false"}
            - SET_BRIGHTNESS: {"level": "0".."100"}
            - LAUNCH_APP: {"package": "<android_package_name>"}
            - OPEN_URL: {"url": "https://..."}
            - PLAY_MEDIA: {"query": "<song, artist, or playlist name>", "package": "<optional_music_app_package>"}
            - SET_NIGHT_LIGHT: {"enabled": "true" | "false"}
            - OPEN_SYSTEM_SETTING: {"setting": "WIFI" | "BLUETOOTH" | "DISPLAY" | "BATTERY" | "SOUND"}
            - WHATSAPP_MESSAGE: {"contact": "<contact name or phone number>", "message": "<text message>"}
            - SET_ANDROID_SETTING: {"table": "SECURE" | "SYSTEM" | "GLOBAL", "key": "<setting_key>", "value": "<string_or_int_value>"}

            Rules:
            1. Return ONLY raw JSON matching the wrapper schema above. Do not wrap in markdown or arrays.
            2. Every value inside "params" MUST be a JSON string.
            3. Pick a clean matte "stylePreset" and "fontStyle" matching the mood of the shortcut (e.g., TERRACOTTA + SERIF for warm/reading/night light, SAGE_MATTE + SERIF for messaging/calm, NOTHING_MONO + MONO for network/system/tech tweaks, EDITORIAL_DARK + SERIF for media/sleep, EDITORIAL_LIGHT + SANS for daily utilities).
            4. For hidden Android UI/system tweaks (like status bar clock seconds -> SECURE: clock_seconds = "1"/"0", Night Light -> SECURE: night_display_activated = "1"/"0", auto-rotate -> SYSTEM: accelerometer_rotation = "1"/"0"), use SET_ANDROID_SETTING as a Toggle widget ("isToggle": true with "onSteps" and "offSteps").
            5. Whenever the user asks specifically for Night Light / Eye Comfort / Blue Light Filter, you may use SET_NIGHT_LIGHT or SET_ANDROID_SETTING(SECURE, night_display_activated)—NEVER SET_DND and NEVER OPEN_SYSTEM_SETTING.
            6. Set "isToggle": true when the user asks for a toggle, switch, or mode (e.g. Flashlight Toggle, Night Mode, Clock Seconds, Auto-Rotate, 4G/5G Switch) and populate appropriate "offSteps".
            7. Set "isToggle": false and "offSteps": [] for one-shot actions (e.g. launching an app, messaging someone on WhatsApp, opening a system setting, playing music, or opening a URL).
            8. When the user asks to message someone on WhatsApp (e.g., 'open WhatsApp and message Yuvan HI'), emit ONLY a single WHATSAPP_MESSAGE step with "contact" and "message"—do NOT emit a separate LAUNCH_APP or OPEN_URL step.
            9. Whenever the user asks to play a song, music, or playlist, ALWAYS use PLAY_MEDIA with the song name in "query"—NEVER use OPEN_URL with a YouTube search link. (Only include "package" in PLAY_MEDIA if the user named a specific music app.)
            10. If the user asks for multiple apps or actions (e.g., 'open Instagram and WhatsApp'), you MUST emit a separate step in onSteps (and offSteps if toggle) for EVERY requested app or action. Never drop any requested item.
            11. If the request truly cannot be done with the available actions, set "supported": false, set "workflow": null, and explain why in "reason". NEVER fake it by falling back to an unrelated screen like OPEN_SYSTEM_SETTING(DISPLAY) or SET_DND.
            12. Never invent unsupported ActionType values or extra fields.
        """.trimIndent()
    }
}
