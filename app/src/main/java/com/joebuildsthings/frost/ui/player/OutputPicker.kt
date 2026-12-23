package com.joebuildsthings.frost.ui.player

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.ResolveInfo
import android.media.MediaRouter2
import android.os.Build
import android.provider.Settings
import androidx.annotation.RequiresApi

/**
 * Opens Android's own list of speakers and headphones for this app, or the Bluetooth settings on
 * phones without one. The ways in before Android 14 are the ones androidx.mediarouter uses, copied
 * because the library would add far more to the app than this. False when nothing could be opened.
 */
internal fun openOutputPicker(context: Context): Boolean =
    systemPicker(context) || start(context, Intent(Settings.ACTION_BLUETOOTH_SETTINGS))

private fun systemPicker(context: Context): Boolean = when {
    Build.VERSION.SDK_INT >= 34 -> runCatching { Api34.show(context) }.getOrDefault(false)
    Build.VERSION.SDK_INT >= 31 -> dialog(context) || panel(context)
    Build.VERSION.SDK_INT == 30 -> panel(context)
    else -> false
}

private fun dialog(context: Context): Boolean {
    val intent = Intent("com.android.systemui.action.LAUNCH_MEDIA_OUTPUT_DIALOG")
        .setPackage("com.android.systemui")
        .putExtra("package_name", context.packageName)
    if (context.packageManager.queryBroadcastReceivers(intent, 0).none(::fromSystem)) return false
    return runCatching { context.sendBroadcast(intent) }.isSuccess
}

private fun panel(context: Context): Boolean {
    val intent = Intent("com.android.settings.panel.action.MEDIA_OUTPUT")
        .putExtra("com.android.settings.panel.extra.PACKAGE_NAME", context.packageName)
    // Pinned to the system's own screen, so no other app can answer in its place.
    val owner = context.packageManager.queryIntentActivities(intent, 0).firstOrNull(::fromSystem) ?: return false
    return start(context, intent.setPackage(owner.activityInfo.packageName))
}

private fun fromSystem(found: ResolveInfo): Boolean {
    val flags = found.activityInfo?.applicationInfo?.flags ?: return false
    return flags and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
}

private fun start(context: Context, intent: Intent): Boolean =
    runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess

@RequiresApi(34)
private object Api34 {
    fun show(context: Context): Boolean = MediaRouter2.getInstance(context).showSystemOutputSwitcher()
}
