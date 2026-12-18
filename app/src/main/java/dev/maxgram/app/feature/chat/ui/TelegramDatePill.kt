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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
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
 * Telegram `ChatActionCell` date divider pill:
 * `14 sp Bold`, corner radius `11 dp`, padding `8 dp` horizontal / `3 dp` vertical.
 */
@Composable
fun TelegramDatePill(
    timeMs: Long,
    modifier: Modifier = Modifier,
) {
    val colors = LocalMaxColors.current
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
    val pillBg = if (colors.isDark) {
        colors.surfaceCard.copy(alpha = 0.88f)
    } else {
        Color(0x40000000)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(MaxDimens.datePillCornerRadius))
                .background(pillBg)
                .padding(horizontal = 8.dp, vertical = 3.dp),
        ) {
            Text(
                text = label,
                fontSize = MaxTypographyTokens.datePill,
                fontWeight = FontWeight.Bold,
                color = Color.White,
            )
        }
    }
}
