package lradio.app.util

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

/** Android Automotive OS (the built-in car OS) - not a phone projected to Android Auto. */
fun Context.isAutomotiveOs(): Boolean =
    runCatching { packageManager?.hasSystemFeature(PackageManager.FEATURE_AUTOMOTIVE) == true }
        .getOrDefault(false)

/**
 * AAOS quality criterion PE-1: a media app is used through the car's media UI and must not provide
 * functionality through its own activities (except setup / settings / sign-in). Hiding the launcher
 * entry keeps the phone UI out of the car; on phones nothing changes (the alias stays enabled).
 */
fun Context.hideLauncherOnAutomotive() {
    if (!isAutomotiveOs()) return
    runCatching {
        val alias = ComponentName(packageName, "$packageName.LauncherAlias")
        if (packageManager.getComponentEnabledSetting(alias) != PackageManager.COMPONENT_ENABLED_STATE_DISABLED) {
            packageManager.setComponentEnabledSetting(
                alias,
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP
            )
        }
    }
}
