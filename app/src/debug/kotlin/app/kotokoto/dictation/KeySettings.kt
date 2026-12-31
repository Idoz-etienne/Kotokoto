package app.kotokoto.dictation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kotokoto.R
import app.kotokoto.ui.BottomBar
import app.kotokoto.ui.Card
import app.kotokoto.ui.DangerButton
import app.kotokoto.ui.Kotokoto
import app.kotokoto.ui.LabeledField
import app.kotokoto.ui.Pastel
import app.kotokoto.ui.Popup
import app.kotokoto.ui.PrimaryButton
import app.kotokoto.ui.ScreenFrame
import app.kotokoto.ui.ScreenHeader
import app.kotokoto.ui.SecondaryButton
import app.kotokoto.ui.SectionTitle
import app.kotokoto.ui.TextLink

/** La clé Gemini, dans les réglages : la saisir, la changer, la supprimer. */
@Composable
fun KeySettings(dictations: Dictations, onTutorial: () -> Unit) {
    val ending by dictations.keyEnding.collectAsStateWithLifecycle()
    // Gardé pendant le tuto : « Coller ma clé » ramène au champ.
    var changing by rememberSaveable { mutableStateOf(false) }
    var unchecked by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionTitle(stringResource(R.string.dictation))
        val saved = ending
        if (saved == null || changing) {
            Card {
                KeyForm(dictations, saved, onTutorial, onCancel = { changing = false }, onDelete = { deleting = true }) { checked ->
                    changing = false
                    unchecked = !checked
                }
            }
            if (saved == null) Note(stringResource(R.string.key_stays))
        } else {
            Card { KeyLine(stringResource(R.string.key_saved, saved), stringResource(R.string.key_change)) { changing = true } }
            if (unchecked) Note(stringResource(R.string.key_unchecked))
            Note(stringResource(R.string.key_privacy))
        }
    }

    if (deleting) {
        Popup(stringResource(R.string.key_delete_title), stringResource(R.string.key_delete_text), { deleting = false }) {
            SecondaryButton(stringResource(R.string.key_keep), { deleting = false })
            DangerButton(stringResource(R.string.key_delete_confirm)) {
                deleting = false
                changing = false
                unchecked = false
                dictations.deleteKey()
            }
        }
    }
}

/** [current] est la fin de la clé à remplacer, `null` s'il n'y en a pas encore. */
@Composable
private fun KeyForm(
    dictations: Dictations,
    current: String?,
    onTutorial: () -> Unit,
    onCancel: () -> Unit,
    onDelete: () -> Unit,
    onSaved: (checked: Boolean) -> Unit,
) {
    // Jamais gardée au-delà de l'écran : ni dans l'état de l'app, ni dans les journaux.
    var typed by remember { mutableStateOf("") }
    var problem by remember { mutableStateOf<Int?>(null) }
    var checking by remember { mutableStateOf(false) }

    fun save() {
        if (checking) return
        checking = true
        dictations.saveKey(typed) { result ->
            checking = false
            when (result) {
                KeyResult.INCOMPLETE -> problem = R.string.key_incomplete
                KeyResult.REFUSED -> problem = R.string.key_refused
                KeyResult.SAVED -> onSaved(true)
                KeyResult.SAVED_UNCHECKED -> onSaved(false)
            }
        }
    }

    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Note(if (current == null) stringResource(R.string.key_why) else stringResource(R.string.key_replace, current))
        LabeledField(
            stringResource(if (current == null) R.string.key else R.string.key_new),
            typed,
            {
                typed = it
                problem = null
            },
            placeholder = stringResource(R.string.key_hint),
            error = problem?.let { stringResource(it) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { save() }),
            visualTransformation = PasswordVisualTransformation(),
        )
        PrimaryButton(stringResource(if (checking) R.string.key_checking else R.string.key_save), ::save)
        if (current != null) SecondaryButton(stringResource(R.string.undo), onCancel)
        TutorialLink(onTutorial)
        if (current != null) DangerButton(stringResource(R.string.key_delete), onDelete)
    }
}

/** « Clé Gemini », son état et ce qu'on peut en faire. */
@Composable
fun KeyLine(status: String, action: String, onAction: () -> Unit) {
    val colors = Kotokoto.colors
    Row(
        Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(stringResource(R.string.key), color = colors.text, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold)
            Text(status, color = colors.textSecondary, fontSize = 13.sp, lineHeight = 18.sp)
        }
        TextLink(action, onAction)
    }
}

@Composable
private fun TutorialLink(onClick: () -> Unit) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        TextLink(stringResource(R.string.key_tutorial_link), onClick, underline = true)
    }
}

@Composable
private fun Note(text: String) {
    Text(text, color = Kotokoto.colors.textSecondary, fontSize = 14.sp, lineHeight = 20.sp)
}

@Composable
fun KeyTutorialScreen(onBack: () -> Unit) {
    val colors = Kotokoto.colors
    val browser = LocalUriHandler.current
    val address = stringResource(R.string.key_address)
    var noBrowser by remember { mutableStateOf(false) }
    ScreenFrame {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            ScreenHeader(stringResource(R.string.key_tutorial), onBack)
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                Text(stringResource(R.string.key_tutorial_intro), color = colors.textSecondary, fontSize = 16.sp, lineHeight = 24.sp)
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    stringArrayResource(R.array.key_tutorial_steps).forEachIndexed { index, text -> TutorialStep(index + 1, text) }
                }
                Card {
                    Text(
                        buildAnnotatedString {
                            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(stringResource(R.string.key_secret)) }
                            append(" ")
                            append(stringResource(R.string.key_secret_text))
                        },
                        Modifier.padding(16.dp),
                        color = colors.text,
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                    )
                }
                if (noBrowser) Note(stringResource(R.string.key_no_browser, address))
            }
        }
        BottomBar {
            PrimaryButton(stringResource(R.string.key_open_studio), {
                noBrowser = runCatching { browser.openUri(address) }.isFailure
            })
            SecondaryButton(stringResource(R.string.key_paste), onBack)
        }
    }
}

@Composable
private fun TutorialStep(number: Int, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(
            Modifier
                .size(26.dp)
                .background(Pastel.Peach, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text("$number", color = Pastel.Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        }
        Text(text, Modifier.weight(1f), color = Kotokoto.colors.text, fontSize = 16.sp, lineHeight = 24.sp)
    }
}
