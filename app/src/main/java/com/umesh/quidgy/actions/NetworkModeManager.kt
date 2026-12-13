package com.umesh.quidgy.actions

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.util.Log

/**
 * Opens OEM-aware preferred network settings (RadioInfo -> SIM Network Settings)
 * completely standalone without requiring root, ADB, or external apps.
 */
class NetworkModeManager(private val context: Context) {

    fun openNetworkFallback(): Boolean {
        val candidateIntents = listOf(
            Intent().setClassName(
                "com.android.phone",
                "com.android.phone.settings.RadioInfo",
            ),
            Intent().setClassName(
                "com.android.settings",
                "com.android.settings.RadioInfo",
            ),
            Intent(Settings.ACTION_NETWORK_OPERATOR_SETTINGS),
        )

        for (intent in candidateIntents) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                context.startActivity(intent)
                return true
            } catch (_: ActivityNotFoundException) {
                Log.d(TAG, "Fallback target not found: ${intent.component ?: intent.action}")
            } catch (_: SecurityException) {
                Log.d(TAG, "Fallback target not exported/accessible: ${intent.component ?: intent.action}")
            } catch (e: Exception) {
                Log.w(TAG, "Failed launching fallback target: ${intent.component ?: intent.action}", e)
            }
        }
        return false
    }

    private companion object {
        const val TAG = "NetworkModeManager"
    }
}
