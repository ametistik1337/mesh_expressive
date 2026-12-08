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
        title = "МЭШ Колледж",
        subtitle = "Синяя",
        aliasClassName = "ru.mesh.expressive.MainActivityAliasCollege",
        iconRes = R.mipmap.ic_launcher_college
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
}
