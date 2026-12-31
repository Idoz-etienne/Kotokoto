package app.kotokoto.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeChoice { SYSTEM, LIGHT, DARK }

/** Les réglages de l'app, lus dès l'ouverture : le bon thème s'affiche tout de suite. */
class Settings(context: Context) {

    private val preferences = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    private val _theme = MutableStateFlow(
        ThemeChoice.entries.firstOrNull { it.name == preferences.getString(THEME, null) } ?: ThemeChoice.SYSTEM,
    )
    val theme: StateFlow<ThemeChoice> = _theme.asStateFlow()

    fun setTheme(choice: ThemeChoice) {
        preferences.edit { putString(THEME, choice.name) }
        _theme.value = choice
    }

    /** L'écran « Avant de dicter » a été lu : il ne revient plus. */
    var dictationExplained: Boolean
        get() = preferences.getBoolean(DICTATION_EXPLAINED, false)
        set(value) = preferences.edit { putBoolean(DICTATION_EXPLAINED, value) }

    private companion object {
        const val THEME = "theme"
        const val DICTATION_EXPLAINED = "dictation_explained"
    }
}
