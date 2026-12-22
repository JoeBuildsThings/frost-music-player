package com.joebuildsthings.frost.playback

import android.content.Context
import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaButtonReceiver
import com.joebuildsthings.frost.data.SessionStore

/**
 * Starts Frost when play is pressed on a headset after the app is gone. Android kills an app that
 * is started this way and then plays nothing, so without a saved queue the press is ignored.
 */
@OptIn(UnstableApi::class)
class ResumeReceiver : MediaButtonReceiver() {
    override fun shouldStartForegroundService(context: Context, intent: Intent): Boolean =
        !SessionStore(context).load()?.ids.isNullOrEmpty()
}
