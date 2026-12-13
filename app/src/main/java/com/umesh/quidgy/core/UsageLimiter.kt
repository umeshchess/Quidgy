package com.umesh.quidgy.core

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val Context.usageDataStore by preferencesDataStore(name = "quidgy_usage_limits")

enum class LimitMode(val storageValue: String, val displayLabel: String) {
    DAILY("DAILY", "Daily"),
    MONTHLY("MONTHLY", "Monthly"),
    UNLIMITED("UNLIMITED", "Unlimited");

    companion object {
        fun fromStorage(raw: String?): LimitMode =
            entries.firstOrNull { it.storageValue.equals(raw, ignoreCase = true) } ?: DAILY
    }
}

data class UsageSnapshot(
    val mode: LimitMode = LimitMode.DAILY,
    val cap: Int = UsageLimiter.DEFAULT_CAP,
    val used: Int = 0,
    val remaining: Int = UsageLimiter.DEFAULT_CAP,
) {
    fun formatStatusPillText(): String = when (mode) {
        LimitMode.DAILY -> "$remaining of $cap AI widgets left today"
        LimitMode.MONTHLY -> "$remaining of $cap left this month"
        LimitMode.UNLIMITED -> "Unlimited AI mode"
    }
}

/**
 * Local DataStore-backed rate limiter for AI widget compilation.
 * Resets usage automatically when the calendar day or month rolls over.
 */
class UsageLimiter(context: Context) {

    private val appContext = context.applicationContext

    val usageFlow: Flow<UsageSnapshot> = appContext.usageDataStore.data.map { prefs ->
        buildSnapshot(prefs)
    }

    suspend fun canMakeRequest(): Boolean {
        val snapshot = syncPeriodAndRead()
        return snapshot.mode == LimitMode.UNLIMITED || snapshot.used < snapshot.cap
    }

    suspend fun recordUsage() {
        appContext.usageDataStore.edit { prefs ->
            val mode = LimitMode.fromStorage(prefs[LIMIT_MODE])
            val periodKey = computePeriodKey(mode)
            val lastKey = prefs[LAST_PERIOD_KEY]
            val currentUsage = if (lastKey == periodKey) {
                (prefs[USAGE_COUNT] ?: 0).coerceAtLeast(0)
            } else {
                0
            }
            prefs[LAST_PERIOD_KEY] = periodKey
            prefs[USAGE_COUNT] = currentUsage + 1
        }
    }

    suspend fun remainingCount(): Int {
        val snapshot = syncPeriodAndRead()
        return snapshot.remaining
    }

    suspend fun getStatusPillText(): String {
        val snapshot = syncPeriodAndRead()
        return snapshot.formatStatusPillText()
    }

    suspend fun getLimitReachedMessage(): String {
        val snapshot = syncPeriodAndRead()
        return when (snapshot.mode) {
            LimitMode.DAILY ->
                "Daily limit reached. Resets tomorrow, or adjust your limit in Settings."
            LimitMode.MONTHLY ->
                "Monthly limit reached. Resets next month, or adjust your limit in Settings."
            LimitMode.UNLIMITED -> ""
        }
    }

    suspend fun updateConfig(mode: LimitMode, cap: Int) {
        val safeCap = cap.coerceAtLeast(1)
        val periodKey = computePeriodKey(mode)
        appContext.usageDataStore.edit { prefs ->
            val lastKey = prefs[LAST_PERIOD_KEY]
            if (lastKey != periodKey) {
                prefs[USAGE_COUNT] = 0
                prefs[LAST_PERIOD_KEY] = periodKey
            }
            prefs[LIMIT_MODE] = mode.storageValue
            prefs[LIMIT_CAP] = safeCap
        }
    }

    private suspend fun syncPeriodAndRead(): UsageSnapshot {
        val currentPrefs = appContext.usageDataStore.data.first()
        val mode = LimitMode.fromStorage(currentPrefs[LIMIT_MODE])
        val periodKey = computePeriodKey(mode)
        if (currentPrefs[LAST_PERIOD_KEY] != periodKey) {
            appContext.usageDataStore.edit { prefs ->
                val activeMode = LimitMode.fromStorage(prefs[LIMIT_MODE])
                val activePeriodKey = computePeriodKey(activeMode)
                if (prefs[LAST_PERIOD_KEY] != activePeriodKey) {
                    prefs[USAGE_COUNT] = 0
                    prefs[LAST_PERIOD_KEY] = activePeriodKey
                }
            }
            return buildSnapshot(appContext.usageDataStore.data.first())
        }
        return buildSnapshot(currentPrefs)
    }

    private fun buildSnapshot(prefs: Preferences): UsageSnapshot {
        val mode = LimitMode.fromStorage(prefs[LIMIT_MODE])
        val cap = (prefs[LIMIT_CAP] ?: DEFAULT_CAP).coerceAtLeast(1)
        val periodKey = computePeriodKey(mode)
        val storedKey = prefs[LAST_PERIOD_KEY]
        val used = if (storedKey == periodKey) {
            (prefs[USAGE_COUNT] ?: 0).coerceAtLeast(0)
        } else {
            0
        }
        val remaining = when (mode) {
            LimitMode.UNLIMITED -> Int.MAX_VALUE
            LimitMode.DAILY, LimitMode.MONTHLY -> (cap - used).coerceAtLeast(0)
        }
        return UsageSnapshot(
            mode = mode,
            cap = cap,
            used = used,
            remaining = remaining,
        )
    }

    private fun computePeriodKey(mode: LimitMode, date: LocalDate = LocalDate.now()): String {
        return when (mode) {
            LimitMode.DAILY -> date.format(DateTimeFormatter.ISO_LOCAL_DATE)
            LimitMode.MONTHLY -> date.format(MONTH_FORMATTER)
            LimitMode.UNLIMITED -> "UNLIMITED"
        }
    }

    companion object {
        const val DEFAULT_CAP = 15

        private val MONTH_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM")
        private val LIMIT_MODE = stringPreferencesKey("limit_mode")
        private val LIMIT_CAP = intPreferencesKey("limit_cap")
        private val USAGE_COUNT = intPreferencesKey("usage_count")
        private val LAST_PERIOD_KEY = stringPreferencesKey("last_period_key")
    }
}
