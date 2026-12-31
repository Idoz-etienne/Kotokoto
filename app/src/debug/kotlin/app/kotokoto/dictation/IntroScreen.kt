package app.kotokoto.dictation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.kotokoto.R
import app.kotokoto.ui.BottomBar
import app.kotokoto.ui.Kotokoto
import app.kotokoto.ui.PrimaryButton
import app.kotokoto.ui.ScreenFrame
import app.kotokoto.ui.ScreenHeader

/** Montré une seule fois, avant la toute première dictée : ce qui part chez Google, et ce qui reste ici. */
@Composable
fun IntroScreen(onBack: () -> Unit, onContinue: () -> Unit) {
    ScreenFrame {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            ScreenHeader(stringResource(R.string.intro_title), onBack)
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
                Text(stringResource(R.string.intro_text), color = Kotokoto.colors.textSecondary, fontSize = 16.sp, lineHeight = 23.sp)
                Point(R.drawable.ic_export, R.string.intro_voice, R.string.intro_voice_text)
                Point(R.drawable.ic_lock, R.string.intro_notebook, R.string.intro_notebook_text)
                Point(R.drawable.ic_check, R.string.intro_control, R.string.intro_control_text)
            }
        }
        BottomBar { PrimaryButton(stringResource(R.string.intro_continue), onContinue) }
    }
}

@Composable
private fun Point(icon: Int, title: Int, text: Int) {
    val colors = Kotokoto.colors
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        RoundIcon(icon)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(stringResource(title), color = colors.text, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold)
            Text(stringResource(text), color = colors.textSecondary, fontSize = 14.sp, lineHeight = 20.sp)
        }
    }
}
