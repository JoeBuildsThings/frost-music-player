package com.joebuildsthings.frost.ui

import android.app.ActivityManager
import android.content.Context
import android.os.Build

/** Blur needs the graphics chip, which only takes it from Android 12 on. */
internal val canBlur: Boolean get() = Build.VERSION.SDK_INT >= 31

/** Memory tells old and cheap phones from newer ones well enough to pick a safe start. The setting overrules it. */
internal fun strongPhone(context: Context): Boolean {
    if (!canBlur) return false
    val manager = context.getSystemService(ActivityManager::class.java) ?: return false
    val info = ActivityManager.MemoryInfo().also(manager::getMemoryInfo)
    return !manager.isLowRamDevice && info.totalMem > 5_000_000_000L
}
