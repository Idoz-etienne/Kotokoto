package app.kotokoto.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.kotokoto.R
import app.kotokoto.data.ThemeChoice

/** [more] ajoute les réglages des fonctions qui n'existent que dans l'app de test. */
@Composable
fun SettingsScreen(
    theme: ThemeChoice,
    onTheme: (ThemeChoice) -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit,
    onBack: () -> Unit,
    more: @Composable () -> Unit = {},
) {
    ScreenFrame {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            ScreenHeader(stringResource(R.string.settings), onBack)
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionTitle(stringResource(R.string.theme))
                    Card {
                        Column(
                            Modifier
                                .padding(vertical = 4.dp)
                                .selectableGroup(),
                        ) {
                            ThemeChoice.entries.forEach { ThemeRow(it, it == theme) { onTheme(it) } }
                        }
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionTitle(stringResource(R.string.notebook))
                    Card {
                        Column(Modifier.padding(vertical = 4.dp)) {
                            ActionRow(R.drawable.ic_export, stringResource(R.string.export_notebook), onExport)
                            ActionRow(R.drawable.ic_import, stringResource(R.string.import_recipes), onImport)
                        }
                    }
                }
                more()
            }
        }
    }
}

@Composable
private fun ActionRow(@DrawableRes icon: Int, text: String, onClick: () -> Unit) {
    val colors = Kotokoto.colors
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(icon), null, Modifier.size(20.dp), tint = colors.textSecondary)
        Text(text, color = colors.text, fontSize = 16.sp)
    }
}

@Composable
private fun ThemeRow(choice: ThemeChoice, selected: Boolean, onClick: () -> Unit) {
    val colors = Kotokoto.colors
    val label = when (choice) {
        ThemeChoice.SYSTEM -> R.string.theme_system
        ThemeChoice.LIGHT -> R.string.theme_light
        ThemeChoice.DARK -> R.string.theme_dark
    }
    Row(
        Modifier
            .fillMaxWidth()
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(label), Modifier.weight(1f), color = colors.text, fontSize = 16.sp)
        RadioButton(selected, null, colors = RadioButtonDefaults.colors(colors.text, colors.textSecondary))
    }
}
