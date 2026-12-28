package ru.mesh.expressive.util

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import ru.mesh.expressive.R

enum class AppIconOption(
    val id: String,
    val title: String,
    val subtitle: String,
    val aliasClassName: String,
    val iconRes: Int
) {
    DEFAULT(
        id = "DEFAULT",
        title = "Expressive",
        subtitle = "По умолчанию",
        aliasClassName = "ru.mesh.expressive.MainActivityAliasDefault",
        iconRes = R.mipmap.ic_launcher
    ),
    MONO(
        id = "MONO",
        title = "Чёрно-белая",
        subtitle = "Минимализм",
        aliasClassName = "ru.mesh.expressive.MainActivityAliasMono",
        iconRes = R.mipmap.ic_launcher_mono
    ),
    MESH(
        id = "MESH",
        title = "Обычный МЭШ",
        subtitle = "Классическая",
        aliasClassName = "ru.mesh.expressive.MainActivityAliasMesh",
        iconRes = R.mipmap.ic_launcher_mesh
    ),
    COLLEGE(
        id = "COLLEGE",
        title = "Журнал МЭШ",
        subtitle = "Тёмно-синяя",
        aliasClassName = "ru.mesh.expressive.MainActivityAliasCollege",
        iconRes = R.mipmap.ic_launcher_college
    ),
    COLLEGE_OFFICIAL(
        id = "COLLEGE_OFFICIAL",
        title = "Колледж МЭШ",
        subtitle = "Голубая",
        aliasClassName = "ru.mesh.expressive.MainActivityAliasCollegeOfficial",
        iconRes = R.mipmap.ic_launcher_college_official
    ),
    MESH_LIBRARY(
        id = "MESH_LIBRARY",
        title = "Библиотека МЭШ",
        subtitle = "Тёмно-оранжевая",
        aliasClassName = "ru.mesh.expressive.MainActivityAliasMeshLibrary",
        iconRes = R.mipmap.ic_launcher_mesh_library
    ),
    MY_SCHOOL(
        id = "MY_SCHOOL",
        title = "Моя школа",
        subtitle = "ФГИС Дневник",
        aliasClassName = "ru.mesh.expressive.MainActivityAliasMySchool",
        iconRes = R.mipmap.ic_launcher_my_school
    ),
    AUTIST1337(
        id = "AUTIST1337",
        title = "autist1337",
        subtitle = "Особая",
        aliasClassName = "ru.mesh.expressive.MainActivityAliasAutist1337",
        iconRes = R.mipmap.ic_launcher_autist1337
    )
}

object AppIconManager {

    fun getActiveIcon(context: Context): AppIconOption {
        val pm = context.packageManager
        val pkg = context.packageName
        for (option in AppIconOption.entries) {
            val state = pm.getComponentEnabledSetting(ComponentName(pkg, option.aliasClassName))
            if (state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED) {
                return option
            }
        }
        return AppIconOption.DEFAULT
    }

    fun setAppIcon(context: Context, target: AppIconOption): Boolean {
        val current = getActiveIcon(context)
        if (current == target) return false

        val pm = context.packageManager
        val pkg = context.packageName

        // Enable target alias first so launcher always sees at least one active LAUNCHER entry
        pm.setComponentEnabledSetting(
            ComponentName(pkg, target.aliasClassName),
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            PackageManager.DONT_KILL_APP
        )

        for (option in AppIconOption.entries) {
            if (option != target) {
                pm.setComponentEnabledSetting(
                    ComponentName(pkg, option.aliasClassName),
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP
                )
            }
        }
        return true
    }

    internal fun isOptionStateActive(option: AppIconOption, state: Int): Boolean =
        when (state) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
            PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> option == AppIconOption.DEFAULT
            else -> false
        }

    internal fun hasAnyActiveLauncherAlias(states: Map<AppIconOption, Int>): Boolean =
        AppIconOption.entries.any { option ->
            isOptionStateActive(option, states[option] ?: PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)
        }

    /**
     * Гарантирует, что хотя бы один LAUNCHER activity-alias активен.
     * Если все алиасы оказались отключены (например, после обновления APK,
     * где ранее выбранный alias отсутствовал), включает иконку по умолчанию.
     */
    fun ensureValidLauncherIcon(context: Context): Boolean {
        val pm = context.packageManager
        val pkg = context.packageName
        val states = AppIconOption.entries.associateWith { option ->
            pm.getComponentEnabledSetting(ComponentName(pkg, option.aliasClassName))
        }
        if (hasAnyActiveLauncherAlias(states)) return false

        pm.setComponentEnabledSetting(
            ComponentName(pkg, AppIconOption.DEFAULT.aliasClassName),
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            PackageManager.DONT_KILL_APP
        )
        return true
    }
}
