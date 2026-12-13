package com.joebuildsthings.frost

import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.graphics.toArgb
import com.joebuildsthings.frost.appearance.ThemeId
import com.joebuildsthings.frost.playback.PlaybackPrefs
import com.joebuildsthings.frost.ui.FrostApp
import com.joebuildsthings.frost.ui.UpdateDialog
import com.joebuildsthings.frost.ui.theme.FrostTheme
import com.joebuildsthings.frost.ui.theme.paletteFor
import com.joebuildsthings.frost.update.UpdateViewModel

class MainActivity : ComponentActivity() {

    private val vm: FrostViewModel by viewModels()
    private val updates: UpdateViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences(PlaybackPrefs.FILE, MODE_PRIVATE)
        val themeAtStart = ThemeId.fromKey(prefs.getString(PlaybackPrefs.THEME, null))
            ?: if (prefs.getBoolean(PlaybackPrefs.DARK_MODE, false)) ThemeId.NIGHT else ThemeId.FROST
        window.setBackgroundDrawable(ColorDrawable(paletteFor(themeAtStart).bgTop.toArgb()))
        setContent {
            val theme = vm.theme
            val dark = theme.dark
            DisposableEffect(dark) {
                val scrim = Color.argb(0x66, 0x00, 0x00, 0x00)
                this@MainActivity.enableEdgeToEdge(
                    statusBarStyle = if (dark) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, scrim)
                    },
                    navigationBarStyle = if (dark) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, scrim)
                    }
                )
                onDispose { }
            }
            FrostTheme(theme) {
                FrostApp(vm)
                UpdateDialog(updates)
            }
        }
    }
}
