package com.timegate.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import java.io.File
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.io.TempDir

class SettingsStoreTest {
    @TempDir
    lateinit var dir: Path

    private fun preferencesFile(): File = dir.resolve("settings.preferences_pb").toFile()

    @Test
    fun `onboardingDone is false by default`() = runBlocking {
        val store = SettingsStore(PreferenceDataStoreFactory.create(produceFile = { preferencesFile() }))
        assertFalse(store.onboardingDone.first())
    }

    @Test
    fun `onboardingDone is true after setOnboardingDone`() = runBlocking {
        val store = SettingsStore(PreferenceDataStoreFactory.create(produceFile = { preferencesFile() }))
        store.setOnboardingDone()
        assertTrue(store.onboardingDone.first())
    }

    @Test
    fun `onboardingDone stays true when read through a second SettingsStore over the same DataStore`() = runBlocking {
        val dataStore = PreferenceDataStoreFactory.create(produceFile = { preferencesFile() })
        SettingsStore(dataStore).setOnboardingDone()
        assertTrue(SettingsStore(dataStore).onboardingDone.first())
    }

    @Test
    fun `homeZone is null by default`() = runBlocking {
        val store = SettingsStore(PreferenceDataStoreFactory.create(produceFile = { preferencesFile() }))
        assertNull(store.settings.first().homeZone)
    }

    @Test
    fun `homeZone round-trips through update and can be cleared`() = runBlocking {
        val store = SettingsStore(PreferenceDataStoreFactory.create(produceFile = { preferencesFile() }))
        store.update { it.copy(homeZone = "Europe/Paris") }
        assertEquals("Europe/Paris", store.settings.first().homeZone)

        store.update { it.copy(homeZone = null) }
        assertNull(store.settings.first().homeZone)
    }
}
