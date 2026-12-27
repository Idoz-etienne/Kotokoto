package app.kotokoto

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import app.kotokoto.ui.KotokotoNavigation
import app.kotokoto.ui.KotokotoTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            KotokotoTheme { KotokotoNavigation(application as KotokotoApp) }
        }
    }
}
