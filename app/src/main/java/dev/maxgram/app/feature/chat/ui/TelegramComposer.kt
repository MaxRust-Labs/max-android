package dev.maxgram.app.feature.chat.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.MicNone
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.maxgram.app.core.rust.uniffi.MessageDto
import dev.maxgram.app.ui.theme.LocalMaxColors
import dev.maxgram.app.ui.theme.MaxDimens
import dev.maxgram.app.ui.theme.MaxMotion
import dev.maxgram.app.ui.theme.MaxTypographyTokens
import dev.maxgram.app.ui.theme.hairlineDp

data class ComposerInputSnapshot(
    val text: String,
    val boundsInWindow: Rect?,
    val lineCount: Int,
)

/**
 * Telegram-spec message composer (`ChatActivityEnterView` geometry):
 * - Single-line height `44 dp`, input `18 sp`, `maxLines = 6`, symmetrical `9/10 dp` padding.
 * - `220/320/150 ms` microphone <-> send-plane morph (instant when system animations disabled).
 * - Smooth bottom binding synced to `WindowInsets.ime.union(WindowInsets.navigationBars)`.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TelegramComposer(
    text: String,
    replyingTo: MessageDto?,
    editingMessage: MessageDto?,
    isSending: Boolean,
    stripExif: Boolean,
    onTextChanged: (String) -> Unit,
    onCancelReplyOrEdit: () -> Unit,
    onPickPhoto: () -> Unit,
    onPickFile: () -> Unit,
    onSend: (silent: Boolean, scheduleAtMs: Long?, snapshot: ComposerInputSnapshot) -> Unit,
    onOpenScheduleDialog: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalMaxColors.current
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    val animationsEnabled = remember(context) { areSystemAnimationsEnabled(context) }

    var showAttachMenu by remember { mutableStateOf(false) }
    var showSendMenu by remember { mutableStateOf(false) }
    var textCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var textLayout by remember { mutableStateOf<TextLayoutResult?>(null) }

    val hasSendableText = text.isNotBlank()
    val morphDuration = if (!animationsEnabled) {
        0
    } else if (hasSendableText) {
        MaxMotion.SendMorphDurationMs
    } else {
        MaxMotion.SendMorphReverseDurationMs
    }

    val morphProgress by animateFloatAsState(
        targetValue = if (hasSendableText) 1f else 0f,
        animationSpec = tween(durationMillis = morphDuration, easing = MaxMotion.EaseOutQuintEasing),
        label = "composerSendMorph",
    )
    val buttonBgColor by animateColorAsState(
        targetValue = if (hasSendableText) colors.accent else Color.Transparent,
        animationSpec = tween(durationMillis = morphDuration, easing = MaxMotion.DefaultEasing),
        label = "composerButtonBg",
    )

    fun buildSnapshot(): ComposerInputSnapshot {
        val bounds = textCoords?.takeIf { it.isAttached }?.boundsInWindow()
        val lines = textLayout?.lineCount ?: text.lines().size
        return ComposerInputSnapshot(
            text = text,
            boundsInWindow = bounds,
            lineCount = lines,
        )
    }

    Surface(
        color = colors.surfaceBar,
        tonalElevation = 0.dp,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(hairlineDp())
                    .background(colors.divider),
            )

            val replyOrEdit = editingMessage ?: replyingTo
            if (replyOrEdit != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.surfaceBar)
                        .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = if (editingMessage != null) Icons.Rounded.Edit else Icons.AutoMirrored.Rounded.Reply,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Box(
                        modifier = Modifier
                            .width(2.dp)
                            .height(28.dp)
                            .clip(RoundedCornerShape(1.dp))
                            .background(colors.accent),
                    )
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (editingMessage != null) {
                                "Редактирование"
                            } else {
                                "Ответ ${replyOrEdit.senderName}"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.accent,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = (replyOrEdit.decryptedText ?: replyOrEdit.text).ifBlank {
                                replyOrEdit.attaches.firstOrNull()?.badge ?: "Сообщение"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.secondaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(
                        onClick = onCancelReplyOrEdit,
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = "Отмена",
                            tint = colors.secondaryText,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = MaxDimens.composerSingleLineHeight + 4.dp)
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                Box(
                    modifier = Modifier.size(MaxDimens.composerButtonSize),
                    contentAlignment = Alignment.Center,
                ) {
                    IconButton(
                        onClick = { showAttachMenu = true },
                        modifier = Modifier.size(MaxDimens.composerButtonSize),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AttachFile,
                            contentDescription = "Вложение",
                            tint = colors.secondaryText,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    DropdownMenu(
                        expanded = showAttachMenu,
                        onDismissRequest = { showAttachMenu = false },
                    ) {
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Rounded.Image, contentDescription = null) },
                            text = {
                                Text(if (stripExif) "Фото (EXIF очищен)" else "Фото")
                            },
                            onClick = {
                                showAttachMenu = false
                                onPickPhoto()
                            },
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Rounded.Description, contentDescription = null) },
                            text = { Text("Файл") },
                            onClick = {
                                showAttachMenu = false
                                onPickFile()
                            },
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = MaxDimens.composerSingleLineHeight)
                        .padding(start = 2.dp, end = 4.dp, top = 9.dp, bottom = 10.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (text.isEmpty()) {
                        Text(
                            text = "Сообщение",
                            color = colors.secondaryText,
                            fontSize = MaxTypographyTokens.composerInput,
                            lineHeight = 22.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = text,
                        onValueChange = onTextChanged,
                        maxLines = 6,
                        cursorBrush = SolidColor(colors.accent),
                        textStyle = TextStyle(
                            color = colors.primaryText,
                            fontSize = MaxTypographyTokens.composerInput,
                            lineHeight = 22.sp,
                        ),
                        onTextLayout = { textLayout = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .onGloballyPositioned { textCoords = it },
                    )
                }

                Box(
                    modifier = Modifier
                        .padding(end = 2.dp, bottom = 1.dp)
                        .size(MaxDimens.composerButtonSize),
                    contentAlignment = Alignment.Center,
                ) {
                    val interaction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .size(MaxDimens.composerButtonSize)
                            .clip(CircleShape)
                            .background(buttonBgColor)
                            .then(
                                if (hasSendableText && !isSending) {
                                    Modifier.combinedClickable(
                                        interactionSource = interaction,
                                        indication = null,
                                        onClick = { onSend(false, null, buildSnapshot()) },
                                        onLongClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            showSendMenu = true
                                        },
                                    )
                                } else {
                                    Modifier.clickable(
                                        interactionSource = interaction,
                                        indication = null,
                                        enabled = false,
                                        onClick = {},
                                    )
                                },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isSending && editingMessage != null) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = colors.onAccent,
                            )
                        } else {
                            // Morphing Microphone <-> Send plane matching ChatActivityEnterView (220/150 ms)
                            Icon(
                                imageVector = Icons.Rounded.MicNone,
                                contentDescription = null,
                                tint = colors.secondaryText,
                                modifier = Modifier
                                    .size(23.dp)
                                    .graphicsLayer {
                                        val s = (1f - morphProgress).coerceIn(0f, 1f)
                                        scaleX = 0.5f + 0.5f * s
                                        scaleY = 0.5f + 0.5f * s
                                        alpha = s
                                    },
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = "Отправить",
                                tint = colors.onAccent,
                                modifier = Modifier
                                    .size(20.dp)
                                    .alpha(morphProgress)
                                    .graphicsLayer {
                                        val s = morphProgress.coerceIn(0f, 1f)
                                        scaleX = 0.45f + 0.55f * s
                                        scaleY = 0.45f + 0.55f * s
                                        translationX = (1f - s) * -4f
                                    },
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = showSendMenu,
                        onDismissRequest = { showSendMenu = false },
                    ) {
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Rounded.NotificationsOff, contentDescription = null) },
                            text = { Text("Отправить без звука") },
                            onClick = {
                                showSendMenu = false
                                onSend(true, null, buildSnapshot())
                            },
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Rounded.Schedule, contentDescription = null) },
                            text = { Text("Отправить позже") },
                            onClick = {
                                showSendMenu = false
                                onOpenScheduleDialog()
                            },
                        )
                    }
                }
            }
        }
    }
}
