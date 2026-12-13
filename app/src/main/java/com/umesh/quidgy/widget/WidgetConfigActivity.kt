package com.umesh.quidgy.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.state.PreferencesGlanceStateDefinition
import com.umesh.quidgy.ai.ApiKeyStore
import com.umesh.quidgy.ai.ThemeMode
import com.umesh.quidgy.core.ActionType
import com.umesh.quidgy.core.WidgetWorkflow
import com.umesh.quidgy.core.WorkflowJson
import com.umesh.quidgy.core.WorkflowStep
import com.umesh.quidgy.ui.WidgetCustomizerSection
import com.umesh.quidgy.ui.theme.AppColorPalette
import com.umesh.quidgy.ui.theme.QuidgyTheme
import kotlinx.coroutines.launch

/**
 * Reconfiguration activity launched when a user edits an existing widget from the home screen
 * or adds a fresh DynamicWidget from the system widget drawer.
 */
class WidgetConfigActivity : ComponentActivity() {

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(RESULT_CANCELED)
        enableEdgeToEdge()

        val appWidgetId = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        )
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        setContent {
            val apiKeyStore = remember(this) { ApiKeyStore(this) }
            val themeMode by apiKeyStore.themeModeFlow.collectAsState(initial = ThemeMode.SYSTEM)
            val colorPalette by apiKeyStore.colorPaletteFlow.collectAsState(
                initial = AppColorPalette.QUIDGY_ORANGE,
            )
            val isDarkTheme = when (themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
            }
            val scope = rememberCoroutineScope()

            var editableWorkflow by remember { mutableStateOf<WidgetWorkflow?>(null) }
            var isSaving by remember { mutableStateOf(false) }

            LaunchedEffect(appWidgetId) {
                val manager = GlanceAppWidgetManager(this@WidgetConfigActivity)
                val glanceId = manager.getGlanceIdBy(appWidgetId)
                val prefs = getAppWidgetState(
                    this@WidgetConfigActivity,
                    PreferencesGlanceStateDefinition,
                    glanceId,
                )
                val existingJson = prefs[DynamicWidgetKeys.WORKFLOW_JSON]
                val decoded = existingJson?.let { WorkflowJson.decode(it) }
                editableWorkflow = decoded ?: defaultFallbackWorkflow()
            }

            QuidgyTheme(darkTheme = isDarkTheme, colorPalette = colorPalette) {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    topBar = {
                        TopAppBar(
                            title = { Text("Customize Widget") },
                            navigationIcon = {
                                IconButton(onClick = { finish() }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Cancel",
                                    )
                                }
                            },
                        )
                    },
                ) { innerPadding ->
                    val currentWorkflow = editableWorkflow
                    if (currentWorkflow == null) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator()
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                                .verticalScroll(rememberScrollState())
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            WidgetCustomizerSection(
                                workflow = currentWorkflow,
                                onWorkflowChange = { updated -> editableWorkflow = updated },
                            )

                            Button(
                                onClick = {
                                    if (isSaving) return@Button
                                    isSaving = true
                                    scope.launch {
                                        val finalWorkflow = currentWorkflow.copy(
                                            label = currentWorkflow.label.trim().ifEmpty { "Quidgy" },
                                        )
                                        val encoded = WorkflowJson.encode(finalWorkflow)
                                        val manager = GlanceAppWidgetManager(this@WidgetConfigActivity)
                                        val glanceId = manager.getGlanceIdBy(appWidgetId)
                                        updateAppWidgetState(this@WidgetConfigActivity, glanceId) { prefs ->
                                            prefs[DynamicWidgetKeys.WORKFLOW_JSON] = encoded
                                            prefs[DynamicWidgetKeys.REFRESH_AT] = System.currentTimeMillis()
                                        }
                                        DynamicWidget().update(this@WidgetConfigActivity, glanceId)

                                        val resultIntent = Intent().putExtra(
                                            AppWidgetManager.EXTRA_APPWIDGET_ID,
                                            appWidgetId,
                                        )
                                        setResult(RESULT_OK, resultIntent)
                                        Toast.makeText(
                                            this@WidgetConfigActivity,
                                            "Widget updated",
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                        finish()
                                    }
                                },
                                enabled = !isSaving,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(if (isSaving) "Saving..." else "Save Widget")
                            }
                        }
                    }
                }
            }
        }
    }

    private fun defaultFallbackWorkflow(): WidgetWorkflow {
        return WidgetWorkflow(
            id = "custom_torch",
            label = "Torch",
            isToggle = true,
            onSteps = listOf(
                WorkflowStep(ActionType.SET_FLASHLIGHT, mapOf("enabled" to "true")),
            ),
            offSteps = listOf(
                WorkflowStep(ActionType.SET_FLASHLIGHT, mapOf("enabled" to "false")),
            ),
            stylePreset = WidgetTheme.EDITORIAL_DARK.name,
            theme = WidgetTheme.EDITORIAL_DARK.name,
            fontStyle = WidgetFontStyle.SERIF.name,
        )
    }
}
