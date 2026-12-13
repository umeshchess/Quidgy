package com.umesh.quidgy.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
enum class ActionType {
    TOGGLE_NETWORK_MODE,
    SET_FLASHLIGHT,
    SET_DND,
    SET_BRIGHTNESS,
    LAUNCH_APP,
    OPEN_URL,
    PLAY_MEDIA,
    SET_NIGHT_LIGHT,
    OPEN_SYSTEM_SETTING,
    WHATSAPP_MESSAGE,
    SET_ANDROID_SETTING,
}

@Serializable
data class WorkflowStep(
    val action: ActionType,
    val params: Map<String, String> = emptyMap(),
)

@Serializable
enum class WidgetType {
    ACTION,
    BATTERY_TEMP,
    DAY_PROGRESS,
}

@Serializable
data class WidgetWorkflow(
    val id: String,
    val label: String,
    val isToggle: Boolean = false,
    val onSteps: List<WorkflowStep>,
    val offSteps: List<WorkflowStep> = emptyList(),
    val widgetType: WidgetType = WidgetType.ACTION,
    val theme: String = "EDITORIAL_DARK",
    val emoji: String = "⚡",
    val fontStyle: String = "SERIF",
    val bgImagePath: String? = null,
    val stylePreset: String = "EDITORIAL_DARK",
)

@Serializable
data class CompilationResponse(
    val supported: Boolean = true,
    val reason: String = "",
    val workflow: WidgetWorkflow? = null,
)

object WorkflowJson {
    val serializer: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encode(workflow: WidgetWorkflow): String =
        serializer.encodeToString(WidgetWorkflow.serializer(), workflow)

    fun decode(rawJson: String): WidgetWorkflow? =
        runCatching {
            serializer.decodeFromString(WidgetWorkflow.serializer(), rawJson)
        }.getOrNull()
}
