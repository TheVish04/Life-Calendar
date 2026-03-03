package com.lifecalendar

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.Calendar

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class SettingsManager(private val context: Context) {
    companion object {
        val GOAL_NAME = stringPreferencesKey("goal_name")
        val START_DATE = longPreferencesKey("start_date")
        val END_DATE = longPreferencesKey("end_date")
        val VACATION_START = longPreferencesKey("vacation_start")
        val VACATION_END = longPreferencesKey("vacation_end")
        val IS_LIFE_CALENDAR = booleanPreferencesKey("is_life_calendar")
        val USE_CUSTOM_BG = booleanPreferencesKey("use_custom_bg")
    }

    val goalNameFlow: Flow<String> = context.dataStore.data.map { preferences ->
        preferences[GOAL_NAME] ?: "My Goal"
    }

    val startDateFlow: Flow<Long> = context.dataStore.data.map { preferences ->
        preferences[START_DATE] ?: Calendar.getInstance().timeInMillis
    }

    val endDateFlow: Flow<Long> = context.dataStore.data.map { preferences ->
        preferences[END_DATE] ?: (Calendar.getInstance().timeInMillis + 30L * 24 * 60 * 60 * 1000)
    }

    val vacationStartFlow: Flow<Long> = context.dataStore.data.map { preferences ->
        preferences[VACATION_START] ?: 0L
    }

    val vacationEndFlow: Flow<Long> = context.dataStore.data.map { preferences ->
        preferences[VACATION_END] ?: 0L
    }

    val isLifeCalendarFlow: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[IS_LIFE_CALENDAR] ?: false
    }

    val useCustomBgFlow: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[USE_CUSTOM_BG] ?: false
    }

    suspend fun saveGoal(name: String, start: Long, end: Long, vacationStart: Long = 0L, vacationEnd: Long = 0L, isLifeCalendar: Boolean = false, useCustomBg: Boolean = false) {
        context.dataStore.edit { preferences ->
            preferences[GOAL_NAME] = name
            preferences[START_DATE] = start
            preferences[END_DATE] = end
            preferences[VACATION_START] = vacationStart
            preferences[VACATION_END] = vacationEnd
            preferences[IS_LIFE_CALENDAR] = isLifeCalendar
            preferences[USE_CUSTOM_BG] = useCustomBg
        }
    }
}
