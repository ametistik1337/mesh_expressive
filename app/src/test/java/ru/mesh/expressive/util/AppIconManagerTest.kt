package ru.mesh.expressive.util

import android.content.pm.PackageManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppIconManagerTest {

    @Test
    fun `hasAnyActiveLauncherAlias treats fresh DEFAULT state as active`() {
        val states = mapOf(
            AppIconOption.DEFAULT to PackageManager.COMPONENT_ENABLED_STATE_DEFAULT,
            AppIconOption.MONO to PackageManager.COMPONENT_ENABLED_STATE_DEFAULT,
            AppIconOption.MESH to PackageManager.COMPONENT_ENABLED_STATE_DEFAULT,
        )
        assertTrue(AppIconManager.hasAnyActiveLauncherAlias(states))
    }

    @Test
    fun `hasAnyActiveLauncherAlias detects disabled launcher when all aliases disabled`() {
        val states = AppIconOption.entries.associateWith {
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        }
        assertFalse(AppIconManager.hasAnyActiveLauncherAlias(states))
    }

    @Test
    fun `hasAnyActiveLauncherAlias recognizes MONO alias when enabled`() {
        val states = AppIconOption.entries.associateWith { option ->
            if (option == AppIconOption.MONO) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } else {
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            }
        }
        assertTrue(AppIconManager.hasAnyActiveLauncherAlias(states))
    }

    @Test
    fun `hasAnyActiveLauncherAlias recognizes new official MESH icons when enabled`() {
        val newIcons = listOf(
            AppIconOption.COLLEGE_OFFICIAL,
            AppIconOption.MESH_LIBRARY,
            AppIconOption.MY_SCHOOL
        )
        newIcons.forEach { target ->
            val states = AppIconOption.entries.associateWith { option ->
                if (option == target) {
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                } else {
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                }
            }
            assertTrue("Expected ${target.id} to be recognized as active", AppIconManager.hasAnyActiveLauncherAlias(states))
        }
    }

    @Test
    fun `all AppIconOption entries have unique ids, alias names, and icon resources`() {
        val entries = AppIconOption.entries
        assertEquals(entries.size, entries.map { it.id }.toSet().size)
        assertEquals(entries.size, entries.map { it.aliasClassName }.toSet().size)
        assertEquals(entries.size, entries.map { it.iconRes }.toSet().size)
    }
}
