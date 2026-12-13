package com.umesh.quidgy

import android.Manifest
import android.app.Activity
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognizerIntent
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.datastore.preferences.core.preferencesOf
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.umesh.quidgy.ai.ApiKeyStore
import com.umesh.quidgy.ai.ThemeMode
import com.umesh.quidgy.ai.WorkflowCompiler
import com.umesh.quidgy.core.ActionExecutor
import com.umesh.quidgy.core.ActionType
import com.umesh.quidgy.core.UsageLimiter
import com.umesh.quidgy.core.UsageSnapshot
import com.umesh.quidgy.core.WidgetType
import com.umesh.quidgy.core.WidgetWorkflow
import com.umesh.quidgy.core.WorkflowJson
import com.umesh.quidgy.core.WorkflowStep
import com.umesh.quidgy.ui.QuidgySettingsScreen
import com.umesh.quidgy.ui.WidgetCustomizerSection
import com.umesh.quidgy.ui.theme.AppColorPalette
import com.umesh.quidgy.ui.theme.QuidgyTheme
import com.umesh.quidgy.widget.DynamicWidget
import com.umesh.quidgy.widget.DynamicWidgetKeys
import com.umesh.quidgy.widget.DynamicWidgetReceiver
import com.umesh.quidgy.widget.PendingWidgetConfigStore
import com.umesh.quidgy.widget.WidgetFontStyle
import com.umesh.quidgy.widget.WidgetTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val apiKeyStore = remember(this) { ApiKeyStore(this) }
            val themeMode by apiKeyStore.themeModeFlow.collectAsState(initial = ThemeMode.SYSTEM)
            val colorPalette by apiKeyStore.colorPaletteFlow.collectAsState(
                initial = AppColorPalette.QUIDGY_ORANGE,
            )
            val defaultWidgetStyle by apiKeyStore.defaultWidgetStyleFlow.collectAsState(
                initial = WidgetTheme.EDITORIAL_DARK,
            )
            val isDarkTheme = when (themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
            }

            DisposableEffect(isDarkTheme) {
                val barStyle = if (isDarkTheme) {
                    SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT,
                    )
                }
                enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
                onDispose {}
            }

            var showSplash by rememberSaveable { mutableStateOf(true) }

            QuidgyTheme(darkTheme = isDarkTheme, colorPalette = colorPalette) {
                Box(modifier = Modifier.fillMaxSize()) {
                    QuidgyApp(
                        apiKeyStore = apiKeyStore,
                        themeMode = themeMode,
                        colorPalette = colorPalette,
                        defaultWidgetStyle = defaultWidgetStyle,
                        isDarkTheme = isDarkTheme,
                    )

                    AnimatedVisibility(
                        visible = showSplash,
                        exit = fadeOut(animationSpec = tween(durationMillis = 400)) +
                            scaleOut(
                                targetScale = 1.06f,
                                animationSpec = tween(durationMillis = 400),
                            ),
                    ) {
                        QuidgySplashOverlay(
                            isDarkTheme = isDarkTheme,
                            onFinished = { showSplash = false },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuidgySplashOverlay(
    isDarkTheme: Boolean,
    onFinished: () -> Unit,
) {
    val logoScale = remember { Animatable(0.65f) }
    val logoAlpha = remember { Animatable(0f) }
    val shimmerProgress = remember { Animatable(-0.6f) }
    val lineWidth = remember { Animatable(0f) }
    val titleOffsetY = remember { Animatable(18f) }
    val titleAlpha = remember { Animatable(0f) }
    val titleLetterSpacing = remember { Animatable(8f) }
    val taglineAlpha = remember { Animatable(0f) }
    val footerAlpha = remember { Animatable(0f) }

    val glowTransition = rememberInfiniteTransition(label = "splashGlow")
    val glowPulseScale by glowTransition.animateFloat(
        initialValue = 0.9f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "glowPulseScale",
    )

    LaunchedEffect(Unit) {
        launch {
            logoScale.animateTo(
                targetValue = 1.0f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessLow,
                ),
            )
        }
        launch {
            logoAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing),
            )
        }
        launch {
            delay(350L)
            shimmerProgress.animateTo(
                targetValue = 1.6f,
                animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
            )
        }
        launch {
            delay(200L)
            lineWidth.animateTo(
                targetValue = 56f,
                animationSpec = tween(durationMillis = 450, easing = FastOutSlowInEasing),
            )
        }
        launch {
            delay(250L)
            launch {
                titleOffsetY.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing),
                )
            }
            launch {
                titleAlpha.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 450, easing = FastOutSlowInEasing),
                )
            }
            launch {
                titleLetterSpacing.animateTo(
                    targetValue = 1.5f,
                    animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
                )
            }
            delay(200L)
            taglineAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
            )
        }
        launch {
            delay(350L)
            footerAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 450, easing = FastOutSlowInEasing),
            )
        }
        delay(1800L)
        onFinished()
    }

    val bgColor = if (isDarkTheme) Color(0xFF07080A) else Color(0xFFFAFAFA)
    val glowColor = Color(0xFFFF6B1A)
    val titleBrush = if (isDarkTheme) {
        Brush.linearGradient(listOf(Color.White, Color(0xFFFFB074)))
    } else {
        Brush.linearGradient(listOf(Color(0xFF18181B), Color(0xFFEA580C)))
    }
    val taglineColor = if (isDarkTheme) Color(0xFFB39B8B) else Color(0xFF785649)
    val craftedByColor = if (isDarkTheme) {
        Color.White.copy(alpha = 0.50f)
    } else {
        Color(0xFF18181B).copy(alpha = 0.50f)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor),
    ) {
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier.size(220.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(210.dp)
                        .scale(glowPulseScale)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    glowColor.copy(alpha = 0.28f),
                                    Color.Transparent,
                                ),
                            ),
                        ),
                )

                Box(
                    modifier = Modifier
                        .size(128.dp)
                        .scale(logoScale.value)
                        .alpha(logoAlpha.value)
                        .clip(RoundedCornerShape(30.dp))
                        .border(
                            width = 1.dp,
                            color = glowColor.copy(alpha = 0.35f),
                            shape = RoundedCornerShape(30.dp),
                        ),
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.quidgy_logo),
                        contentDescription = "Quidgy Logo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = 1.38f
                                scaleY = 1.38f
                            },
                    )

                    val sweep = shimmerProgress.value
                    if (sweep > -0.55f && sweep < 1.55f) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val w = size.width
                            val h = size.height
                            val start = Offset(
                                x = w * sweep - w * 0.45f,
                                y = h * sweep - h * 0.45f,
                            )
                            val end = Offset(
                                x = start.x + w * 0.65f,
                                y = start.y + h * 0.65f,
                            )
                            drawRect(
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color(0x55FFFFFF),
                                        Color(0x66FF944D),
                                        Color.Transparent,
                                    ),
                                    start = start,
                                    end = end,
                                ),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Box(
                modifier = Modifier
                    .width(lineWidth.value.dp)
                    .height(2.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(Color(0xFFFF6B1A), Color(0xFFFFB347)),
                        ),
                    ),
            )

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Quidgy",
                style = TextStyle(
                    brush = titleBrush,
                    fontSize = 36.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = titleLetterSpacing.value.sp,
                ),
                modifier = Modifier
                    .offset(y = titleOffsetY.value.dp)
                    .alpha(titleAlpha.value),
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "QUICK WIDGETS",
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 4.sp,
                color = taglineColor,
                modifier = Modifier.alpha(taglineAlpha.value),
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 40.dp)
                .alpha(footerAlpha.value),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "CRAFTED BY",
                fontSize = 9.sp,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 3.sp,
                color = craftedByColor,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "UMESH LABS",
                fontSize = 13.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                letterSpacing = 4.sp,
                color = glowColor,
            )
        }
    }
}

private data class QuickWidgetTemplate(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val workflow: WidgetWorkflow,
)

private val QUICK_WIDGET_TEMPLATES = listOf(
    QuickWidgetTemplate(
        title = "4G / 5G Switch",
        subtitle = "Instant network toggle",
        icon = Icons.Rounded.SignalCellularAlt,
        workflow = WidgetWorkflow(
            id = "quick_4g_5g",
            label = "4G / 5G",
            isToggle = true,
            onSteps = listOf(WorkflowStep(ActionType.TOGGLE_NETWORK_MODE)),
            offSteps = listOf(WorkflowStep(ActionType.TOGGLE_NETWORK_MODE)),
            stylePreset = WidgetTheme.NOTHING_MONO.name,
            theme = WidgetTheme.NOTHING_MONO.name,
            fontStyle = WidgetFontStyle.MONO.name,
        ),
    ),
    QuickWidgetTemplate(
        title = "Torch On/Off",
        subtitle = "One-tap flashlight",
        icon = Icons.Rounded.FlashlightOn,
        workflow = WidgetWorkflow(
            id = "quick_torch",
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
        ),
    ),
    QuickWidgetTemplate(
        title = "Sleep Mode",
        subtitle = "DND + 10% brightness",
        icon = Icons.Rounded.Bedtime,
        workflow = WidgetWorkflow(
            id = "quick_sleep_mode",
            label = "Sleep Mode",
            isToggle = true,
            onSteps = listOf(
                WorkflowStep(ActionType.SET_DND, mapOf("enabled" to "true")),
                WorkflowStep(ActionType.SET_BRIGHTNESS, mapOf("level" to "10")),
            ),
            offSteps = listOf(
                WorkflowStep(ActionType.SET_DND, mapOf("enabled" to "false")),
                WorkflowStep(ActionType.SET_BRIGHTNESS, mapOf("level" to "60")),
            ),
            stylePreset = WidgetTheme.TERRACOTTA.name,
            theme = WidgetTheme.TERRACOTTA.name,
            fontStyle = WidgetFontStyle.SERIF.name,
        ),
    ),
    QuickWidgetTemplate(
        title = "Silent Mode",
        subtitle = "Do Not Disturb toggle",
        icon = Icons.Rounded.NotificationsOff,
        workflow = WidgetWorkflow(
            id = "quick_silent_mode",
            label = "Silent Mode",
            isToggle = true,
            onSteps = listOf(
                WorkflowStep(ActionType.SET_DND, mapOf("enabled" to "true")),
            ),
            offSteps = listOf(
                WorkflowStep(ActionType.SET_DND, mapOf("enabled" to "false")),
            ),
            stylePreset = WidgetTheme.EDITORIAL_LIGHT.name,
            theme = WidgetTheme.EDITORIAL_LIGHT.name,
            fontStyle = WidgetFontStyle.SERIF.name,
        ),
    ),
    QuickWidgetTemplate(
        title = "Battery & Temp",
        subtitle = "Live % • Temp °C",
        icon = Icons.Rounded.BatteryChargingFull,
        workflow = WidgetWorkflow(
            id = "quick_battery_temp",
            label = "Battery",
            isToggle = false,
            onSteps = listOf(
                WorkflowStep(ActionType.OPEN_SYSTEM_SETTING, mapOf("setting" to "BATTERY")),
            ),
            widgetType = WidgetType.BATTERY_TEMP,
            stylePreset = WidgetTheme.SAGE_MATTE.name,
            theme = WidgetTheme.SAGE_MATTE.name,
            fontStyle = WidgetFontStyle.SERIF.name,
        ),
    ),
    QuickWidgetTemplate(
        title = "Day Progress",
        subtitle = "Date • % elapsed",
        icon = Icons.Rounded.Today,
        workflow = WidgetWorkflow(
            id = "quick_day_progress",
            label = "Day Progress",
            isToggle = false,
            onSteps = emptyList(),
            widgetType = WidgetType.DAY_PROGRESS,
            stylePreset = WidgetTheme.EDITORIAL_DARK.name,
            theme = WidgetTheme.EDITORIAL_DARK.name,
            fontStyle = WidgetFontStyle.SERIF.name,
        ),
    ),
)

@Composable
fun QuidgyApp(
    apiKeyStore: ApiKeyStore,
    themeMode: ThemeMode,
    colorPalette: AppColorPalette,
    defaultWidgetStyle: WidgetTheme,
    isDarkTheme: Boolean,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val usageLimiter = remember(context) { UsageLimiter(context) }

    val savedApiKey by apiKeyStore.apiKeyFlow.collectAsState(initial = "")
    val savedModel by apiKeyStore.modelFlow.collectAsState(initial = WorkflowCompiler.DEFAULT_MODEL)
    val usageSnapshot by usageLimiter.usageFlow.collectAsState(initial = UsageSnapshot())

    var showSettings by remember { mutableStateOf(false) }

    if (showSettings) {
        QuidgySettingsScreen(
            apiKey = savedApiKey,
            modelName = savedModel,
            themeMode = themeMode,
            colorPalette = colorPalette,
            defaultWidgetStyle = defaultWidgetStyle,
            usageSnapshot = usageSnapshot,
            apiKeyStore = apiKeyStore,
            usageLimiter = usageLimiter,
            onBack = { showSettings = false },
        )
    } else {
        QuidgyHomeScreen(
            savedApiKey = savedApiKey,
            savedModel = savedModel,
            defaultWidgetStyle = defaultWidgetStyle,
            isDarkTheme = isDarkTheme,
            usageSnapshot = usageSnapshot,
            usageLimiter = usageLimiter,
            onToggleTheme = {
                scope.launch {
                    val nextMode = if (isDarkTheme) ThemeMode.LIGHT else ThemeMode.DARK
                    apiKeyStore.saveThemeMode(nextMode)
                }
            },
            onOpenSettings = { showSettings = true },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuidgyHomeScreen(
    savedApiKey: String,
    savedModel: String,
    defaultWidgetStyle: WidgetTheme,
    isDarkTheme: Boolean,
    usageSnapshot: UsageSnapshot,
    usageLimiter: UsageLimiter,
    onToggleTheme: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val compiler = remember { WorkflowCompiler() }

    var promptText by remember { mutableStateOf("") }
    var isGenerating by remember { mutableStateOf(false) }
    var generatedWorkflow by remember { mutableStateOf<WidgetWorkflow?>(null) }
    var unsupportedReason by remember { mutableStateOf<String?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }
    var permissionPromptWorkflow by remember { mutableStateOf<WidgetWorkflow?>(null) }

    var hasDndAccess by remember { mutableStateOf(checkDndAccess(context)) }
    var hasWriteSettings by remember { mutableStateOf(Settings.System.canWrite(context)) }
    var hasContactsPermission by remember { mutableStateOf(checkContactsPermission(context)) }
    var hasAudioPermission by remember { mutableStateOf(ActionExecutor.hasAudioReadPermission(context)) }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasDndAccess = checkDndAccess(context)
                hasWriteSettings = Settings.System.canWrite(context)
                hasContactsPermission = checkContactsPermission(context)
                hasAudioPermission = ActionExecutor.hasAudioReadPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasContactsPermission = granted || checkContactsPermission(context)
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasAudioPermission = granted || ActionExecutor.hasAudioReadPermission(context)
    }

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spokenText = matches?.firstOrNull()?.trim().orEmpty()
            if (spokenText.isNotEmpty()) {
                promptText = spokenText
                isError = false
                statusMessage = null
            }
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Quidgy",
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = if (savedApiKey.isBlank()) {
                                "Offline shortcuts ready • Connect AI key in Settings"
                            } else {
                                "AI Key Connected • $savedModel"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onToggleTheme) {
                        Icon(
                            imageVector = if (isDarkTheme) {
                                Icons.Rounded.LightMode
                            } else {
                                Icons.Rounded.DarkMode
                            },
                            contentDescription = if (isDarkTheme) {
                                "Switch to Light Mode"
                            } else {
                                "Switch to Dark Mode"
                            },
                        )
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Settings",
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
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            // Section 1: Ready-Made Offline Templates
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Quick Widgets (Instant, No AI needed)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )

                QUICK_WIDGET_TEMPLATES.chunked(2).forEach { rowTemplates ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        rowTemplates.forEach { template ->
                            QuickWidgetCard(
                                template = template,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    scope.launch {
                                        val requested = pinWorkflowWidget(context, template.workflow)
                                        isError = !requested
                                        statusMessage = if (requested) {
                                            "Pin request sent for \"${template.workflow.label}\""
                                        } else {
                                            "Launcher does not support pinning widgets."
                                        }
                                        if (needsMissingPermissions(template.workflow, hasDndAccess, hasWriteSettings)) {
                                            permissionPromptWorkflow = template.workflow
                                        }
                                    }
                                },
                            )
                        }
                    }
                }
            }

            HorizontalDivider()

            // Section 2: Voice-First AI Prompt Bar
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Create Custom Widget with AI",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )

                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    shape = RoundedCornerShape(50),
                ) {
                    Text(
                        text = "✨ ${usageSnapshot.formatStatusPillText()}",
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    )
                }

                VoicePromptBar(
                    promptText = promptText,
                    isGenerating = isGenerating,
                    onPromptChange = { promptText = it },
                    onMicClick = {
                        val speechIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                            putExtra(
                                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
                            )
                            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                            putExtra(RecognizerIntent.EXTRA_PROMPT, "Describe the widget you want")
                        }
                        try {
                            speechLauncher.launch(speechIntent)
                        } catch (_: ActivityNotFoundException) {
                            isError = true
                            statusMessage = "Voice input is not available on this device."
                        }
                    },
                    onSendClick = {
                        if (savedApiKey.isBlank()) {
                            isError = true
                            statusMessage = "Connect your free Google AI key in Settings first."
                            onOpenSettings()
                            return@VoicePromptBar
                        }

                        scope.launch {
                            if (!usageLimiter.canMakeRequest()) {
                                isError = true
                                statusMessage = usageLimiter.getLimitReachedMessage()
                                return@launch
                            }

                            isGenerating = true
                            statusMessage = null
                            isError = false
                            unsupportedReason = null

                            compiler.compile(promptText, savedApiKey, savedModel)
                                .onSuccess { response ->
                                    usageLimiter.recordUsage()
                                    if (response.supported && response.workflow != null) {
                                        generatedWorkflow = response.workflow.copy(
                                            stylePreset = defaultWidgetStyle.name,
                                            theme = defaultWidgetStyle.name,
                                        )
                                        unsupportedReason = null
                                    } else {
                                        generatedWorkflow = null
                                        unsupportedReason = response.reason
                                    }
                                }
                                .onFailure { throwable ->
                                    isError = true
                                    statusMessage = throwable.message ?: "Failed to generate widget."
                                }

                            isGenerating = false
                        }
                    },
                )
            }

            statusMessage?.let { message ->
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (isError) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer
                        },
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = message,
                        modifier = Modifier.padding(12.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isError) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        },
                    )
                }
            }

            unsupportedReason?.let { reason ->
                UnsupportedRequestCard(reason = reason)
            }

            generatedWorkflow?.let { workflow ->
                WorkflowPreviewCard(
                    workflow = workflow,
                    hasDndAccess = hasDndAccess,
                    hasWriteSettings = hasWriteSettings,
                    hasContactsPermission = hasContactsPermission,
                    hasAudioPermission = hasAudioPermission,
                    onWorkflowUpdated = { updated ->
                        generatedWorkflow = updated
                    },
                    onGrantDndClick = { openDndSettings(context) },
                    onGrantWriteSettingsClick = { openWriteSettings(context) },
                    onGrantContactsClick = {
                        contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                    },
                    onGrantAudioClick = {
                        audioPermissionLauncher.launch(ActionExecutor.requiredAudioPermission())
                    },
                    onPinClick = {
                        val needsAudio = (workflow.onSteps + workflow.offSteps).any {
                            it.action == ActionType.PLAY_MEDIA
                        }
                        if (needsAudio && !hasAudioPermission) {
                            audioPermissionLauncher.launch(ActionExecutor.requiredAudioPermission())
                        }
                        scope.launch {
                            val sanitized = workflow.copy(
                                label = workflow.label.trim().ifEmpty { "Quidgy" },
                            )
                            val requested = pinWorkflowWidget(context, sanitized)
                            isError = !requested
                            statusMessage = if (requested) {
                                "Pin request sent to launcher for \"${sanitized.label}\""
                            } else {
                                "Launcher does not support pinning widgets."
                            }
                        }
                    },
                )
            }
        }
    }

    permissionPromptWorkflow?.let { workflow ->
        MissingPermissionsDialog(
            workflow = workflow,
            hasDndAccess = hasDndAccess,
            hasWriteSettings = hasWriteSettings,
            hasContactsPermission = hasContactsPermission,
            hasAudioPermission = hasAudioPermission,
            onGrantDndClick = { openDndSettings(context) },
            onGrantWriteSettingsClick = { openWriteSettings(context) },
            onGrantContactsClick = {
                contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
            },
            onGrantAudioClick = {
                audioPermissionLauncher.launch(ActionExecutor.requiredAudioPermission())
            },
            onDismiss = { permissionPromptWorkflow = null },
        )
    }
}

@Composable
private fun QuickWidgetCard(
    template: QuickWidgetTemplate,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    ElevatedCard(
        onClick = onClick,
        modifier = modifier.height(124.dp),
        shape = RoundedCornerShape(20.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                shape = RoundedCornerShape(12.dp),
            ) {
                Icon(
                    imageVector = template.icon,
                    contentDescription = null,
                    modifier = Modifier
                        .padding(8.dp)
                        .size(22.dp),
                )
            }
            Column {
                Text(
                    text = template.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
                Text(
                    text = template.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun VoicePromptBar(
    promptText: String,
    isGenerating: Boolean,
    onPromptChange: (String) -> Unit,
    onMicClick: () -> Unit,
    onSendClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextField(
                value = promptText,
                onValueChange = onPromptChange,
                modifier = Modifier.weight(1f),
                placeholder = { Text("Ask for any shortcut...") },
                enabled = !isGenerating,
                maxLines = 4,
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    disabledContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    disabledIndicatorColor = Color.Transparent,
                ),
            )

            IconButton(
                onClick = onMicClick,
                enabled = !isGenerating,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Mic,
                    contentDescription = "Voice input",
                )
            }

            FilledIconButton(
                onClick = onSendClick,
                enabled = !isGenerating && promptText.isNotBlank(),
            ) {
                if (isGenerating) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                } else {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "Generate Widget",
                    )
                }
            }
        }
    }
}

@Composable
private fun UnsupportedRequestCard(reason: String) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
        ),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                imageVector = Icons.Rounded.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Not Supported as an Offline Widget",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = reason,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun WorkflowPreviewCard(
    workflow: WidgetWorkflow,
    hasDndAccess: Boolean,
    hasWriteSettings: Boolean,
    hasContactsPermission: Boolean,
    hasAudioPermission: Boolean,
    onWorkflowUpdated: (WidgetWorkflow) -> Unit,
    onGrantDndClick: () -> Unit,
    onGrantWriteSettingsClick: () -> Unit,
    onGrantContactsClick: () -> Unit,
    onGrantAudioClick: () -> Unit,
    onPinClick: () -> Unit,
) {
    val allSteps = workflow.onSteps + workflow.offSteps
    val needsDnd = allSteps.any { it.action == ActionType.SET_DND }
    val needsBrightness = allSteps.any {
        it.action == ActionType.SET_BRIGHTNESS ||
            (it.action == ActionType.SET_ANDROID_SETTING &&
                it.params["table"]?.equals("SYSTEM", ignoreCase = true) == true)
    }
    val needsContacts = allSteps.any { it.action == ActionType.WHATSAPP_MESSAGE }
    val needsAudio = allSteps.any { it.action == ActionType.PLAY_MEDIA }
    var showCustomizer by remember { mutableStateOf(false) }

    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = workflow.label.ifBlank { "Quidgy" },
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = if (workflow.isToggle) "Mode: Toggle (ON / OFF)" else "Mode: One-Shot",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )

            HorizontalDivider()

            StepSection(
                title = if (workflow.isToggle) "ON Steps" else "Steps",
                steps = workflow.onSteps,
            )

            if (workflow.isToggle && workflow.offSteps.isNotEmpty()) {
                StepSection(title = "OFF Steps", steps = workflow.offSteps)
            }

            if (needsDnd || needsBrightness || needsContacts || needsAudio) {
                HorizontalDivider()
                Text(
                    text = "Required Permissions",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                if (needsDnd) {
                    PermissionRow(
                        label = "Do Not Disturb Access",
                        granted = hasDndAccess,
                        onGrantClick = onGrantDndClick,
                    )
                }
                if (needsBrightness) {
                    PermissionRow(
                        label = "Modify System Settings",
                        granted = hasWriteSettings,
                        onGrantClick = onGrantWriteSettingsClick,
                    )
                }
                if (needsContacts) {
                    PermissionRow(
                        label = "Contacts Access",
                        granted = hasContactsPermission,
                        onGrantClick = onGrantContactsClick,
                    )
                }
                if (needsAudio) {
                    PermissionRow(
                        label = "Audio / Music Access",
                        granted = hasAudioPermission,
                        onGrantClick = onGrantAudioClick,
                    )
                }
            }

            HorizontalDivider()

            TextButton(
                onClick = { showCustomizer = !showCustomizer },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (showCustomizer) "Hide Customizer" else "Customize Look")
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = if (showCustomizer) {
                        Icons.Rounded.ExpandLess
                    } else {
                        Icons.Rounded.ExpandMore
                    },
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            }

            AnimatedVisibility(visible = showCustomizer) {
                WidgetCustomizerSection(
                    workflow = workflow,
                    onWorkflowChange = onWorkflowUpdated,
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Button(
                onClick = onPinClick,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Pin to Home Screen")
            }
        }
    }
}

@Composable
private fun MissingPermissionsDialog(
    workflow: WidgetWorkflow,
    hasDndAccess: Boolean,
    hasWriteSettings: Boolean,
    hasContactsPermission: Boolean,
    hasAudioPermission: Boolean,
    onGrantDndClick: () -> Unit,
    onGrantWriteSettingsClick: () -> Unit,
    onGrantContactsClick: () -> Unit,
    onGrantAudioClick: () -> Unit,
    onDismiss: () -> Unit,
) {
    val allSteps = workflow.onSteps + workflow.offSteps
    val needsDnd = allSteps.any { it.action == ActionType.SET_DND }
    val needsBrightness = allSteps.any { it.action == ActionType.SET_BRIGHTNESS }
    val needsContacts = allSteps.any { it.action == ActionType.WHATSAPP_MESSAGE }
    val needsAudio = allSteps.any { it.action == ActionType.PLAY_MEDIA }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Enable Permissions for ${workflow.label}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "This widget needs Android permission to run all steps when tapped.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (needsDnd) {
                    PermissionRow(
                        label = "Do Not Disturb Access",
                        granted = hasDndAccess,
                        onGrantClick = onGrantDndClick,
                    )
                }
                if (needsBrightness) {
                    PermissionRow(
                        label = "Modify System Settings",
                        granted = hasWriteSettings,
                        onGrantClick = onGrantWriteSettingsClick,
                    )
                }
                if (needsContacts) {
                    PermissionRow(
                        label = "Contacts Access",
                        granted = hasContactsPermission,
                        onGrantClick = onGrantContactsClick,
                    )
                }
                if (needsAudio) {
                    PermissionRow(
                        label = "Audio / Music Access",
                        granted = hasAudioPermission,
                        onGrantClick = onGrantAudioClick,
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text("Done")
            }
        },
    )
}

@Composable
private fun StepSection(title: String, steps: List<WorkflowStep>) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        steps.forEachIndexed { index, step ->
            val paramsText = if (step.params.isEmpty()) {
                ""
            } else {
                step.params.entries.joinToString(", ", prefix = " (", postfix = ")") { (k, v) ->
                    "$k=$v"
                }
            }
            Text(
                text = "${index + 1}. ${step.action.name}$paramsText",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
private fun PermissionRow(
    label: String,
    granted: Boolean,
    onGrantClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = label, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = if (granted) "Granted" else "Needs permission",
                style = MaterialTheme.typography.bodySmall,
                color = if (granted) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.error
                },
            )
        }
        if (!granted) {
            OutlinedButton(onClick = onGrantClick) {
                Text("Grant")
            }
        }
    }
}

private fun needsMissingPermissions(
    workflow: WidgetWorkflow,
    hasDndAccess: Boolean,
    hasWriteSettings: Boolean,
): Boolean {
    val allSteps = workflow.onSteps + workflow.offSteps
    val needsDnd = allSteps.any { it.action == ActionType.SET_DND } && !hasDndAccess
    val needsBrightness = allSteps.any { it.action == ActionType.SET_BRIGHTNESS } && !hasWriteSettings
    return needsDnd || needsBrightness
}

private fun checkDndAccess(context: Context): Boolean {
    val notificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
    return notificationManager?.isNotificationPolicyAccessGranted == true
}

private fun checkContactsPermission(context: Context): Boolean {
    return ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.READ_CONTACTS,
    ) == PackageManager.PERMISSION_GRANTED
}

private fun openDndSettings(context: Context) {
    val intent = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
    context.startActivity(intent)
}

private fun openWriteSettings(context: Context) {
    val intent = Intent(
        Settings.ACTION_MANAGE_WRITE_SETTINGS,
        "package:${context.packageName}".toUri(),
    )
    context.startActivity(intent)
}

private suspend fun pinWorkflowWidget(
    context: Context,
    workflow: WidgetWorkflow,
): Boolean {
    val workflowJson = WorkflowJson.encode(workflow)
    PendingWidgetConfigStore.savePendingWorkflowJson(context, workflowJson)

    val callbackIntent = Intent(context, DynamicWidgetReceiver::class.java).apply {
        action = DynamicWidgetReceiver.ACTION_WIDGET_PINNED
        putExtra(DynamicWidgetReceiver.EXTRA_WORKFLOW_JSON, workflowJson)
    }
    val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
    } else {
        PendingIntent.FLAG_UPDATE_CURRENT
    }
    val successCallback = PendingIntent.getBroadcast(
        context,
        workflow.id.hashCode(),
        callbackIntent,
        flags,
    )

    return GlanceAppWidgetManager(context).requestPinGlanceAppWidget(
        receiver = DynamicWidgetReceiver::class.java,
        preview = DynamicWidget(),
        previewState = preferencesOf(
            DynamicWidgetKeys.WORKFLOW_JSON to workflowJson,
            DynamicWidgetKeys.IS_ACTIVE to false,
        ),
        successCallback = successCallback,
    )
}

@Preview(showBackground = true)
@Composable
fun QuidgyHomePreview() {
    QuidgyTheme {
        WorkflowPreviewCard(
            workflow = WidgetWorkflow(
                id = "night_mode",
                label = "Sleep Mode",
                isToggle = true,
                onSteps = listOf(
                    WorkflowStep(ActionType.SET_DND, mapOf("enabled" to "true")),
                    WorkflowStep(ActionType.SET_BRIGHTNESS, mapOf("level" to "10")),
                ),
                offSteps = listOf(
                    WorkflowStep(ActionType.SET_DND, mapOf("enabled" to "false")),
                    WorkflowStep(ActionType.SET_BRIGHTNESS, mapOf("level" to "60")),
                ),
            ),
            hasDndAccess = true,
            hasWriteSettings = false,
            hasContactsPermission = false,
            hasAudioPermission = true,
            onWorkflowUpdated = {},
            onGrantDndClick = {},
            onGrantWriteSettingsClick = {},
            onGrantContactsClick = {},
            onGrantAudioClick = {},
            onPinClick = {},
        )
    }
}
