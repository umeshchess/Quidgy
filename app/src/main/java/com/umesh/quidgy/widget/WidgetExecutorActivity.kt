package com.umesh.quidgy.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.core.app.ActivityCompat
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.lifecycle.lifecycleScope
import com.umesh.quidgy.core.ActionExecutor
import com.umesh.quidgy.core.ActionType
import com.umesh.quidgy.core.WorkflowJson
import com.umesh.quidgy.core.WorkflowStep
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch

/**
 * Translucent foreground trampoline activity invoked when a pinned Glance widget is tapped.
 * Running inside a foreground Activity avoids Android Background Activity Launch (BAL) blocks,
 * requests audio permission if needed, and spaces consecutive cold-start app launches cleanly.
 */
class WidgetExecutorActivity : ComponentActivity() {

    private var audioPermissionDeferred: CompletableDeferred<Boolean>? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        disableTransition(isOpen = true)

        val appWidgetId = intent.getIntExtra(
            EXTRA_APP_WIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        )
        val fallbackJson = intent.getStringExtra(EXTRA_WORKFLOW_JSON)

        lifecycleScope.launch {
            try {
                if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID && appWidgetId >= 0) {
                    executeForWidget(appWidgetId, fallbackJson)
                } else if (!fallbackJson.isNullOrBlank()) {
                    val workflow = WorkflowJson.decode(fallbackJson)
                    if (workflow != null) {
                        executeStepsWithPermissions(workflow.onSteps)
                    }
                }
            } catch (t: Throwable) {
                Log.e(TAG, "Failed executing widget workflow for id=$appWidgetId", t)
            } finally {
                finish()
                disableTransition(isOpen = false)
            }
        }
    }

    @Deprecated("Required for ActivityCompat.requestPermissions callback handling")
    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<String>,
        grantResults: IntArray,
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_CODE_AUDIO_PERMISSION) {
            val granted = grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED
            audioPermissionDeferred?.complete(granted)
            audioPermissionDeferred = null
        }
    }

    private suspend fun executeForWidget(appWidgetId: Int, fallbackJson: String?) {
        val manager = GlanceAppWidgetManager(this)
        val glanceId = manager.getGlanceIdBy(appWidgetId)
        var stepsToRun: List<WorkflowStep> = emptyList()

        updateAppWidgetState(this, glanceId) { prefs ->
            val rawJson = prefs[DynamicWidgetKeys.WORKFLOW_JSON] ?: fallbackJson
            if (rawJson.isNullOrBlank()) {
                Log.w(TAG, "No workflow_json found for appWidgetId=$appWidgetId")
                return@updateAppWidgetState
            }
            if (prefs[DynamicWidgetKeys.WORKFLOW_JSON] == null) {
                prefs[DynamicWidgetKeys.WORKFLOW_JSON] = rawJson
            }

            val workflow = WorkflowJson.decode(rawJson) ?: return@updateAppWidgetState
            prefs[DynamicWidgetKeys.REFRESH_AT] = System.currentTimeMillis()
            if (workflow.isToggle) {
                val nextActive = !(prefs[DynamicWidgetKeys.IS_ACTIVE] ?: false)
                prefs[DynamicWidgetKeys.IS_ACTIVE] = nextActive
                stepsToRun = if (nextActive) workflow.onSteps else workflow.offSteps
            } else {
                stepsToRun = workflow.onSteps
            }
        }

        if (stepsToRun.isNotEmpty()) {
            executeStepsWithPermissions(stepsToRun)
        }

        DynamicWidget().update(this, glanceId)
    }

    private suspend fun executeStepsWithPermissions(steps: List<WorkflowStep>) {
        val needsAudio = steps.any { it.action == ActionType.PLAY_MEDIA }
        if (needsAudio && !ActionExecutor.hasAudioReadPermission(this)) {
            val deferred = CompletableDeferred<Boolean>()
            audioPermissionDeferred = deferred
            ActivityCompat.requestPermissions(
                this,
                arrayOf(ActionExecutor.requiredAudioPermission()),
                REQUEST_CODE_AUDIO_PERMISSION,
            )
            val granted = deferred.await()
            if (!granted) {
                Toast.makeText(
                    this,
                    "Audio permission is required to play local songs",
                    Toast.LENGTH_SHORT,
                ).show()
                return
            }
        }

        val executor = ActionExecutor(this)
        var index = 0
        while (index < steps.size) {
            val step = steps[index]
            if (step.action == ActionType.LAUNCH_APP) {
                val batchIntents = mutableListOf<Intent>()
                var cursor = index
                while (cursor < steps.size && steps[cursor].action == ActionType.LAUNCH_APP) {
                    executor.resolveLaunchIntent(steps[cursor].params)?.let { batchIntents.add(it) }
                    cursor++
                }
                if (batchIntents.size > 1) {
                    try {
                        startActivities(batchIntents.toTypedArray())
                    } catch (e: Exception) {
                        Log.w(TAG, "Batched startActivities failed; falling back sequentially", e)
                        batchIntents.forEach { intent -> runCatching { startActivity(intent) } }
                    }
                } else if (batchIntents.size == 1) {
                    runCatching { startActivity(batchIntents.first()) }
                }
                index = cursor
            } else {
                executor.executeStep(step)
                index++
            }
        }
    }

    private fun disableTransition(isOpen: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val type = if (isOpen) OVERRIDE_TRANSITION_OPEN else OVERRIDE_TRANSITION_CLOSE
            overrideActivityTransition(type, 0, 0)
        } else {
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
        }
    }

    companion object {
        private const val TAG = "WidgetExecutorActivity"
        private const val REQUEST_CODE_AUDIO_PERMISSION = 401

        const val EXTRA_APP_WIDGET_ID = "extra_app_widget_id"
        const val EXTRA_WORKFLOW_JSON = "extra_workflow_json"

        val KEY_APP_WIDGET_ID = ActionParameters.Key<Int>(EXTRA_APP_WIDGET_ID)
        val KEY_WORKFLOW_JSON = ActionParameters.Key<String>(EXTRA_WORKFLOW_JSON)
    }
}
