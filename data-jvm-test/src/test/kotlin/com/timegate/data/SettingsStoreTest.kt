package com.timegate.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.timegate.engine.model.GroupLimit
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

    @Test
    fun `focusUntil and focusFrom round-trip through update and can be cleared`() = runBlocking {
        val store = SettingsStore(PreferenceDataStoreFactory.create(produceFile = { preferencesFile() }))
        val from = java.time.Instant.ofEpochMilli(1_000_000)
        val until = from.plusSeconds(1500)
        store.update { it.copy(focusFrom = from, focusUntil = until) }
        assertEquals(from, store.settings.first().focusFrom)
        assertEquals(until, store.settings.first().focusUntil)

        store.update { it.copy(focusFrom = null, focusUntil = null) }
        assertNull(store.settings.first().focusFrom)
        assertNull(store.settings.first().focusUntil)
    }

    @Test
    fun `pauseApps, groupApps and groupLimit are empty or null by default, and group is null`() = runBlocking {
        val store = SettingsStore(PreferenceDataStoreFactory.create(produceFile = { preferencesFile() }))
        val settings = store.settings.first()
        assertEquals(emptySet(), settings.pauseApps)
        assertEquals(emptySet(), settings.groupApps)
        assertNull(settings.groupLimit)
        assertNull(settings.group())
    }

    @Test
    fun `C8 pauseApps, groupApps and groupLimit round-trip through update and can be cleared`() = runBlocking {
        val store = SettingsStore(PreferenceDataStoreFactory.create(produceFile = { preferencesFile() }))
        store.update { it.copy(pauseApps = setOf(PKG), groupApps = setOf(PKG, OTHER_PKG), groupLimit = mins(90)) }
        val saved = store.settings.first()
        assertEquals(setOf(PKG), saved.pauseApps)
        assertEquals(setOf(PKG, OTHER_PKG), saved.groupApps)
        assertEquals(mins(90), saved.groupLimit)
        assertEquals(GroupLimit(setOf(PKG, OTHER_PKG), mins(90)), saved.group())

        store.update { it.copy(pauseApps = emptySet(), groupApps = emptySet(), groupLimit = null) }
        val cleared = store.settings.first()
        assertEquals(emptySet(), cleared.pauseApps)
        assertEquals(emptySet(), cleared.groupApps)
        assertNull(cleared.groupLimit)
        assertNull(cleared.group())
    }
}
