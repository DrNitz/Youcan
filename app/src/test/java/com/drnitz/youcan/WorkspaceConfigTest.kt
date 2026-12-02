package com.drnitz.youcan

import com.drnitz.youcan.domain.model.AppFeatureModule
import com.drnitz.youcan.domain.model.WorkspacePreset
import com.drnitz.youcan.domain.model.resolveWorkspaceState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkspaceConfigTest {

    @Test
    fun `default full preset starts at home with all modules enabled`() {
        val state = resolveWorkspaceState(
            presetId = WorkspacePreset.FULL.id,
            enabledIds = null,
            orderIds = emptyList()
        )
        assertEquals(WorkspacePreset.FULL, state.preset)
        assertEquals(AppFeatureModule.HOME, state.startModule)
        assertEquals(AppFeatureModule.entries.size, state.enabledModules.size)
        assertEquals(0, state.startTasksTab)
    }

    @Test
    fun `dragged first enabled module becomes launch module`() {
        val customOrder = listOf(
            AppFeatureModule.USAGE.id,
            AppFeatureModule.REMINDERS.id,
            AppFeatureModule.TIMER.id
        )
        val state = resolveWorkspaceState(
            presetId = WorkspacePreset.CUSTOM.id,
            enabledIds = setOf(
                AppFeatureModule.USAGE.id,
                AppFeatureModule.REMINDERS.id,
                AppFeatureModule.TIMER.id
            ),
            orderIds = customOrder
        )
        assertEquals(AppFeatureModule.USAGE, state.startModule)
        assertEquals(
            listOf(AppFeatureModule.USAGE, AppFeatureModule.REMINDERS, AppFeatureModule.TIMER),
            state.enabledModules
        )
    }

    @Test
    fun `disabled top item skips to first enabled item for start screen`() {
        val state = resolveWorkspaceState(
            presetId = WorkspacePreset.CUSTOM.id,
            enabledIds = setOf(AppFeatureModule.REMINDERS.id, AppFeatureModule.COUNTDOWNS.id),
            orderIds = listOf(
                AppFeatureModule.HOME.id,
                AppFeatureModule.TIMER.id,
                AppFeatureModule.REMINDERS.id,
                AppFeatureModule.COUNTDOWNS.id
            )
        )
        assertEquals(AppFeatureModule.REMINDERS, state.startModule)
        assertEquals(1, state.startTasksTab)
        assertFalse(state.isTasksEnabled)
        assertTrue(state.isRemindersEnabled)
    }

    @Test
    fun `reminders only preset isolates reminders tab`() {
        val preset = WorkspacePreset.REMINDERS_ONLY
        val state = resolveWorkspaceState(
            presetId = preset.id,
            enabledIds = preset.enabledModules().map { it.id }.toSet(),
            orderIds = preset.preferredOrder().map { it.id }
        )
        assertEquals(AppFeatureModule.REMINDERS, state.startModule)
        assertEquals(1, state.startTasksTab)
        assertEquals(listOf(AppFeatureModule.REMINDERS), state.enabledModules)
    }

    @Test
    fun `shield only preset keeps blocker first with usage`() {
        val preset = WorkspacePreset.SHIELD_ONLY
        val state = resolveWorkspaceState(
            presetId = preset.id,
            enabledIds = preset.enabledModules().map { it.id }.toSet(),
            orderIds = preset.preferredOrder().map { it.id }
        )
        assertEquals(AppFeatureModule.BLOCKER, state.startModule)
        assertEquals(listOf(AppFeatureModule.BLOCKER, AppFeatureModule.USAGE), state.enabledModules)
    }

    @Test
    fun `countdowns only preset keeps countdowns alone`() {
        val preset = WorkspacePreset.COUNTDOWNS_ONLY
        val state = resolveWorkspaceState(
            presetId = preset.id,
            enabledIds = preset.enabledModules().map { it.id }.toSet(),
            orderIds = preset.preferredOrder().map { it.id }
        )
        assertEquals(AppFeatureModule.COUNTDOWNS, state.startModule)
        assertEquals(listOf(AppFeatureModule.COUNTDOWNS), state.enabledModules)
    }

    @Test
    fun `disabling every module falls back gracefully with null start module`() {
        val state = resolveWorkspaceState(
            presetId = WorkspacePreset.CUSTOM.id,
            enabledIds = emptySet(),
            orderIds = emptyList()
        )
        assertNull(state.startModule)
        assertTrue(state.enabledModules.isEmpty())
    }
}
