package com.wzbx.cinetrack.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** DataStore 实例，整个进程共用一份。 */
private val Context.settingsDataStore by preferencesDataStore(name = "settings")

/**
 * 用户偏好设置。
 *
 * 目前只有一项：上映提醒提前几天（3 / 7 / 30）。
 * 用 DataStore 而不是 SharedPreferences，是因为读取是 Flow，设置页和 Worker 都能直接观察变化。
 */
class SettingsRepository(private val context: Context) {

    private val reminderDaysKey = intPreferencesKey("reminder_days")

    val reminderDays: Flow<Int> = context.settingsDataStore.data
        .map { prefs ->
            prefs[reminderDaysKey]?.takeIf { it in ALLOWED_DAYS } ?: DEFAULT_REMINDER_DAYS
        }

    suspend fun setReminderDays(days: Int) {
        if (days !in ALLOWED_DAYS) return
        context.settingsDataStore.edit { prefs -> prefs[reminderDaysKey] = days }
    }

    companion object {
        val ALLOWED_DAYS = listOf(3, 7, 30)
        const val DEFAULT_REMINDER_DAYS = 3
    }
}
