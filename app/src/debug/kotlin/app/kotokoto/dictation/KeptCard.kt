package app.kotokoto.dictation

import android.content.res.Resources
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.kotokoto.R
import app.kotokoto.core.dictation.Attempt
import app.kotokoto.ui.Card
import app.kotokoto.ui.CardShape
import app.kotokoto.ui.Kotokoto
import app.kotokoto.ui.Pastel
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val Hour = DateTimeFormatter.ofPattern("H:mm", Locale.FRANCE)
private val Day = DateTimeFormatter.ofPattern("d MMMM", Locale.FRANCE)

/** La dictée gardée : en attente, en cours de mise en forme, ou recette à relire. */
@Composable
fun KeptCard(dictation: Dictation, dictations: Dictations, attempt: Attempt?, onOpen: () -> Unit) {
    val seconds = dictations.seconds()
    when {
        attempt?.nextAt != null -> HomeCard(
            stringResource(R.string.kept_card),
            stringResource(R.string.attempt_card, timer(secondsLeft(dictations))),
            stringResource(R.string.formatting_open),
            onOpen,
        ) { RoundIcon(R.drawable.ic_clock) }
        attempt != null -> HomeCard(
            stringResource(R.string.formatting_card),
            stringResource(R.string.dictation_of, timer(seconds)),
            stringResource(R.string.formatting_open),
            onOpen,
        ) { CookingPot(44.dp, 3.dp) }
        dictation.recipe != null -> HomeCard(
            stringResource(R.string.review_card),
            dictation.title ?: stringResource(R.string.dictation_of, timer(seconds)),
            stringResource(R.string.review_open),
            onOpen,
        ) { RoundIcon(R.drawable.ic_pot, 28.dp) }
        else -> HomeCard(
            stringResource(R.string.kept_card),
            "${LocalResources.current.keptAt(dictation.createdAt, Clock.systemDefaultZone())} · ${timer(seconds)}",
            stringResource(R.string.kept_open),
            onOpen,
        ) { RoundIcon(R.drawable.ic_mic) }
    }
}

@Composable
private fun HomeCard(title: String, text: String, action: String, onOpen: () -> Unit, icon: @Composable () -> Unit) {
    val colors = Kotokoto.colors
    Card(Modifier.border(1.dp, colors.border, CardShape), onOpen) {
        Row(
            Modifier
                .heightIn(min = 64.dp)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            icon()
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    color = colors.text,
                    fontSize = 16.sp,
                    lineHeight = 22.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text,
                    color = colors.textSecondary,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                )
            }
            Text(action, color = colors.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** Une petite icône dans son rond pêche. */
@Composable
fun RoundIcon(icon: Int, size: Dp = 22.dp) {
    Box(
        Modifier
            .size(44.dp)
            .background(Pastel.Peach, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(icon), null, Modifier.size(size), tint = Pastel.Ink)
    }
}

/** La marmite de Kotokoto, avec un arc qui tourne autour. Il reste fixe si le téléphone coupe les animations. */
@Composable
fun CookingPot(size: Dp, stroke: Dp) {
    val colors = Kotokoto.colors
    val turn by rememberInfiniteTransition(label = "marmite")
        .animateFloat(0f, 360f, infiniteRepeatable(tween(1_400, easing = LinearEasing)), label = "tour")
    Box(
        Modifier
            .size(size)
            .drawBehind {
                val line = Stroke(stroke.toPx(), cap = StrokeCap.Round)
                val inset = stroke.toPx() / 2
                val corner = Offset(inset, inset)
                val area = Size(this.size.width - 2 * inset, this.size.height - 2 * inset)
                drawArc(colors.chip, 0f, 360f, useCenter = false, corner, area, style = line)
                drawArc(colors.text, turn - 90f, 90f, useCenter = false, corner, area, style = line)
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(size * 0.8f)
                .background(Pastel.Peach, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(R.drawable.ic_pot), null, Modifier.size(size * 0.45f), tint = Pastel.Ink)
        }
    }
}

/** Le titre donné par Gemini, ou corrigé depuis. */
val Dictation.title: String?
    get() = (review?.recipe?.title ?: recipe?.title)?.trim()?.ifEmpty { null }

/** « Aujourd’hui à 18:40 », « Hier à 9:05 » ou « Le 24 décembre à 18:40 ». */
fun Resources.keptAt(createdAt: Long, clock: Clock): String {
    val at = createdAt.local(clock)
    val today = LocalDate.now(clock)
    return when (at.toLocalDate()) {
        today -> getString(R.string.kept_today, at.format(Hour))
        today.minusDays(1) -> getString(R.string.kept_yesterday, at.format(Hour))
        else -> getString(R.string.kept_other_day, at.format(Day), at.format(Hour))
    }
}

/** L'heure ne suffit à désigner la dictée que le jour même. */
@Composable
fun keptQuestion(dictation: Dictation): String {
    if (dictation.recipe != null) {
        val title = dictation.title ?: return stringResource(R.string.kept_text_untitled)
        return stringResource(R.string.kept_text_review, title)
    }
    val clock = Clock.systemDefaultZone()
    val at = dictation.createdAt.local(clock)
    return if (at.toLocalDate() == LocalDate.now(clock)) {
        stringResource(R.string.kept_text_today, at.format(Hour))
    } else {
        stringResource(R.string.kept_text_other_day, at.format(Day))
    }
}

private fun Long.local(clock: Clock): ZonedDateTime = Instant.ofEpochMilli(this).atZone(clock.zone)

/** 134 secondes : « 2:14 ». */
fun timer(seconds: Int) = "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"
