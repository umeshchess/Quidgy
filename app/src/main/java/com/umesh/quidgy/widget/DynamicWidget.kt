package com.umesh.quidgy.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.state.GlanceStateDefinition
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.umesh.quidgy.MainActivity
import com.umesh.quidgy.core.ActionExecutor
import com.umesh.quidgy.core.WidgetType
import com.umesh.quidgy.core.WidgetWorkflow
import com.umesh.quidgy.core.WorkflowJson
import com.umesh.quidgy.core.WorkflowStep
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

object DynamicWidgetKeys {
    val WORKFLOW_JSON = stringPreferencesKey("workflow_json")
    val IS_ACTIVE = booleanPreferencesKey("is_active")
    val REFRESH_AT = longPreferencesKey("refresh_at")
}

/**
 * Lightweight local store used solely to pass a pre-configured workflow JSON
 * across the system widget pin confirmation boundary without any background services.
 */
object PendingWidgetConfigStore {
    private const val PREFS_NAME = "quidgy_pending_widget_config"
    private const val KEY_PENDING_JSON = "pending_workflow_json"

    @Synchronized
    fun savePendingWorkflowJson(context: Context, json: String) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit {
                putString(KEY_PENDING_JSON, json)
            }
    }

    @Synchronized
    fun consumePendingWorkflowJson(context: Context): String? {
        val prefs = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val value = prefs.getString(KEY_PENDING_JSON, null)
        if (value != null) {
            prefs.edit { remove(KEY_PENDING_JSON) }
        }
        return value
    }
}

private data class BatteryInfo(
    val percent: Int,
    val isCharging: Boolean,
    val tempCelsius: Float?,
)

private data class DayProgressInfo(
    val dayShort: String,
    val dateShort: String,
    val percentElapsed: Int,
    val fractionElapsed: Float,
)

class DynamicWidget : GlanceAppWidget() {

    override val stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appWidgetId = runCatching {
            GlanceAppWidgetManager(context).getAppWidgetId(id)
        }.getOrDefault(AppWidgetManager.INVALID_APPWIDGET_ID)

        var seededWorkflowJson: String? = null
        if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID && appWidgetId >= 0) {
            val currentPrefs = getAppWidgetState(context, PreferencesGlanceStateDefinition, id)
            if (currentPrefs[DynamicWidgetKeys.WORKFLOW_JSON] == null) {
                val pendingJson = PendingWidgetConfigStore.consumePendingWorkflowJson(context)
                if (pendingJson != null) {
                    seededWorkflowJson = pendingJson
                    updateAppWidgetState(context, id) { prefs ->
                        prefs[DynamicWidgetKeys.WORKFLOW_JSON] = pendingJson
                        prefs[DynamicWidgetKeys.IS_ACTIVE] = false
                    }
                }
            }
        }

        provideContent {
            val prefs = currentState<Preferences>()
            val workflowJson = prefs[DynamicWidgetKeys.WORKFLOW_JSON] ?: seededWorkflowJson
            val isActive = prefs[DynamicWidgetKeys.IS_ACTIVE] ?: false
            val refreshAt = prefs[DynamicWidgetKeys.REFRESH_AT] ?: 0L
            val workflow = remember(workflowJson) {
                workflowJson?.let { WorkflowJson.decode(it) }
            }

            GlanceTheme {
                when (workflow?.widgetType) {
                    WidgetType.BATTERY_TEMP -> BatteryTempWidgetContent(
                        appWidgetId = appWidgetId,
                        workflowJson = workflowJson.orEmpty(),
                        workflow = workflow,
                        refreshAt = refreshAt,
                    )

                    WidgetType.DAY_PROGRESS -> DayProgressWidgetContent(
                        workflow = workflow,
                        refreshAt = refreshAt,
                    )

                    WidgetType.ACTION, null -> DynamicWidgetContent(
                        appWidgetId = appWidgetId,
                        workflowJson = workflowJson,
                        workflow = workflow,
                        isActive = isActive,
                    )
                }
            }
        }
    }
}

private fun resolveEffectiveTheme(workflow: WidgetWorkflow?): WidgetTheme {
    val bgPath = workflow?.bgImagePath
    if (!bgPath.isNullOrBlank() && File(bgPath).exists()) {
        return WidgetTheme.PHOTO_OVERLAY
    }
    return WidgetTheme.fromName(workflow?.stylePreset ?: workflow?.theme)
}

@Composable
private fun DynamicWidgetContent(
    appWidgetId: Int,
    workflowJson: String?,
    workflow: WidgetWorkflow?,
    isActive: Boolean,
) {
    val context = LocalContext.current
    val effectivePreset = resolveEffectiveTheme(workflow)
    val fontFamily = WidgetFontStyle.fromName(workflow?.fontStyle).toGlanceFontFamily()
    val highlighted = workflow?.isToggle != true || isActive

    val bgBitmap = remember(effectivePreset, workflow?.bgImagePath, isActive) {
        WidgetCardRenderer.renderCardBackgroundBitmap(
            context = context,
            theme = effectivePreset,
            bgImagePath = workflow?.bgImagePath,
            isActive = highlighted,
        )
    }

    val clickAction = if (workflow != null) {
        actionStartActivity<WidgetExecutorActivity>(
            parameters = actionParametersOf(
                WidgetExecutorActivity.KEY_APP_WIDGET_ID to appWidgetId,
                WidgetExecutorActivity.KEY_WORKFLOW_JSON to workflowJson.orEmpty(),
            ),
        )
    } else {
        actionStartActivity<MainActivity>()
    }

    val statusLabel: String
    val dotColor: Color
    val statusTextColor: Color
    when {
        workflow == null -> {
            statusLabel = "SETUP"
            dotColor = effectivePreset.mutedInkComposeColor.copy(alpha = 0.45f)
            statusTextColor = effectivePreset.mutedInkComposeColor
        }
        workflow.isToggle && isActive -> {
            statusLabel = "ON"
            dotColor = effectivePreset.accentComposeColor
            statusTextColor = effectivePreset.accentComposeColor
        }
        workflow.isToggle && !isActive -> {
            statusLabel = "OFF"
            dotColor = effectivePreset.mutedInkComposeColor.copy(alpha = 0.35f)
            statusTextColor = effectivePreset.mutedInkComposeColor
        }
        else -> {
            statusLabel = "SHORTCUT"
            dotColor = effectivePreset.accentComposeColor
            statusTextColor = effectivePreset.mutedInkComposeColor
        }
    }

    val subtitle = when {
        workflow == null -> "Tap to configure"
        workflow.isToggle && isActive -> "Active • Tap to turn off"
        workflow.isToggle -> "Tap to toggle"
        workflow.onSteps.size > 1 -> "${workflow.onSteps.size} steps • Tap to run"
        else -> "Tap to run"
    }

    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(18.dp)
            .clickable(clickAction),
    ) {
        Image(
            provider = ImageProvider(bgBitmap),
            contentDescription = null,
            contentScale = ContentScale.FillBounds,
            modifier = GlanceModifier.fillMaxSize(),
        )

        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .padding(16.dp),
            verticalAlignment = Alignment.Top,
            horizontalAlignment = Alignment.Start,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = GlanceModifier
                        .size(8.dp)
                        .cornerRadius(4.dp)
                        .background(solidColor(dotColor)),
                ) {}
                Spacer(modifier = GlanceModifier.width(6.dp))
                Text(
                    text = statusLabel,
                    style = TextStyle(
                        color = solidColor(statusTextColor),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = fontFamily,
                    ),
                    maxLines = 1,
                )
            }

            Spacer(modifier = GlanceModifier.defaultWeight())

            Text(
                text = workflow?.label ?: "Quidgy",
                style = TextStyle(
                    color = solidColor(effectivePreset.inkComposeColor),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = fontFamily,
                ),
                maxLines = 2,
            )
            Spacer(modifier = GlanceModifier.height(2.dp))
            Text(
                text = subtitle,
                style = TextStyle(
                    color = solidColor(effectivePreset.mutedInkComposeColor),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    fontFamily = fontFamily,
                ),
                maxLines = 1,
            )
        }
    }
}

private fun solidColor(color: Color) = ColorProvider(day = color, night = color)

@Composable
private fun BatteryTempWidgetContent(
    appWidgetId: Int,
    workflowJson: String,
    workflow: WidgetWorkflow,
    refreshAt: Long,
) {
    val context = LocalContext.current
    val batteryInfo = remember(refreshAt) { readBatteryInfo(context) }
    val effectivePreset = resolveEffectiveTheme(workflow)
    val fontFamily = WidgetFontStyle.fromName(workflow.fontStyle).toGlanceFontFamily()

    val tempText = batteryInfo.tempCelsius?.let {
        String.format(Locale.US, "%.1f°C", it)
    } ?: "--°C"

    val bgBitmap = remember(effectivePreset, workflow.bgImagePath) {
        WidgetCardRenderer.renderCardBackgroundBitmap(
            context = context,
            theme = effectivePreset,
            bgImagePath = workflow.bgImagePath,
            isActive = true,
        )
    }
    val gaugeBitmap = remember(batteryInfo.percent, effectivePreset) {
        WidgetCardRenderer.renderArcGaugeBitmap(
            progress = batteryInfo.percent / 100f,
            accentColor = effectivePreset.accentColorInt,
            trackColor = effectivePreset.trackColorInt,
            centerText = "${batteryInfo.percent}%",
            subText = "BAT",
            textColor = effectivePreset.inkColorInt,
            subTextColor = effectivePreset.mutedInkColorInt,
        )
    }

    val clickAction = actionStartActivity<WidgetExecutorActivity>(
        parameters = actionParametersOf(
            WidgetExecutorActivity.KEY_APP_WIDGET_ID to appWidgetId,
            WidgetExecutorActivity.KEY_WORKFLOW_JSON to workflowJson,
        ),
    )

    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(18.dp)
            .clickable(clickAction),
    ) {
        Image(
            provider = ImageProvider(bgBitmap),
            contentDescription = null,
            contentScale = ContentScale.FillBounds,
            modifier = GlanceModifier.fillMaxSize(),
        )

        Row(
            modifier = GlanceModifier
                .fillMaxSize()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                provider = ImageProvider(gaugeBitmap),
                contentDescription = "Battery gauge",
                modifier = GlanceModifier.size(74.dp),
            )

            Spacer(modifier = GlanceModifier.width(12.dp))

            Column(
                verticalAlignment = Alignment.CenterVertically,
                horizontalAlignment = Alignment.Start,
            ) {
                Text(
                    text = workflow.label.uppercase(Locale.getDefault()),
                    style = TextStyle(
                        color = solidColor(effectivePreset.mutedInkComposeColor),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = fontFamily,
                    ),
                    maxLines = 1,
                )
                Spacer(modifier = GlanceModifier.height(4.dp))
                Text(
                    text = if (batteryInfo.isCharging) "Charging" else "On Battery",
                    style = TextStyle(
                        color = solidColor(effectivePreset.accentComposeColor),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = fontFamily,
                    ),
                    maxLines = 1,
                )
                Spacer(modifier = GlanceModifier.height(2.dp))
                Text(
                    text = tempText,
                    style = TextStyle(
                        color = solidColor(effectivePreset.inkComposeColor),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = fontFamily,
                    ),
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun DayProgressWidgetContent(
    workflow: WidgetWorkflow,
    refreshAt: Long,
) {
    val context = LocalContext.current
    val effectivePreset = resolveEffectiveTheme(workflow)
    val fontFamily = WidgetFontStyle.fromName(workflow.fontStyle).toGlanceFontFamily()
    val dayInfo = remember(refreshAt) { readDayProgressInfo() }

    val bgBitmap = remember(effectivePreset, workflow.bgImagePath) {
        WidgetCardRenderer.renderCardBackgroundBitmap(
            context = context,
            theme = effectivePreset,
            bgImagePath = workflow.bgImagePath,
            isActive = true,
        )
    }
    val gaugeBitmap = remember(dayInfo.percentElapsed, effectivePreset) {
        WidgetCardRenderer.renderArcGaugeBitmap(
            progress = dayInfo.fractionElapsed,
            accentColor = effectivePreset.accentColorInt,
            trackColor = effectivePreset.trackColorInt,
            centerText = "${dayInfo.percentElapsed}%",
            subText = "DAY",
            textColor = effectivePreset.inkColorInt,
            subTextColor = effectivePreset.mutedInkColorInt,
        )
    }

    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(18.dp)
            .clickable(actionRunCallback<ExecuteWorkflowCallback>()),
    ) {
        Image(
            provider = ImageProvider(bgBitmap),
            contentDescription = null,
            contentScale = ContentScale.FillBounds,
            modifier = GlanceModifier.fillMaxSize(),
        )

        Row(
            modifier = GlanceModifier
                .fillMaxSize()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                provider = ImageProvider(gaugeBitmap),
                contentDescription = "Day progress gauge",
                modifier = GlanceModifier.size(74.dp),
            )

            Spacer(modifier = GlanceModifier.width(12.dp))

            Column(
                verticalAlignment = Alignment.CenterVertically,
                horizontalAlignment = Alignment.Start,
            ) {
                Text(
                    text = dayInfo.dayShort,
                    style = TextStyle(
                        color = solidColor(effectivePreset.inkComposeColor),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = fontFamily,
                    ),
                    maxLines = 1,
                )
                Text(
                    text = dayInfo.dateShort,
                    style = TextStyle(
                        color = solidColor(effectivePreset.accentComposeColor),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = fontFamily,
                    ),
                    maxLines = 1,
                )
                Spacer(modifier = GlanceModifier.height(4.dp))
                Text(
                    text = "Day elapsed",
                    style = TextStyle(
                        color = solidColor(effectivePreset.mutedInkComposeColor),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        fontFamily = fontFamily,
                    ),
                    maxLines = 1,
                )
            }
        }
    }
}

private fun readBatteryInfo(context: Context): BatteryInfo {
    val batteryManager = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
    val capacity = batteryManager
        ?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        ?.takeIf { it in 0..100 }

    val batteryIntent = context.registerReceiver(
        null,
        IntentFilter(Intent.ACTION_BATTERY_CHANGED),
    )
    val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
    val fallbackPercent = if (level >= 0 && scale > 0) (level * 100) / scale else 0
    val percent = capacity ?: fallbackPercent

    val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
    val isCharging = batteryManager?.isCharging == true ||
        status == BatteryManager.BATTERY_STATUS_CHARGING ||
        status == BatteryManager.BATTERY_STATUS_FULL

    val tempTenths = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
        ?: Int.MIN_VALUE
    val tempCelsius = if (tempTenths != Int.MIN_VALUE && tempTenths > -500) {
        tempTenths / 10f
    } else {
        null
    }
    return BatteryInfo(percent = percent, isCharging = isCharging, tempCelsius = tempCelsius)
}

private fun readDayProgressInfo(): DayProgressInfo {
    val nowDate = LocalDate.now()
    val nowTime = LocalTime.now()
    val totalSeconds = 86_400f
    val elapsedSeconds = nowTime.toSecondOfDay().toFloat().coerceIn(0f, totalSeconds)
    val fraction = (elapsedSeconds / totalSeconds).coerceIn(0f, 1f)
    val percent = (fraction * 100f).toInt().coerceIn(0, 100)
    val dayFormatter = DateTimeFormatter.ofPattern("EEE", Locale.getDefault())
    val dateFormatter = DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())
    return DayProgressInfo(
        dayShort = nowDate.format(dayFormatter).uppercase(Locale.getDefault()),
        dateShort = nowDate.format(dateFormatter).uppercase(Locale.getDefault()),
        percentElapsed = percent,
        fractionElapsed = fraction,
    )
}

class ExecuteWorkflowCallback : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        var stepsToRun: List<WorkflowStep> = emptyList()

        updateAppWidgetState(context, glanceId) { prefs ->
            prefs[DynamicWidgetKeys.REFRESH_AT] = System.currentTimeMillis()
            val rawJson = prefs[DynamicWidgetKeys.WORKFLOW_JSON]
            if (rawJson == null) {
                Log.w(TAG, "No workflow_json stored for glanceId=$glanceId")
                return@updateAppWidgetState
            }
            val workflow = WorkflowJson.decode(rawJson)
            if (workflow == null) {
                Log.w(TAG, "Failed to decode workflow_json for glanceId=$glanceId")
                return@updateAppWidgetState
            }

            if (workflow.widgetType != WidgetType.DAY_PROGRESS) {
                if (workflow.isToggle) {
                    val nextActive = !(prefs[DynamicWidgetKeys.IS_ACTIVE] ?: false)
                    prefs[DynamicWidgetKeys.IS_ACTIVE] = nextActive
                    stepsToRun = if (nextActive) workflow.onSteps else workflow.offSteps
                } else {
                    stepsToRun = workflow.onSteps
                }
            }
        }

        try {
            if (stepsToRun.isNotEmpty()) {
                ActionExecutor(context).execute(stepsToRun)
            }
        } catch (t: Throwable) {
            Log.e(TAG, "Failed executing workflow steps for glanceId=$glanceId", t)
        } finally {
            DynamicWidget().update(context, glanceId)
        }
    }

    private companion object {
        const val TAG = "ExecuteWorkflowCallback"
    }
}

class DynamicWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = DynamicWidget()

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_WIDGET_PINNED) {
            val appWidgetId = intent.getIntExtra(
                AppWidgetManager.EXTRA_APPWIDGET_ID,
                AppWidgetManager.INVALID_APPWIDGET_ID,
            )
            val workflowJson = intent.getStringExtra(EXTRA_WORKFLOW_JSON)
            if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID && workflowJson != null) {
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val manager = GlanceAppWidgetManager(context)
                        val glanceId = manager.getGlanceIdBy(appWidgetId)
                        updateAppWidgetState(context, glanceId) { prefs ->
                            prefs[DynamicWidgetKeys.WORKFLOW_JSON] = workflowJson
                            prefs[DynamicWidgetKeys.IS_ACTIVE] = false
                            prefs[DynamicWidgetKeys.REFRESH_AT] = System.currentTimeMillis()
                        }
                        PendingWidgetConfigStore.consumePendingWorkflowJson(context)
                        DynamicWidget().update(context, glanceId)
                    } catch (t: Throwable) {
                        Log.e(TAG, "Failed saving pinned widget config for id=$appWidgetId", t)
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
            return
        }
        super.onReceive(context, intent)
    }

    companion object {
        private const val TAG = "DynamicWidgetReceiver"
        const val ACTION_WIDGET_PINNED = "com.umesh.quidgy.ACTION_WIDGET_PINNED"
        const val EXTRA_WORKFLOW_JSON = "extra_workflow_json"
    }
}
