package dev.maxgram.app.feature.chat.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.maxgram.app.ui.theme.LocalMaxColors
import dev.maxgram.app.ui.theme.MaxDimens
import dev.maxgram.app.ui.theme.MaxTypographyTokens
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val DATE_PILL_FMT = DateTimeFormatter.ofPattern("d MMMM", Locale.forLanguageTag("ru"))

/**
 * Telegram `ChatActionCell` centered translucent date divider pill.
 */
@Composable
fun TelegramDatePill(
    timeMs: Long,
    modifier: Modifier = Modifier,
) {
    val zoneId = remember { ZoneId.systemDefault() }
    val label = remember(timeMs, zoneId) {
        val date = Instant.ofEpochMilli(timeMs).atZone(zoneId).toLocalDate()
        val today = LocalDate.now(zoneId)
        when (date) {
            today -> "Сегодня"
            today.minusDays(1) -> "Вчера"
            else -> date.format(DATE_PILL_FMT)
        }
    }
    TelegramServicePill(text = label, modifier = modifier)
}

/**
 * Telegram `ChatActionCell` centered translucent pill for date headers and service/control events
 * (e.g. participant added/removed, title changed, pinned message).
 */
@Composable
fun TelegramServicePill(
    text: String,
    modifier: Modifier = Modifier,
) {
    val colors = LocalMaxColors.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(MaxDimens.datePillCornerRadius))
                .background(colors.datePillBackground)
                .padding(horizontal = 10.dp, vertical = 3.dp),
        ) {
            Text(
                text = text,
                fontSize = MaxTypographyTokens.datePill,
                fontWeight = FontWeight.Medium,
                color = colors.datePillText,
                textAlign = TextAlign.Center,
            )
        }
    }
}
