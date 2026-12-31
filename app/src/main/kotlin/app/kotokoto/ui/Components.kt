package app.kotokoto.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.kotokoto.R
import app.kotokoto.core.Category

val CardShape = RoundedCornerShape(16.dp)
val FieldShape = RoundedCornerShape(12.dp)
private val ButtonShape = RoundedCornerShape(14.dp)

/** Le fond commun à tous les écrans, à l'abri des barres du téléphone et du clavier. Toucher à côté d'un champ ferme le clavier, puis appelle [onTapAside]. */
@Composable
fun ScreenFrame(onTapAside: () -> Unit = {}, content: @Composable ColumnScope.() -> Unit) {
    val focus = LocalFocusManager.current
    val tapAside by rememberUpdatedState(onTapAside)
    Column(
        Modifier
            .fillMaxSize()
            .pointerInput(focus) {
                detectTapGestures {
                    focus.clearFocus()
                    tapAside()
                }
            }
            .background(Kotokoto.colors.background)
            .safeDrawingPadding(),
        content = content,
    )
}

/** « ‹ Retour », l'action de l'écran à droite, puis le titre : toujours à la même hauteur. */
@Composable
fun ScreenHeader(title: String, onBack: () -> Unit, action: String? = null, onAction: () -> Unit = {}) {
    val colors = Kotokoto.colors
    Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 4.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                Modifier
                    .offset(x = (-6).dp)
                    .clip(FieldShape)
                    .clickable(role = Role.Button, onClick = onBack)
                    .heightIn(min = 48.dp)
                    .padding(end = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(painterResource(R.drawable.ic_back), null, Modifier.size(20.dp), tint = colors.text)
                Text(stringResource(R.string.back), color = colors.text, fontSize = 16.sp)
            }
            if (action != null) TextLink(action, onAction)
        }
        Text(
            title,
            Modifier
                .padding(top = 4.dp)
                .semantics { heading() },
            color = colors.text,
            fontSize = 28.sp,
            lineHeight = 34.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
fun TextLink(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = Kotokoto.colors.text,
    @DrawableRes icon: Int? = null,
    underline: Boolean = false,
) {
    Row(
        modifier
            .clip(FieldShape)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(painterResource(icon), null, Modifier.size(20.dp), tint = color)
        Text(
            text,
            color = color,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            textDecoration = if (underline) TextDecoration.Underline else null,
        )
    }
}

@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, @DrawableRes icon: Int? = null) {
    val colors = Kotokoto.colors
    WideButton(text, onClick, colors.button, colors.onButton, null, icon, 52.dp)
}

@Composable
fun SecondaryButton(text: String, onClick: () -> Unit, @DrawableRes icon: Int? = null) {
    val colors = Kotokoto.colors
    WideButton(text, onClick, Color.Transparent, colors.text, BorderStroke(1.dp, colors.border), icon, 48.dp)
}

/** Grisé, mais toujours touchable : [onClick] explique pourquoi l'action n'est pas possible. */
@Composable
fun UnavailableButton(text: String, state: String, onClick: () -> Unit, @DrawableRes icon: Int? = null) {
    val colors = Kotokoto.colors
    WideButton(text, onClick, colors.chip, colors.textSecondary, null, icon, 52.dp, Modifier.semantics { stateDescription = state })
}

@Composable
fun DangerButton(text: String, onClick: () -> Unit) {
    WideButton(text, onClick, Color.Transparent, Kotokoto.colors.error, null, null, 48.dp)
}

@Composable
private fun WideButton(
    text: String,
    onClick: () -> Unit,
    background: Color,
    content: Color,
    border: BorderStroke?,
    icon: Int?,
    minHeight: Dp,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(ButtonShape)
            .background(background)
            .then(if (border != null) Modifier.border(border, ButtonShape) else Modifier)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = minHeight)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(painterResource(icon), null, Modifier.size(20.dp), tint = content)
        Text(text, color = content, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** La zone du bouton principal, posée en bas de l'écran. */
@Composable
fun BottomBar(content: @Composable ColumnScope.() -> Unit) {
    val colors = Kotokoto.colors
    Column {
        HorizontalDivider(color = colors.chip)
        Column(
            Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content,
        )
    }
}

/** Un message bref posé en bas de l'écran, avec une action possible à droite. */
@Composable
fun MessageBar(text: String, modifier: Modifier = Modifier, action: @Composable () -> Unit = {}) {
    val colors = Kotokoto.colors
    Row(
        modifier
            .padding(start = 20.dp, end = 20.dp, bottom = 16.dp)
            .fillMaxWidth()
            .background(colors.button, ButtonShape)
            .heightIn(min = 56.dp)
            .padding(start = 16.dp, end = 18.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, Modifier.weight(1f), color = colors.onButton, fontSize = 14.sp, lineHeight = 20.sp)
        action()
    }
}

@Composable
fun Card(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    val colors = Kotokoto.colors
    if (onClick != null) {
        Surface(onClick, modifier.fillMaxWidth(), shape = CardShape, color = colors.card, shadowElevation = 1.dp, content = content)
    } else {
        Surface(modifier.fillMaxWidth(), shape = CardShape, color = colors.card, shadowElevation = 1.dp, content = content)
    }
}

@Composable
fun SectionTitle(text: String) {
    Text(
        text,
        Modifier.semantics { heading() },
        color = Kotokoto.colors.text,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Bold,
    )
}

@Composable
fun categoryName(category: Category): String = stringResource(
    when (category) {
        Category.APERITIF -> R.string.category_aperitif
        Category.STARTER -> R.string.category_starter
        Category.MAIN -> R.string.category_main
        Category.SIDE -> R.string.category_side
        Category.DESSERT -> R.string.category_dessert
        Category.DRINK -> R.string.category_drink
        Category.BASE -> R.string.category_base
    },
)

@Composable
fun CategoryTag(category: Category) {
    Text(
        categoryName(category),
        Modifier
            .background(Pastel.of(category), FieldShape)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        color = Pastel.Ink,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
        maxLines = 1,
    )
}

/** Une catégorie à choisir. Choisie, elle porte aussi une coche : la couleur ne suffit pas. */
@Composable
fun CategoryChoice(category: Category, on: Boolean, onChange: (Boolean) -> Unit) {
    val colors = Kotokoto.colors
    val content = if (on) Pastel.Ink else colors.text
    Row(
        Modifier
            .clip(FieldShape)
            .background(if (on) Pastel.of(category) else colors.chip)
            .border(2.dp, if (on) colors.text else Color.Transparent, FieldShape)
            .toggleable(on, role = Role.Checkbox, onValueChange = onChange)
            .heightIn(min = 44.dp)
            .padding(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (on) Icon(painterResource(R.drawable.ic_check), null, Modifier.size(16.dp), tint = content)
        Text(
            categoryName(category),
            color = content,
            fontSize = 14.sp,
            fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

/** Une liste qui s'ouvre sous ce qu'on vient de toucher. */
@Composable
fun OpenMenu(open: Boolean, onDismiss: () -> Unit, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val colors = Kotokoto.colors
    DropdownMenu(
        open,
        onDismiss,
        modifier,
        shape = RoundedCornerShape(14.dp),
        containerColor = colors.card,
        border = BorderStroke(1.dp, colors.border),
        content = content,
    )
}

/**
 * Un champ avec son libellé au-dessus. [error] s'affiche en rouge dessous, avec une icône.
 * [onEnter] est appelé quand la saisie commence, [onLeave] quand la saisie quitte le champ, même s'il disparaît de la page.
 */
@Composable
fun LabeledField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    fieldModifier: Modifier = Modifier,
    placeholder: String = "",
    error: String? = null,
    singleLine: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    onEnter: () -> Unit = {},
    onLeave: () -> Unit = {},
) {
    val colors = Kotokoto.colors
    val style = TextStyle(color = colors.text, fontSize = 16.sp, lineHeight = 22.sp)

    // Le curseur reste au bon endroit quand la valeur est filtrée ou vient d'ailleurs.
    var field by remember { mutableStateOf(TextFieldValue(value, TextRange(value.length))) }
    val shown = if (field.text == value) field else field.copy(value, TextRange(minOf(field.selection.end, value.length)))

    val enter by rememberUpdatedState(onEnter)
    val leave by rememberUpdatedState(onLeave)
    var focused by remember { mutableStateOf(false) }
    DisposableEffect(Unit) { onDispose { if (focused) leave() } }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // Le lecteur d'écran lit le libellé avec le champ, pas deux fois.
        Text(label, Modifier.clearAndSetSemantics {}, color = colors.textSecondary, fontSize = 13.sp, lineHeight = 18.sp)
        BasicTextField(
            value = shown,
            onValueChange = {
                field = it
                if (it.text != value) onValueChange(it.text)
            },
            modifier = fieldModifier
                .onFocusChanged {
                    val entered = !focused && it.isFocused
                    val left = focused && !it.isFocused
                    focused = it.isFocused
                    if (entered) enter()
                    if (left) leave()
                }
                .fillMaxWidth()
                .semantics {
                    contentDescription = label
                    if (error != null) error(error)
                },
            singleLine = singleLine,
            textStyle = style,
            cursorBrush = SolidColor(colors.text),
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            visualTransformation = visualTransformation,
            decorationBox = { inner ->
                Box(
                    Modifier
                        .background(colors.card, FieldShape)
                        .border(if (error != null) 2.dp else 1.dp, if (error != null) colors.error else colors.border, FieldShape)
                        .heightIn(min = 48.dp)
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (value.isEmpty() && placeholder.isNotEmpty()) {
                        Text(placeholder, Modifier.clearAndSetSemantics {}, style = style, color = colors.textSecondary)
                    }
                    inner()
                }
            },
        )
        if (error != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(R.drawable.ic_warning), null, Modifier.size(16.dp), tint = colors.error)
                Text(error, color = colors.error, fontSize = 13.sp, lineHeight = 18.sp)
            }
        }
    }
}

@Composable
fun IconAction(@DrawableRes icon: Int, description: String, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    Box(
        modifier
            .width(44.dp)
            .heightIn(min = 48.dp)
            .clip(FieldShape)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(icon), null, Modifier.size(20.dp), tint = Kotokoto.colors.textSecondary)
    }
}
