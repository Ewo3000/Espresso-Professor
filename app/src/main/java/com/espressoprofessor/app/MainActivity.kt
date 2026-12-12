package com.espressoprofessor.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.espressoprofessor.app.data.local.entity.ThemeMode
import com.espressoprofessor.app.data.preferences.AppSettings
import com.espressoprofessor.app.ui.navigation.EspressoNavGraph
import com.espressoprofessor.app.ui.theme.EspressoProfessorTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        val container = (application as EspressoProfessorApp).container

        setContent {
            val settings by container.settingsDataStore.settings.collectAsStateWithLifecycle(
                initialValue = AppSettings()
            )
            val systemDark = isSystemInDarkTheme()
            val useDarkBars = when (settings.themeMode) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> systemDark
            }

            LaunchedEffect(useDarkBars) {
                val style = if (useDarkBars) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(
                    statusBarStyle = style,
                    navigationBarStyle = style
                )
            }

            EspressoProfessorTheme(themeMode = settings.themeMode) {
                EspressoNavGraph(container = container)
            }
        }
    }
}
