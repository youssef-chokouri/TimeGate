package com.timegate.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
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

private const val THIRD_PKG = "com.test.third"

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
        assertEquals(emptyList(), settings.groups)
        assertEquals(emptyList(), settings.groupLimits())
    }

    @Test
    fun `C8 pauseApps and named groups round-trip in order through update and can be cleared`() = runBlocking {
        val store = SettingsStore(PreferenceDataStoreFactory.create(produceFile = { preferencesFile() }))
        val groups = listOf(
            AppGroup("Social, chat\tand news", setOf(PKG, OTHER_PKG), mins(90)),
            AppGroup("Games", setOf(THIRD_PKG)),
            AppGroup("", emptySet(), mins(10))
        )
        store.update { it.copy(pauseApps = setOf(PKG), groups = groups) }
        val saved = store.settings.first()
        assertEquals(setOf(PKG), saved.pauseApps)
        assertEquals(listOf(groups[0].copy(name = "Social, chat and news"), groups[1], groups[2]), saved.groups)
        // Only groups with apps and a limit block anything.
        assertEquals(listOf(GroupLimit(setOf(PKG, OTHER_PKG), mins(90))), saved.groupLimits())

        store.update { it.copy(pauseApps = emptySet(), groups = emptyList()) }
        val cleared = store.settings.first()
        assertEquals(emptySet(), cleared.pauseApps)
        assertEquals(emptyList(), cleared.groups)
    }

    @Test
    fun `C8 the single group of older versions is read as one unnamed group and kept after the next write`() =
        runBlocking {
            val dataStore = PreferenceDataStoreFactory.create(produceFile = { preferencesFile() })
            dataStore.edit {
                it[stringSetPreferencesKey("group_apps")] = setOf(PKG, OTHER_PKG)
                it[longPreferencesKey("group_minutes")] = 60
            }
            val store = SettingsStore(dataStore)
            val expected = listOf(AppGroup("", setOf(PKG, OTHER_PKG), mins(60)))
            assertEquals(expected, store.settings.first().groups)

            store.update { it.copy(weeklyReport = false) }
            assertEquals(expected, store.settings.first().groups)
        }
}
