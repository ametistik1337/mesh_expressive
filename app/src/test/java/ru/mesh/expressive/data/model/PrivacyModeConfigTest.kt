package ru.mesh.expressive.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PrivacyModeConfigTest {

    @Test
    fun `disabled config masks nothing even if categories checked`() {
        val config = PrivacyModeConfig(
            isEnabled = false,
            hideName = true,
            hideSchool = true,
            hideLessons = true,
            hideHomework = true,
            hideMarks = true
        )

        PrivacyMaskCategory.entries.forEach { category ->
            assertFalse(config.isCategoryMasked(category))
        }
    }

    @Test
    fun `enabling empty config selects name and school defaults`() {
        val empty = PrivacyModeConfig(
            isEnabled = false,
            hideName = false,
            hideSchool = false,
            hideLessons = false,
            hideHomework = false,
            hideMarks = false
        )

        val enabled = empty.withEnabled(true)

        assertTrue(enabled.isEnabled)
        assertTrue(enabled.shouldHideName)
        assertTrue(enabled.shouldHideSchool)
        assertFalse(enabled.shouldHideLessons)
        assertFalse(enabled.shouldHideHomework)
        assertFalse(enabled.shouldHideMarks)
    }

    @Test
    fun `toggling category on auto enables privacy mode and off on last disables`() {
        val initial = PrivacyModeConfig(
            isEnabled = false,
            hideName = false,
            hideSchool = false
        )

        val withHw = initial.withCategory(PrivacyMaskCategory.HOMEWORK, true)
        assertTrue(withHw.isEnabled)
        assertTrue(withHw.shouldHideHomework)
        assertEquals(1, withHw.selectedCategoryCount)

        val cleared = withHw.withCategory(PrivacyMaskCategory.HOMEWORK, false)
        assertFalse(cleared.isEnabled)
        assertFalse(cleared.shouldHideHomework)
        assertEquals(0, cleared.selectedCategoryCount)
    }

    @Test
    fun `presets configure expected categories and activePresetOrNull tracks custom states`() {
        val all = PrivacyModeConfig().withPreset(PrivacyPreset.HIDE_ALL)
        assertEquals(PrivacyPreset.HIDE_ALL, all.activePresetOrNull)
        PrivacyMaskCategory.entries.forEach { assertTrue(all.isCategoryMasked(it)) }

        val study = all.withPreset(PrivacyPreset.STUDY_ONLY)
        assertEquals(PrivacyPreset.STUDY_ONLY, study.activePresetOrNull)
        assertFalse(study.shouldHideName)
        assertFalse(study.shouldHideSchool)
        assertTrue(study.shouldHideLessons)
        assertTrue(study.shouldHideHomework)
        assertTrue(study.shouldHideMarks)

        val profileOnly = study.withPreset(PrivacyPreset.PROFILE_ONLY)
        assertEquals(PrivacyPreset.PROFILE_ONLY, profileOnly.activePresetOrNull)
        assertTrue(profileOnly.shouldHideName)
        assertTrue(profileOnly.shouldHideSchool)
        assertFalse(profileOnly.shouldHideLessons)

        val custom = profileOnly.withCategory(PrivacyMaskCategory.MARKS, true)
        assertNull(custom.activePresetOrNull)
        assertTrue(custom.shouldHideName)
        assertTrue(custom.shouldHideSchool)
        assertTrue(custom.shouldHideMarks)
    }
}
