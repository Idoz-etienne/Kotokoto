package app.kotokoto.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.kotokoto.R
import app.kotokoto.core.Units

/**
 * L'unité d'un ingrédient, dans une liste fermée.
 * Le champ montre l'unité comme dans la recette (« kg »), la liste donne son nom (« Kilogramme (kg) »).
 */
@Composable
fun UnitField(
    unit: String,
    writesUnit: Boolean,
    suggestions: List<String>,
    suggested: Boolean,
    onChoose: (String) -> Unit,
    onOther: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = Kotokoto.colors
    val focus = LocalFocusManager.current
    var open by remember { mutableStateOf(false) }
    val shown = when {
        writesUnit -> stringResource(R.string.unit_other)
        unit == Units.NONE -> stringResource(R.string.unit_none)
        else -> unit
    }
    val description = stringResource(R.string.unit_value, shown)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            stringResource(R.string.unit),
            Modifier.clearAndSetSemantics {},
            color = colors.textSecondary,
            fontSize = 13.sp,
            lineHeight = 18.sp,
        )
        Box {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(FieldShape)
                    .background(colors.card)
                    .border(if (open) 2.dp else 1.dp, if (open) colors.text else colors.border, FieldShape)
                    .clickable(role = Role.DropdownList) {
                        // Le clavier se range pour laisser la place à la liste.
                        focus.clearFocus()
                        open = true
                    }
                    .semantics { contentDescription = description }
                    .heightIn(min = 48.dp)
                    .padding(start = 12.dp, end = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    shown,
                    Modifier
                        .weight(1f)
                        .clearAndSetSemantics {},
                    color = colors.text,
                    fontSize = 16.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Icon(painterResource(R.drawable.ic_down), null, Modifier.size(20.dp), tint = colors.textSecondary)
            }
            DropdownMenu(
                open,
                onDismissRequest = { open = false },
                Modifier
                    .width(280.dp)
                    .heightIn(max = 380.dp),
                shape = RoundedCornerShape(14.dp),
                containerColor = colors.card,
                border = BorderStroke(1.dp, colors.border),
            ) {
                UnitChoices(
                    selected = unit.takeUnless { writesUnit },
                    suggestions = suggestions,
                    onChoose = {
                        open = false
                        onChoose(it)
                    },
                    onOther = {
                        open = false
                        onOther()
                    },
                )
            }
        }
        if (suggested) FieldNote(stringResource(R.string.unit_suggested))
    }
}

/** [selected] vaut `null` quand la personne écrit sa propre unité. */
@Composable
private fun UnitChoices(selected: String?, suggestions: List<String>, onChoose: (String) -> Unit, onOther: () -> Unit) {
    if (suggestions.isNotEmpty()) {
        Caption(stringResource(R.string.unit_suggestions))
        suggestions.forEach { Choice(unitLabel(it), it == selected) { onChoose(it) } }
        HorizontalDivider(Modifier.padding(top = 6.dp), color = Kotokoto.colors.border)
    }
    Caption(stringResource(if (suggestions.isEmpty()) R.string.unit_all else R.string.unit_others))
    (Units.all - suggestions.toSet()).forEach { Choice(unitLabel(it), it == selected) { onChoose(it) } }
    Choice(AnnotatedString(stringResource(R.string.unit_other)), selected == null, onOther)
}

@Composable
private fun Caption(text: String) {
    Text(
        text,
        Modifier.padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 4.dp),
        color = Kotokoto.colors.textSecondary,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
    )
}

@Composable
private fun Choice(label: AnnotatedString, selected: Boolean, onClick: () -> Unit) {
    val colors = Kotokoto.colors
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (selected) colors.chip else colors.card)
            .selectable(selected, onClick = onClick)
            .heightIn(min = 44.dp)
            .padding(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            Modifier.weight(1f),
            color = colors.text,
            fontSize = 16.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
        if (selected) Icon(painterResource(R.drawable.ic_check), null, Modifier.size(18.dp), tint = colors.text)
    }
}

/** Une aide discrète sous un champ. */
@Composable
fun FieldNote(text: String) {
    Text(text, color = Kotokoto.colors.textSecondary, fontSize = 12.sp, lineHeight = 16.sp)
}

/** « Kilogramme (kg) », « Pincée », ou l'unité telle que la personne l'a écrite. */
@Composable
private fun unitLabel(unit: String): AnnotatedString {
    val (name, short) = when (unit) {
        "mg" -> R.string.unit_mg to true
        "g" -> R.string.unit_g to true
        "kg" -> R.string.unit_kg to true
        "ml" -> R.string.unit_ml to true
        "cl" -> R.string.unit_cl to true
        "dl" -> R.string.unit_dl to true
        "l" -> R.string.unit_l to true
        "c. à café" -> R.string.unit_teaspoon to true
        "c. à soupe" -> R.string.unit_tablespoon to true
        "pincée" -> R.string.unit_pinch to false
        "feuille" -> R.string.unit_leaf to false
        "botte" -> R.string.unit_bunch to false
        "gousse" -> R.string.unit_clove to false
        "tranche" -> R.string.unit_slice to false
        "sachet" -> R.string.unit_sachet to false
        Units.NONE -> R.string.unit_none to false
        else -> return AnnotatedString(unit)
    }
    val fullName = stringResource(name)
    val secondary = Kotokoto.colors.textSecondary
    return buildAnnotatedString {
        append(fullName)
        if (short) withStyle(SpanStyle(color = secondary, fontSize = 13.sp)) { append(" ($unit)") }
    }
}
