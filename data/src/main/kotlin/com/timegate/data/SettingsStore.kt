package com.timegate.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** App settings. Permission state is never stored: it is read from the system each time. */
class SettingsStore(private val preferences: DataStore<Preferences>) {
    val onboardingDone: Flow<Boolean> get() = preferences.data.map { it[ONBOARDING_DONE] == true }

    suspend fun setOnboardingDone() {
        preferences.edit { it[ONBOARDING_DONE] = true }
    }

    private companion object {
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
    }
}
