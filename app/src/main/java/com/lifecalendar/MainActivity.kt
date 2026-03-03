package com.lifecalendar

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import android.content.ComponentName
import android.content.Intent
import android.app.WallpaperManager
import com.lifecalendar.ui.theme.LifeCalendarTheme

class MainActivity : ComponentActivity() {
    private lateinit var settingsManager: SettingsManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        settingsManager = SettingsManager(this)

        setContent {
            LifeCalendarTheme {
                ConfigScreen(settingsManager = settingsManager) {
                    // Launch Live Wallpaper Picker
                    val intent = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).apply {
                        putExtra(
                            WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                            ComponentName(this@MainActivity, LifeCalendarWallpaperService::class.java)
                        )
                    }
                    startActivity(intent)
                }
            }
        }
    }
}
