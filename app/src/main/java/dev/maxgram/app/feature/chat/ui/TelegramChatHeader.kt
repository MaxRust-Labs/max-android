package dev.maxgram.app.feature.chat.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.maxgram.app.ui.components.MaxAvatar
import dev.maxgram.app.ui.theme.LocalMaxColors
import dev.maxgram.app.ui.theme.MaxDimens
import dev.maxgram.app.ui.theme.MaxTypographyTokens

/**
 * Telegram `ActionBar` + `ChatAvatarContainer` (glass mode) header:
 * `56 dp` height, `42 dp - 2 px` avatar, `17.5 sp Bold` title, `13.5 sp` subtitle,
 * text starting `49.66 dp` past avatar left edge, and `1 px` hairline bottom divider.
 */
@Composable
fun TelegramChatHeader(
    title: String,
    subtitle: String,
    avatarUrl: String?,
    chatId: Long,
    isOnline: Boolean,
    isSavedMessages: Boolean,
    isTyping: Boolean,
    isGhostActive: Boolean,
    syncError: String?,
    onBack: () -> Unit,
    onToggleGhost: (() -> Unit)? = null,
    onMarkReadManually: (() -> Unit)? = null,
    onRetrySync: (() -> Unit)? = null,
    onDismissSyncError: (() -> Unit)? = null,
) {
    val colors = LocalMaxColors.current
    val density = LocalDensity.current
    val avatarSize = with(density) { (42.dp.toPx() - 2f).coerceAtLeast(1f).toDp() }
    val gapToText = 49.66.dp - 42.dp

    Surface(
        color = colors.surfaceBar.copy(alpha = 0.94f),
        tonalElevation = 2.dp,
    ) {
        Column(
            modifier = Modifier
                .statusBarsPadding()
                .drawBehind {
                    drawLine(
                        color = colors.divider,
                        start = Offset(0f, size.height - 0.5f),
                        end = Offset(size.width, size.height - 0.5f),
                        strokeWidth = 1f,
                    )
                },
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(MaxDimens.actionBarHeight)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Назад",
                        tint = colors.primaryText,
                    )
                }

                MaxAvatar(
                    title = title,
                    avatarUrl = avatarUrl,
                    id = chatId,
                    size = avatarSize,
                    isOnline = isOnline,
                    isSavedMessages = isSavedMessages,
                )

                Spacer(Modifier.width(gapToText))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        fontSize = MaxTypographyTokens.chatHeaderTitle,
                        fontWeight = FontWeight.Bold,
                        color = colors.primaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (subtitle.isNotBlank()) {
                        Text(
                            text = subtitle,
                            fontSize = MaxTypographyTokens.chatHeaderSubtitle,
                            color = if (isTyping || isOnline) colors.accent else colors.secondaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                if (onToggleGhost != null) {
                    IconButton(onClick = onToggleGhost) {
                        Icon(
                            imageVector = Icons.Rounded.VisibilityOff,
                            contentDescription = "Призрак в чате",
                            tint = if (isGhostActive) colors.accent else colors.secondaryText,
                        )
                    }
                }
            }

            if (isGhostActive && onMarkReadManually != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.accent.copy(alpha = 0.14f))
                        .padding(horizontal = 14.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "👻 Призрак активен",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.accent,
                    )
                    Text(
                        text = "Отметить прочитанным",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.accent,
                        modifier = Modifier.clickable(onClick = onMarkReadManually),
                    )
                }
            }

            if (!syncError.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.antiDeleteBorder.copy(alpha = 0.14f))
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = syncError,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.antiDeleteBorder,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (onRetrySync != null) {
                        Text(
                            text = "Повторить",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.accent,
                            modifier = Modifier.clickable(onClick = onRetrySync),
                        )
                    }
                    if (onDismissSyncError != null) {
                        Box(
                            modifier = Modifier
                                .clickable(onClick = onDismissSyncError)
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = "✕",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.antiDeleteBorder,
                            )
                        }
                    }
                }
            }
        }
    }
}
