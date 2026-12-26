package ru.mesh.expressive.feature.wrapped

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import ru.mesh.expressive.ui.theme.MeshExpressiveTheme

/**
 * 3 варианта GLSL-шейдера дыма Monet в тёмной и светлой палитре для выбора перед билдом.
 */

@Preview(name = "Variant 1 Velvet Plume Dark", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun SmokeVariant1VelvetDarkPreview() {
    MeshExpressiveTheme(darkTheme = true, dynamicColor = false, accentId = "LAVENDER") {
        WrappedPagerExperience(
            data = YearWrappedDemoFactory.create(2026),
            onClose = {},
            initialPage = 0,
            skipRevealLockForPreview = true,
            smokeVariant = WrappedSmokeVariant.VELVET_PLUME
        )
    }
}

@Preview(name = "Variant 1 Velvet Plume Light", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun SmokeVariant1VelvetLightPreview() {
    MeshExpressiveTheme(darkTheme = false, dynamicColor = false, accentId = "LAVENDER") {
        WrappedPagerExperience(
            data = YearWrappedDemoFactory.create(2026),
            onClose = {},
            initialPage = 9,
            skipRevealLockForPreview = true,
            smokeVariant = WrappedSmokeVariant.VELVET_PLUME
        )
    }
}

@Preview(name = "Variant 2 Aurora Veil Dark", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun SmokeVariant2AuroraDarkPreview() {
    MeshExpressiveTheme(darkTheme = true, dynamicColor = false, accentId = "LAVENDER") {
        WrappedPagerExperience(
            data = YearWrappedDemoFactory.create(2026),
            onClose = {},
            initialPage = 0,
            skipRevealLockForPreview = true,
            smokeVariant = WrappedSmokeVariant.AURORA_VEIL
        )
    }
}

@Preview(name = "Variant 2 Aurora Veil Light", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun SmokeVariant2AuroraLightPreview() {
    MeshExpressiveTheme(darkTheme = false, dynamicColor = false, accentId = "LAVENDER") {
        WrappedPagerExperience(
            data = YearWrappedDemoFactory.create(2026),
            onClose = {},
            initialPage = 9,
            skipRevealLockForPreview = true,
            smokeVariant = WrappedSmokeVariant.AURORA_VEIL
        )
    }
}

@Preview(name = "Variant 3 Vortex Mist Dark", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun SmokeVariant3VortexDarkPreview() {
    MeshExpressiveTheme(darkTheme = true, dynamicColor = false, accentId = "LAVENDER") {
        WrappedPagerExperience(
            data = YearWrappedDemoFactory.create(2026),
            onClose = {},
            initialPage = 0,
            skipRevealLockForPreview = true,
            smokeVariant = WrappedSmokeVariant.VORTEX_MIST
        )
    }
}

@Preview(name = "Slide 10 Monthly Full Names Dark", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun Slide10MonthlyFullNamesDarkPreview() {
    MeshExpressiveTheme(darkTheme = true, dynamicColor = false, accentId = "LAVENDER") {
        WrappedPagerExperience(
            data = YearWrappedDemoFactory.create(2026),
            onClose = {},
            initialPage = 9,
            skipRevealLockForPreview = true,
            smokeVariant = WrappedSmokeVariant.VORTEX_MIST
        )
    }
}

@Preview(name = "Slide 11 Halves Full Names Dark", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun Slide11HalvesFullNamesDarkPreview() {
    MeshExpressiveTheme(darkTheme = true, dynamicColor = false, accentId = "LAVENDER") {
        WrappedPagerExperience(
            data = YearWrappedDemoFactory.create(2026),
            onClose = {},
            initialPage = 10,
            skipRevealLockForPreview = true,
            smokeVariant = WrappedSmokeVariant.VORTEX_MIST
        )
    }
}

@Preview(name = "Slide 12 Clickable Streak Dark", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun Slide12ClickableStreakDarkPreview() {
    MeshExpressiveTheme(darkTheme = true, dynamicColor = false, accentId = "LAVENDER") {
        WrappedPagerExperience(
            data = YearWrappedDemoFactory.create(2026),
            onClose = {},
            initialPage = 11,
            skipRevealLockForPreview = true,
            smokeVariant = WrappedSmokeVariant.VORTEX_MIST
        )
    }
}

@Preview(name = "Slide 14 School Time Dark", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun Slide14SchoolTimeDarkPreview() {
    MeshExpressiveTheme(darkTheme = true, dynamicColor = false, accentId = "LAVENDER") {
        WrappedPagerExperience(
            data = YearWrappedDemoFactory.create(2026),
            onClose = {},
            initialPage = 13,
            skipRevealLockForPreview = true,
            smokeVariant = WrappedSmokeVariant.VORTEX_MIST
        )
    }
}

@Preview(name = "Variant 3 Vortex Mist Light", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun SmokeVariant3VortexLightPreview() {
    MeshExpressiveTheme(darkTheme = false, dynamicColor = false, accentId = "LAVENDER") {
        WrappedPagerExperience(
            data = YearWrappedDemoFactory.create(2026),
            onClose = {},
            initialPage = 9,
            skipRevealLockForPreview = true,
            smokeVariant = WrappedSmokeVariant.VORTEX_MIST
        )
    }
}
