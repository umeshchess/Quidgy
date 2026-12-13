package com.umesh.quidgy.ui

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.umesh.quidgy.core.WidgetType
import com.umesh.quidgy.core.WidgetWorkflow
import com.umesh.quidgy.widget.WidgetCardRenderer
import com.umesh.quidgy.widget.WidgetFontStyle
import com.umesh.quidgy.widget.WidgetTheme
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun WidgetCustomizerSection(
    workflow: WidgetWorkflow,
    onWorkflowChange: (WidgetWorkflow) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val hasValidPhoto = !workflow.bgImagePath.isNullOrBlank() &&
        File(workflow.bgImagePath).exists()
    val effectivePreset = if (hasValidPhoto) {
        WidgetTheme.PHOTO_OVERLAY
    } else {
        WidgetTheme.fromName(workflow.stylePreset.ifBlank { workflow.theme })
    }
    val selectedFont = WidgetFontStyle.fromName(workflow.fontStyle)

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val savedPath = WidgetCardRenderer.saveWidgetBackgroundPhoto(context, uri)
                if (savedPath != null) {
                    onWorkflowChange(
                        workflow.copy(
                            bgImagePath = savedPath,
                            stylePreset = WidgetTheme.PHOTO_OVERLAY.name,
                            theme = WidgetTheme.PHOTO_OVERLAY.name,
                        ),
                    )
                } else {
                    Toast.makeText(
                        context,
                        "Unable to load selected photo",
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            }
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "Live Widget Preview",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
        )

        LiveWidgetPreviewBox(
            workflow = workflow,
            preset = effectivePreset,
            fontStyle = selectedFont,
        )

        OutlinedTextField(
            value = workflow.label,
            onValueChange = { newLabel ->
                onWorkflowChange(workflow.copy(label = newLabel))
            },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Widget Name") },
            singleLine = true,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedButton(
                onClick = {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                    )
                },
                modifier = Modifier.weight(1f),
            ) {
                Icon(
                    imageVector = Icons.Rounded.PhotoLibrary,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Pick Photo")
            }

            if (hasValidPhoto) {
                TextButton(
                    onClick = {
                        onWorkflowChange(
                            workflow.copy(
                                bgImagePath = null,
                                stylePreset = WidgetTheme.EDITORIAL_DARK.name,
                                theme = WidgetTheme.EDITORIAL_DARK.name,
                            ),
                        )
                    },
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Clear Photo")
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Style Preset",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                WidgetTheme.selectableMattePresets.forEach { preset ->
                    val isSelected = !hasValidPhoto && effectivePreset == preset
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            onWorkflowChange(
                                workflow.copy(
                                    bgImagePath = null,
                                    stylePreset = preset.name,
                                    theme = preset.name,
                                ),
                            )
                        },
                        leadingIcon = {
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(preset.backgroundComposeColor)
                                    .border(1.dp, preset.accentComposeColor, CircleShape),
                            )
                        },
                        label = { Text(preset.displayName) },
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Font Style",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                WidgetFontStyle.entries.forEach { fontOption ->
                    FilterChip(
                        selected = selectedFont == fontOption,
                        onClick = {
                            onWorkflowChange(workflow.copy(fontStyle = fontOption.name))
                        },
                        label = {
                            Text(
                                text = fontOption.displayLabel,
                                fontFamily = fontOption.toComposeFontFamily(),
                            )
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveWidgetPreviewBox(
    workflow: WidgetWorkflow,
    preset: WidgetTheme,
    fontStyle: WidgetFontStyle,
) {
    val context = LocalContext.current
    val composeFont = fontStyle.toComposeFontFamily()
    val bgBitmap = remember(preset, workflow.bgImagePath) {
        WidgetCardRenderer.renderCardBackgroundBitmap(
            context = context,
            theme = preset,
            bgImagePath = workflow.bgImagePath,
            isActive = true,
        ).asImageBitmap()
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(114.dp)
            .clip(RoundedCornerShape(20.dp)),
    ) {
        Image(
            bitmap = bgBitmap,
            contentDescription = null,
            contentScale = ContentScale.FillBounds,
            modifier = Modifier.fillMaxSize(),
        )

        if (workflow.widgetType == WidgetType.BATTERY_TEMP ||
            workflow.widgetType == WidgetType.DAY_PROGRESS
        ) {
            val gaugeBitmap = remember(preset, workflow.widgetType) {
                val progress = if (workflow.widgetType == WidgetType.BATTERY_TEMP) 0.85f else 0.64f
                val center = if (workflow.widgetType == WidgetType.BATTERY_TEMP) "85%" else "64%"
                val sub = if (workflow.widgetType == WidgetType.BATTERY_TEMP) "BAT" else "DAY"
                WidgetCardRenderer.renderArcGaugeBitmap(
                    progress = progress,
                    accentColor = preset.accentColorInt,
                    trackColor = preset.trackColorInt,
                    centerText = center,
                    subText = sub,
                    textColor = preset.inkColorInt,
                    subTextColor = preset.mutedInkColorInt,
                ).asImageBitmap()
            }

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(
                    bitmap = gaugeBitmap,
                    contentDescription = null,
                    modifier = Modifier.size(72.dp),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(verticalArrangement = Arrangement.Center) {
                    Text(
                        text = workflow.label.ifBlank { "Quidgy" },
                        color = preset.inkComposeColor,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = composeFont,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (workflow.widgetType == WidgetType.BATTERY_TEMP) {
                            "Charging • 32.0°C"
                        } else {
                            "Day elapsed"
                        },
                        color = preset.mutedInkComposeColor,
                        fontSize = 12.sp,
                        fontFamily = composeFont,
                        maxLines = 1,
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(preset.accentComposeColor),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (workflow.isToggle) "ON" else "SHORTCUT",
                        color = preset.accentComposeColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = composeFont,
                    )
                }

                Column {
                    Text(
                        text = workflow.label.ifBlank { "Quidgy" },
                        color = preset.inkComposeColor,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = composeFont,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (workflow.isToggle) "Tap to toggle" else "Tap to run",
                        color = preset.mutedInkComposeColor,
                        fontSize = 11.sp,
                        fontFamily = composeFont,
                    )
                }
            }
        }
    }
}
