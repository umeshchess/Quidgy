package com.umesh.quidgy.ui

import android.content.ActivityNotFoundException
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.umesh.quidgy.ai.ApiKeyStore
import com.umesh.quidgy.ai.ThemeMode
import com.umesh.quidgy.ai.WorkflowCompiler
import com.umesh.quidgy.core.LimitMode
import com.umesh.quidgy.core.UsageLimiter
import com.umesh.quidgy.core.UsageSnapshot
import com.umesh.quidgy.ui.theme.AppColorPalette
import com.umesh.quidgy.widget.WidgetTheme
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuidgySettingsScreen(
    apiKey: String,
    modelName: String,
    themeMode: ThemeMode,
    colorPalette: AppColorPalette,
    defaultWidgetStyle: WidgetTheme,
    usageSnapshot: UsageSnapshot,
    apiKeyStore: ApiKeyStore,
    usageLimiter: UsageLimiter,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showAdvanced by remember { mutableStateOf(false) }
    var draftModel by remember(modelName) { mutableStateOf(modelName) }
    var draftCap by remember(usageSnapshot.cap) { mutableStateOf(usageSnapshot.cap.toString()) }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // 0. Appearance & Default Theme
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text(
                        text = "Appearance & Default Theme",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Mode",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            ThemeMode.entries.forEachIndexed { index, mode ->
                                SegmentedButton(
                                    selected = themeMode == mode,
                                    onClick = {
                                        scope.launch {
                                            apiKeyStore.saveThemeMode(mode)
                                        }
                                    },
                                    shape = SegmentedButtonDefaults.itemShape(
                                        index = index,
                                        count = ThemeMode.entries.size,
                                    ),
                                ) {
                                    Text(mode.displayLabel)
                                }
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Color Theme",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            AppColorPalette.entries.forEach { palette ->
                                FilterChip(
                                    selected = colorPalette == palette,
                                    onClick = {
                                        scope.launch {
                                            apiKeyStore.saveColorPalette(palette)
                                        }
                                    },
                                    leadingIcon = {
                                        Box(
                                            modifier = Modifier
                                                .size(12.dp)
                                                .clip(CircleShape)
                                                .background(palette.previewColor),
                                        )
                                    },
                                    label = { Text(palette.displayLabel) },
                                )
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Default Widget Style",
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
                                val presetLabel = when (preset) {
                                    WidgetTheme.EDITORIAL_DARK -> "Editorial Dark"
                                    WidgetTheme.EDITORIAL_LIGHT -> "Editorial Light"
                                    WidgetTheme.NOTHING_MONO -> "Nothing Mono"
                                    WidgetTheme.SAGE_MATTE -> "Sage"
                                    WidgetTheme.TERRACOTTA -> "Clay"
                                    WidgetTheme.PHOTO_OVERLAY -> "Photo"
                                }
                                FilterChip(
                                    selected = defaultWidgetStyle == preset,
                                    onClick = {
                                        scope.launch {
                                            apiKeyStore.saveDefaultWidgetStyle(preset)
                                        }
                                    },
                                    leadingIcon = {
                                        Box(
                                            modifier = Modifier
                                                .size(12.dp)
                                                .clip(CircleShape)
                                                .background(preset.backgroundComposeColor)
                                                .border(1.dp, preset.accentComposeColor, CircleShape),
                                        )
                                    },
                                    label = { Text(presetLabel) },
                                )
                            }
                        }
                    }
                }
            }

            // 1. Connect Free Google AI Key
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Connect Free Google AI Key",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                        )
                        if (apiKey.isNotBlank()) {
                            Surface(
                                color = Color(0xFFE8F5E9),
                                contentColor = Color(0xFF1B5E20),
                                shape = RoundedCornerShape(50),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text = "Key Connected",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = { openWebUrl(context, "https://aistudio.google.com/apikey") },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Key,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("1. Get Free Key")
                    }

                    Text(
                        text = "2. Tap 'Create API key' and copy it.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Button(
                        onClick = {
                            val pasted = readClipboardText(context)?.trim().orEmpty()
                            if (pasted.isEmpty()) {
                                Toast.makeText(
                                    context,
                                    "Clipboard is empty. Copy your key first.",
                                    Toast.LENGTH_SHORT,
                                ).show()
                            } else {
                                scope.launch {
                                    apiKeyStore.saveApiKey(pasted)
                                    Toast.makeText(
                                        context,
                                        "Google AI key connected!",
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentPaste,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("3. Paste Key from Clipboard")
                    }

                    HorizontalDivider()

                    TextButton(
                        onClick = { showAdvanced = !showAdvanced },
                        modifier = Modifier.align(Alignment.Start),
                    ) {
                        Text("Advanced")
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = if (showAdvanced) {
                                Icons.Rounded.ExpandLess
                            } else {
                                Icons.Rounded.ExpandMore
                            },
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    }

                    AnimatedVisibility(visible = showAdvanced) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = draftModel,
                                onValueChange = { draftModel = it },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("Gemini Model") },
                                placeholder = { Text(WorkflowCompiler.DEFAULT_MODEL) },
                                singleLine = true,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            apiKeyStore.saveModel(draftModel)
                                            Toast.makeText(
                                                context,
                                                "Model updated",
                                                Toast.LENGTH_SHORT,
                                            ).show()
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text("Save Model")
                                }
                                if (apiKey.isNotBlank()) {
                                    TextButton(
                                        onClick = {
                                            scope.launch {
                                                apiKeyStore.saveApiKey("")
                                                Toast.makeText(
                                                    context,
                                                    "API key removed",
                                                    Toast.LENGTH_SHORT,
                                                ).show()
                                            }
                                        },
                                    ) {
                                        Text("Remove Key")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 2. AI Usage Limit
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "AI Usage Limit",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )

                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        LimitMode.entries.forEachIndexed { index, mode ->
                            SegmentedButton(
                                selected = usageSnapshot.mode == mode,
                                onClick = {
                                    val capValue = draftCap.toIntOrNull()?.coerceAtLeast(1)
                                        ?: usageSnapshot.cap
                                    scope.launch {
                                        usageLimiter.updateConfig(mode, capValue)
                                    }
                                },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = LimitMode.entries.size,
                                ),
                            ) {
                                Text(mode.displayLabel)
                            }
                        }
                    }

                    if (usageSnapshot.mode != LimitMode.UNLIMITED) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedTextField(
                                value = draftCap,
                                onValueChange = { input ->
                                    val digits = input.filter { it.isDigit() }
                                    draftCap = digits
                                },
                                modifier = Modifier.weight(1f),
                                label = {
                                    Text(
                                        if (usageSnapshot.mode == LimitMode.DAILY) {
                                            "Max AI widgets per day"
                                        } else {
                                            "Max AI widgets per month"
                                        },
                                    )
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            )
                            Button(
                                onClick = {
                                    val parsedCap = draftCap.toIntOrNull()?.coerceAtLeast(1) ?: 1
                                    draftCap = parsedCap.toString()
                                    scope.launch {
                                        usageLimiter.updateConfig(usageSnapshot.mode, parsedCap)
                                        Toast.makeText(
                                            context,
                                            "Limit updated to $parsedCap",
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                    }
                                },
                            ) {
                                Text("Apply")
                            }
                        }
                    }

                    Text(
                        text = "Used this period: ${usageSnapshot.used} • ${usageSnapshot.formatStatusPillText()}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // 3. Open Source & Support
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Open Source & Support",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Quidgy is 100% free & open-source. You never pay Quidgy for AI.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedButton(
                        onClick = { openWebUrl(context, "https://github.com/umeshchess") },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("View Source on GitHub")
                    }
                    OutlinedButton(
                        onClick = {
                            openWebUrl(context, "https://github.com/sponsors/umeshchess")
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Favorite,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Support via GitHub Sponsors")
                    }
                    Button(
                        onClick = { launchUpiSupport(context) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Support via UPI")
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

private fun readClipboardText(context: Context): String? {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        ?: return null
    val clip = clipboard.primaryClip ?: return null
    if (clip.itemCount == 0) return null
    return clip.getItemAt(0).coerceToText(context)?.toString()
}

private fun openWebUrl(context: Context, url: String) {
    val intent = Intent(Intent.ACTION_VIEW, url.toUri())
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "No browser app found", Toast.LENGTH_SHORT).show()
    }
}

private fun launchUpiSupport(context: Context) {
    val intent = Intent(
        Intent.ACTION_VIEW,
        "upi://pay?pa=yourupi@bank&pn=Umesh%20Penkey&cu=INR".toUri(),
    )
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "No UPI app installed", Toast.LENGTH_SHORT).show()
    } catch (_: Exception) {
        Toast.makeText(context, "Unable to open UPI app", Toast.LENGTH_SHORT).show()
    }
}
