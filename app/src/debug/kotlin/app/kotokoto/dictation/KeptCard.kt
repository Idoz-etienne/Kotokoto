package app.kotokoto.dictation

import android.content.res.Resources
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.kotokoto.R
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

@Composable
fun KeptCard(dictation: Dictation, seconds: Int, onOpen: () -> Unit) {
    val colors = Kotokoto.colors
    Card(Modifier.border(1.dp, colors.border, CardShape), onOpen) {
        Row(
            Modifier
                .heightIn(min = 64.dp)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RoundIcon(R.drawable.ic_mic)
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.kept_card),
                    color = colors.text,
                    fontSize = 16.sp,
                    lineHeight = 22.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    "${LocalResources.current.keptAt(dictation.createdAt, Clock.systemDefaultZone())} · ${timer(seconds)}",
                    color = colors.textSecondary,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                )
            }
            Text(stringResource(R.string.kept_open), color = colors.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** Une petite icône dans son rond pêche. */
@Composable
fun RoundIcon(icon: Int) {
    Box(
        Modifier
            .size(44.dp)
            .background(Pastel.Peach, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(icon), null, Modifier.size(22.dp), tint = Pastel.Ink)
    }
}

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
