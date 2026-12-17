package ru.mesh.expressive.util

import android.content.pm.PackageManager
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
        val states = mapOf(
            AppIconOption.DEFAULT to PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            AppIconOption.MONO to PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            AppIconOption.MESH to PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            AppIconOption.COLLEGE to PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            AppIconOption.AUTIST1337 to PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
        )
        assertTrue(AppIconManager.hasAnyActiveLauncherAlias(states))
    }
}
