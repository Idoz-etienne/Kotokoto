package app.kotokoto

import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kotokoto.data.ThemeChoice
import app.kotokoto.ui.Kotokoto
import app.kotokoto.ui.KotokotoNavigation
import app.kotokoto.ui.KotokotoTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as KotokotoApp
        setContent {
            val choice by app.settings.theme.collectAsStateWithLifecycle()
            val dark = when (choice) {
                ThemeChoice.SYSTEM -> isSystemInDarkTheme()
                ThemeChoice.LIGHT -> false
                ThemeChoice.DARK -> true
            }
            KotokotoTheme(dark) {
                val background = Kotokoto.colors.background.toArgb()
                DisposableEffect(dark) {
                    // L'heure et les icônes du téléphone restent lisibles sur le thème choisi.
                    val bars = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark }
                    enableEdgeToEdge(bars, bars)
                    window.setBackgroundDrawable(ColorDrawable(background))
                    onDispose {}
                }
                KotokotoNavigation(app)
            }
        }
    }
}
