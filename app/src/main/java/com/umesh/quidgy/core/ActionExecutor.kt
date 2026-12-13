package com.umesh.quidgy.core

import android.Manifest
import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.ContactsContract
import android.provider.MediaStore
import android.provider.Settings
import android.util.Log
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import com.umesh.quidgy.actions.NetworkModeManager

/**
 * Executes compiled [WorkflowStep] lists completely offline using local system services.
 */
class ActionExecutor(
    private val context: Context,
    private val networkModeManager: NetworkModeManager = NetworkModeManager(context),
) {

    fun execute(steps: List<WorkflowStep>): Boolean {
        var allSucceeded = true
        for (step in steps) {
            val succeeded = executeStep(step)
            if (!succeeded) {
                allSucceeded = false
            }
        }
        return allSucceeded
    }

    fun executeStep(step: WorkflowStep): Boolean {
        return when (step.action) {
            ActionType.TOGGLE_NETWORK_MODE -> executeNetworkMode(step.params)
            ActionType.SET_FLASHLIGHT -> executeFlashlight(step.params)
            ActionType.SET_DND -> executeDnd(step.params)
            ActionType.SET_BRIGHTNESS -> executeBrightness(step.params)
            ActionType.LAUNCH_APP -> executeLaunchApp(step.params)
            ActionType.OPEN_URL -> executeOpenUrl(step.params)
            ActionType.PLAY_MEDIA -> executePlayMedia(step.params)
            ActionType.SET_NIGHT_LIGHT -> executeNightLight(step.params)
            ActionType.OPEN_SYSTEM_SETTING -> executeOpenSystemSetting(step.params)
            ActionType.WHATSAPP_MESSAGE -> executeWhatsAppMessage(step.params)
            ActionType.SET_ANDROID_SETTING -> executeAndroidSetting(step.params)
        }
    }

    private fun executeNetworkMode(@Suppress("UNUSED_PARAMETER") params: Map<String, String>): Boolean {
        return networkModeManager.openNetworkFallback()
    }

    private fun executeFlashlight(params: Map<String, String>): Boolean {
        val enabled = params["enabled"]?.toBooleanStrictOrNull()
            ?: params["state"]?.equals("on", ignoreCase = true)
            ?: true

        val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
            ?: return false

        return try {
            val cameraId = findTorchCameraId(cameraManager) ?: return false
            cameraManager.setTorchMode(cameraId, enabled)
            true
        } catch (e: CameraAccessException) {
            Log.w(TAG, "Unable to toggle flashlight", e)
            false
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "Invalid camera torch target", e)
            false
        } catch (e: SecurityException) {
            Log.w(TAG, "Missing permission for flashlight", e)
            false
        }
    }

    private fun findTorchCameraId(cameraManager: CameraManager): String? {
        var fallbackCameraId: String? = null
        for (cameraId in cameraManager.cameraIdList) {
            val characteristics = cameraManager.getCameraCharacteristics(cameraId)
            val hasFlash = characteristics.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            if (!hasFlash) continue

            val lensFacing = characteristics.get(CameraCharacteristics.LENS_FACING)
            if (lensFacing == CameraCharacteristics.LENS_FACING_BACK) {
                return cameraId
            }
            if (fallbackCameraId == null) {
                fallbackCameraId = cameraId
            }
        }
        return fallbackCameraId
    }

    private fun executeDnd(params: Map<String, String>): Boolean {
        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return false

        if (!notificationManager.isNotificationPolicyAccessGranted) {
            val intent = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(intent) }
            return false
        }

        val enabled = params["enabled"]?.toBooleanStrictOrNull()
            ?: params["state"]?.equals("on", ignoreCase = true)
            ?: true
        val mode = params["mode"]?.lowercase()

        val filter = if (!enabled || mode == "all") {
            NotificationManager.INTERRUPTION_FILTER_ALL
        } else {
            when (mode) {
                "none", "total_silence" -> NotificationManager.INTERRUPTION_FILTER_NONE
                "alarms", "alarms_only" -> NotificationManager.INTERRUPTION_FILTER_ALARMS
                else -> NotificationManager.INTERRUPTION_FILTER_PRIORITY
            }
        }

        notificationManager.setInterruptionFilter(filter)
        return true
    }

    private fun executeBrightness(params: Map<String, String>): Boolean {
        if (!Settings.System.canWrite(context)) {
            val intent = Intent(
                Settings.ACTION_MANAGE_WRITE_SETTINGS,
                Uri.parse("package:${context.packageName}"),
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(intent) }
            return false
        }

        val resolver = context.contentResolver
        val autoMode = params["auto"]?.toBooleanStrictOrNull() ?: false
        if (autoMode) {
            Settings.System.putInt(
                resolver,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC,
            )
            return true
        }

        val levelPercent = (
            params["level"]?.toIntOrNull()
                ?: params["percent"]?.toIntOrNull()
                ?: params["brightness"]?.toIntOrNull()
                ?: 50
            ).coerceIn(0, 100)

        val systemBrightness = (levelPercent * 255) / 100
        Settings.System.putInt(
            resolver,
            Settings.System.SCREEN_BRIGHTNESS_MODE,
            Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL,
        )
        return Settings.System.putInt(
            resolver,
            Settings.System.SCREEN_BRIGHTNESS,
            systemBrightness,
        )
    }

    fun resolveLaunchIntent(params: Map<String, String>): Intent? {
        val packageName = (params["packageName"] ?: params["package"])?.trim()
        if (packageName.isNullOrBlank()) return null

        val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
        if (launchIntent == null) {
            Log.w(TAG, "No launch intent found for package=$packageName")
            showToast("App not installed: $packageName")
            return null
        }

        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return launchIntent
    }

    private fun executeLaunchApp(params: Map<String, String>): Boolean {
        val launchIntent = resolveLaunchIntent(params) ?: return false
        return try {
            context.startActivity(launchIntent)
            true
        } catch (e: Exception) {
            Log.w(TAG, "Failed launching package ${launchIntent.`package`}", e)
            false
        }
    }

    private fun executeOpenUrl(params: Map<String, String>): Boolean {
        val rawUrl = params["url"]?.trim()
        if (rawUrl.isNullOrBlank()) return false

        val normalizedUrl = if (rawUrl.contains("://")) rawUrl else "https://$rawUrl"
        val uri = Uri.parse(normalizedUrl)
        val scheme = uri.scheme?.lowercase()
        if (scheme != "http" && scheme != "https") {
            Log.w(TAG, "Unsupported URL scheme: $scheme")
            return false
        }

        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            Log.w(TAG, "Failed opening URL $normalizedUrl", e)
            false
        }
    }

    private fun executePlayMedia(params: Map<String, String>): Boolean {
        val rawQuery = params["query"]?.trim().orEmpty()
        val cleanQuery = cleanMediaQuery(rawQuery)

        if (!hasAudioReadPermission(context)) {
            showToast("Grant audio permission to play local music")
            return false
        }

        if (cleanQuery.isBlank()) {
            showToast("No local song found matching '$cleanQuery'")
            return false
        }

        val songUri = findLocalAudioUri(cleanQuery)
        if (songUri == null) {
            showToast("No local song found matching '$cleanQuery'")
            return false
        }

        val playIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(songUri, "audio/*")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        return try {
            context.startActivity(playIntent)
            true
        } catch (_: ActivityNotFoundException) {
            showToast("No compatible local music player found")
            false
        } catch (e: Exception) {
            Log.w(TAG, "Failed launching local audio for uri=$songUri", e)
            showToast("Unable to play local song")
            false
        }
    }

    private fun cleanMediaQuery(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        val filtered = trimmed
            .split(Regex("\\s+"))
            .filterNot { it.lowercase() in MEDIA_FILLER_WORDS }
            .joinToString(" ")
            .trim()
        return filtered.ifEmpty { trimmed }
    }

    private fun findLocalAudioUri(cleanQuery: String): Uri? {
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.ALBUM,
        )
        val selection =
            "${MediaStore.Audio.Media.TITLE} LIKE ? OR " +
                "${MediaStore.Audio.Media.DISPLAY_NAME} LIKE ? OR " +
                "${MediaStore.Audio.Media.ALBUM} LIKE ?"
        val pattern = "%$cleanQuery%"
        val selectionArgs = arrayOf(pattern, pattern, pattern)

        return try {
            context.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                null,
            )?.use { cursor ->
                if (!cursor.moveToFirst()) return@use null
                val idColumn = cursor.getColumnIndex(MediaStore.Audio.Media._ID)
                if (idColumn < 0) return@use null
                val id = cursor.getLong(idColumn)
                ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)
            }
        } catch (e: SecurityException) {
            Log.w(TAG, "Audio permission denied querying MediaStore", e)
            null
        } catch (e: Exception) {
            Log.w(TAG, "Failed querying MediaStore.Audio for query=$cleanQuery", e)
            null
        }
    }

    private fun executeNightLight(params: Map<String, String>): Boolean {
        val enabled = params["enabled"]?.toBooleanStrictOrNull()
            ?: params["state"]?.equals("on", ignoreCase = true)
            ?: true

        val hasSecureWrite = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.WRITE_SECURE_SETTINGS,
        ) == PackageManager.PERMISSION_GRANTED

        if (hasSecureWrite) {
            try {
                return Settings.Secure.putInt(
                    context.contentResolver,
                    "night_display_activated",
                    if (enabled) 1 else 0,
                )
            } catch (e: SecurityException) {
                Log.w(TAG, "WRITE_SECURE_SETTINGS write failed for night light", e)
            } catch (e: Exception) {
                Log.w(TAG, "Failed writing night_display_activated", e)
            }
        }

        showToast("Grant WRITE_SECURE_SETTINGS via ADB for auto-toggle")
        return launchFirstSupportedSettings(
            Intent(Settings.ACTION_NIGHT_DISPLAY_SETTINGS),
            Intent(Settings.ACTION_DISPLAY_SETTINGS),
        )
    }

    private fun executeOpenSystemSetting(params: Map<String, String>): Boolean {
        val settingKey = params["setting"]?.trim()?.uppercase()
        val action = when (settingKey) {
            "WIFI" -> Settings.ACTION_WIFI_SETTINGS
            "BLUETOOTH" -> Settings.ACTION_BLUETOOTH_SETTINGS
            "DISPLAY" -> Settings.ACTION_DISPLAY_SETTINGS
            "BATTERY" -> Intent.ACTION_POWER_USAGE_SUMMARY
            "SOUND" -> Settings.ACTION_SOUND_SETTINGS
            else -> {
                Log.w(TAG, "Unsupported system setting: $settingKey")
                return false
            }
        }
        return launchFirstSupportedSettings(Intent(action))
    }

    private fun executeAndroidSetting(params: Map<String, String>): Boolean {
        val table = params["table"]?.trim()?.uppercase()
        val key = params["key"]?.trim()
        val value = params["value"]?.trim()

        if (table.isNullOrEmpty() || key.isNullOrEmpty() || value == null) {
            Log.w(TAG, "Missing table/key/value for SET_ANDROID_SETTING: $params")
            return false
        }

        return when (table) {
            "SYSTEM" -> {
                if (!Settings.System.canWrite(context)) {
                    showToast("Grant Modify System Settings permission")
                    val intent = Intent(
                        Settings.ACTION_MANAGE_WRITE_SETTINGS,
                        "package:${context.packageName}".toUri(),
                    ).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    runCatching { context.startActivity(intent) }
                    return false
                }
                try {
                    Settings.System.putString(context.contentResolver, key, value)
                } catch (e: SecurityException) {
                    Log.w(TAG, "System setting write failed for key=$key", e)
                    showToast("Grant Modify System Settings permission")
                    false
                } catch (e: Exception) {
                    Log.w(TAG, "Failed writing SYSTEM setting $key=$value", e)
                    false
                }
            }

            "SECURE", "GLOBAL" -> {
                val hasSecureWrite = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.WRITE_SECURE_SETTINGS,
                ) == PackageManager.PERMISSION_GRANTED
                if (!hasSecureWrite) {
                    showToast("Grant WRITE_SECURE_SETTINGS via ADB for this tweak")
                    return false
                }
                try {
                    if (table == "SECURE") {
                        Settings.Secure.putString(context.contentResolver, key, value)
                    } else {
                        Settings.Global.putString(context.contentResolver, key, value)
                    }
                } catch (e: SecurityException) {
                    Log.w(TAG, "$table setting write failed for key=$key", e)
                    showToast("Grant WRITE_SECURE_SETTINGS via ADB for this tweak")
                    false
                } catch (e: Exception) {
                    Log.w(TAG, "Failed writing $table setting $key=$value", e)
                    false
                }
            }

            else -> {
                Log.w(TAG, "Unsupported Android settings table: $table")
                false
            }
        }
    }

    private fun executeWhatsAppMessage(params: Map<String, String>): Boolean {
        val contact = params["contact"]?.trim().orEmpty()
        val message = params["message"].orEmpty()
        val encodedMessage = Uri.encode(message)

        val rawNumber = if (looksLikePhoneNumber(contact)) {
            contact
        } else if (hasContactsPermission()) {
            lookupPhoneNumberByName(contact)
        } else {
            null
        }

        val cleanNumber = rawNumber?.let { normalizePhoneNumber(it) }?.takeIf { it.isNotEmpty() }
        if (cleanNumber != null) {
            val uri = "https://api.whatsapp.com/send?phone=$cleanNumber&text=$encodedMessage".toUri()
            return launchWhatsAppUri(uri)
        }

        val missingLabel = contact.ifEmpty { "unknown" }
        showToast("Contact not found: $missingLabel")
        val fallbackUri = "https://wa.me/?text=$encodedMessage".toUri()
        return launchWhatsAppUri(fallbackUri)
    }

    private fun launchWhatsAppUri(uri: Uri): Boolean {
        val whatsAppIntent = Intent(Intent.ACTION_VIEW, uri).apply {
            setPackage(WHATSAPP_PACKAGE)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(whatsAppIntent)
            true
        } catch (_: ActivityNotFoundException) {
            val genericIntent = Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                context.startActivity(genericIntent)
                true
            } catch (e: Exception) {
                Log.w(TAG, "No app available to handle WhatsApp URI", e)
                showToast("WhatsApp is not installed")
                false
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed launching WhatsApp message", e)
            false
        }
    }

    private fun looksLikePhoneNumber(input: String): Boolean {
        if (input.isEmpty()) return false
        val validChars = input.all { it.isDigit() || it in "+-() " }
        val digitCount = input.count { it.isDigit() }
        return validChars && digitCount >= 7
    }

    private fun hasContactsPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS,
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun lookupPhoneNumberByName(nameQuery: String): String? {
        if (nameQuery.isBlank()) return null
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
        )
        val selection = "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?"
        val selectionArgs = arrayOf("%$nameQuery%")
        return try {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                null,
            )?.use { cursor ->
                val nameIndex =
                    cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numberIndex =
                    cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                while (cursor.moveToNext()) {
                    val displayName = if (nameIndex >= 0) cursor.getString(nameIndex) else null
                    val number = if (numberIndex >= 0) cursor.getString(numberIndex) else null
                    if (!number.isNullOrBlank() &&
                        (displayName == null || displayName.contains(nameQuery, ignoreCase = true))
                    ) {
                        return@use number
                    }
                }
                null
            }
        } catch (e: SecurityException) {
            Log.w(TAG, "READ_CONTACTS permission denied during lookup", e)
            null
        } catch (e: Exception) {
            Log.w(TAG, "Failed querying contacts for $nameQuery", e)
            null
        }
    }

    private fun normalizePhoneNumber(raw: String): String {
        val stripped = raw.replace(Regex("[\\s\\-()+]"), "").filter { it.isDigit() }
        return if (stripped.length == 10) "91$stripped" else stripped
    }

    private fun launchFirstSupportedSettings(vararg intents: Intent): Boolean {
        for (intent in intents) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                context.startActivity(intent)
                return true
            } catch (_: ActivityNotFoundException) {
                Log.d(TAG, "Settings action unavailable: ${intent.action}")
            } catch (e: Exception) {
                Log.w(TAG, "Failed launching settings action: ${intent.action}", e)
            }
        }
        return false
    }

    private fun showToast(message: String) {
        Handler(Looper.getMainLooper()).post {
            Toast.makeText(context.applicationContext, message, Toast.LENGTH_SHORT).show()
        }
    }

    companion object {
        private const val TAG = "ActionExecutor"
        private const val WHATSAPP_PACKAGE = "com.whatsapp"
        private val MEDIA_FILLER_WORDS = setOf("song", "songs", "music", "track", "tracks", "mp3")

        fun requiredAudioPermission(): String {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Manifest.permission.READ_MEDIA_AUDIO
            } else {
                Manifest.permission.READ_EXTERNAL_STORAGE
            }
        }

        fun hasAudioReadPermission(context: Context): Boolean {
            return ContextCompat.checkSelfPermission(
                context,
                requiredAudioPermission(),
            ) == PackageManager.PERMISSION_GRANTED
        }
    }
}
