package dev.maxgram.app.feature.settings

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ImageNotSupported
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.maxgram.app.core.prefs.AppPreferences
import dev.maxgram.app.core.prefs.ThemePreset
import dev.maxgram.app.core.rust.AndroidDeviceProfile
import dev.maxgram.app.core.rust.MaxRepository
import dev.maxgram.app.ui.components.MaxAvatar
import dev.maxgram.app.ui.components.TelegramSectionGap
import dev.maxgram.app.ui.components.TelegramSectionHeader
import dev.maxgram.app.ui.components.TelegramSettingsRow
import dev.maxgram.app.ui.components.TelegramSwitchRow
import dev.maxgram.app.ui.components.TelegramThemeRow
import dev.maxgram.app.ui.theme.LocalMaxColors
import dev.maxgram.app.ui.theme.MaxDimens
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    repository: MaxRepository,
    preferences: AppPreferences,
    onBack: () -> Unit,
    onLoggedOut: () -> Unit,
    showBackButton: Boolean = true,
    bottomContentPadding: androidx.compose.ui.unit.Dp = 24.dp,
    displayName: String = "",
    userId: Long = 0L,
    avatarUrl: String? = null,
    onOpenDevTools: (() -> Unit)? = null,
) {
    val settings by repository.settings.collectAsStateWithLifecycle()
    val colors = LocalMaxColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showProxyDialog by remember { mutableStateOf(false) }
    var proxyDraft by remember(settings.proxyUrl) { mutableStateOf(settings.proxyUrl) }
    var showLogoutDialog by remember { mutableStateOf(false) }

    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { }

    val deviceUa = remember(context) { AndroidDeviceProfile.buildUserAgent(context) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.sectionBackground),
    ) {
        // Clean Telegram-style top bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surfaceBar)
                .statusBarsPadding()
                .height(MaxDimens.actionBarHeight)
                .drawBehind {
                    drawLine(
                        color = colors.divider,
                        start = Offset(0f, size.height - 0.5f),
                        end = Offset(size.width, size.height - 0.5f),
                        strokeWidth = 1f,
                    )
                }
                .padding(horizontal = if (showBackButton) 4.dp else 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (showBackButton) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Назад",
                        tint = colors.primaryText,
                    )
                }
            }
            Text(
                text = "Настройки",
                color = colors.primaryText,
                fontSize = 20.sp,
                fontWeight = FontWeight.Medium,
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding(),
        ) {
            // Telegram-style profile header cardless section
            if (displayName.isNotBlank() || userId != 0L) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.listBackground)
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    MaxAvatar(
                        title = displayName.ifBlank { "MaxGram" },
                        avatarUrl = avatarUrl,
                        id = userId,
                        size = 64.dp,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = displayName.ifBlank { "Аккаунт MAX" },
                            color = colors.primaryText,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Medium,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "ID $userId",
                            color = colors.secondaryText,
                            fontSize = 14.sp,
                        )
                    }
                }
                TelegramSectionGap()
            }

            // Appearance / Theme
            TelegramSectionHeader(title = "Оформление")
            val themeEntries = ThemePreset.entries
            themeEntries.forEachIndexed { idx, preset ->
                val (swatchBg, swatchAccent) = when (preset) {
                    ThemePreset.SYSTEM -> Color(0xFFFFFFFF) to Color(0xFF1A1B1E)
                    ThemePreset.DAYLIGHT -> Color(0xFFFFFFFF) to Color(0xFF3390EC)
                    ThemePreset.NIGHT -> Color(0xFF1A1B1E) to Color(0xFF5EB5F7)
                    ThemePreset.MIDNIGHT -> Color(0xFF1D2733) to Color(0xFF64B5EF)
                    ThemePreset.AMOLED -> Color(0xFF000000) to Color(0xFF5EB5F7)
                    ThemePreset.MONET -> Color(0xFF2B313B) to colors.accent
                }
                TelegramThemeRow(
                    title = preset.label,
                    selected = settings.theme == preset,
                    swatchBg = swatchBg,
                    swatchAccent = swatchAccent,
                    showDivider = idx != themeEntries.lastIndex,
                    onClick = { scope.launch { preferences.setTheme(preset) } },
                )
            }
            TelegramSwitchRow(
                title = "Трёхстрочный список чатов",
                subtitle = "Показывать превью сообщения в две строки (как в Telegram)",
                icon = Icons.Rounded.ViewAgenda,
                iconTintBg = Color(0xFF4B9AE8),
                checked = settings.dialogThreeLines,
                showDivider = false,
                onCheckedChange = { v -> scope.launch { preferences.setDialogThreeLines(v) } },
            )

            TelegramSectionGap()

            // Privacy & Ghost mode
            TelegramSectionHeader(title = "Приватность и режим призрака")
            TelegramSwitchRow(
                title = "Режим призрака",
                subtitle = "Скрывать прочтение и набор текста во всех чатах",
                icon = Icons.Rounded.VisibilityOff,
                iconTintBg = Color(0xFF5B6CF9),
                checked = settings.ghost.globalEnabled,
                onCheckedChange = { v -> scope.launch { preferences.setGhostGlobal(v) } },
            )
            TelegramSwitchRow(
                title = "Не отправлять прочтение",
                subtitle = "Открывать сообщения без отправки отметок",
                icon = Icons.Rounded.DoneAll,
                iconTintBg = Color(0xFF3898E8),
                checked = settings.ghost.hideReadReceipts,
                onCheckedChange = { v -> scope.launch { preferences.setGhostHideRead(v) } },
            )
            TelegramSwitchRow(
                title = "Не показывать набор текста",
                subtitle = "Скрывать статус «печатает...» от собеседников",
                icon = Icons.Rounded.Edit,
                iconTintBg = Color(0xFF8C65E8),
                checked = settings.ghost.hideTyping,
                onCheckedChange = { v -> scope.launch { preferences.setGhostHideTyping(v) } },
            )
            TelegramSwitchRow(
                title = "Отмечать прочитанным после ответа",
                subtitle = "Автоматически отправлять прочтение при ответе",
                icon = Icons.AutoMirrored.Rounded.Reply,
                iconTintBg = Color(0xFF2BA87C),
                checked = settings.ghost.readOnReply,
                showDivider = false,
                onCheckedChange = { v -> scope.launch { preferences.setGhostReadOnReply(v) } },
            )

            TelegramSectionGap()

            // Messages & Media
            TelegramSectionHeader(title = "Сообщения и медиа")
            TelegramSwitchRow(
                title = "Сохранять удалённые сообщения",
                subtitle = "Локально оставлять сообщения с отметкой удаления",
                icon = Icons.Rounded.DeleteOutline,
                iconTintBg = Color(0xFFE05252),
                checked = settings.preserveDeletedMessages,
                onCheckedChange = { v -> scope.launch { preferences.setPreserveDeleted(v) } },
            )
            TelegramSwitchRow(
                title = "Очищать EXIF и GPS у фото",
                subtitle = "Удалять геолокацию и модель камеры перед отправкой",
                icon = Icons.Rounded.ImageNotSupported,
                iconTintBg = Color(0xFFF2992E),
                checked = settings.stripExif,
                showDivider = false,
                onCheckedChange = { v -> scope.launch { preferences.setStripExif(v) } },
            )

            TelegramSectionGap()

            // Network & Proxy
            TelegramSectionHeader(title = "Подключение")
            TelegramSettingsRow(
                title = "Прокси (SOCKS5 / HTTP)",
                value = if (settings.proxyUrl.isBlank()) "Выкл" else "Активен",
                subtitle = settings.proxyUrl.takeIf { it.isNotBlank() },
                icon = Icons.Rounded.Shield,
                iconTintBg = Color(0xFF36A269),
                onClick = {
                    proxyDraft = settings.proxyUrl
                    showProxyDialog = true
                },
            )
            TelegramSettingsRow(
                title = "Переподключить",
                icon = Icons.Rounded.Refresh,
                iconTintBg = Color(0xFF399EF3),
                showDivider = false,
                onClick = { scope.launch { repository.reconnectNow() } },
            )

            TelegramSectionGap()

            // Notifications & Background
            TelegramSectionHeader(title = "Уведомления и фон")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                TelegramSettingsRow(
                    title = "Разрешение на уведомления",
                    icon = Icons.Rounded.Notifications,
                    iconTintBg = Color(0xFFE85D5D),
                    onClick = { notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                )
            }
            TelegramSettingsRow(
                title = "Работа в фоне без ограничений",
                subtitle = "Отключить оптимизацию батареи для MaxGram",
                icon = Icons.Rounded.BatteryChargingFull,
                iconTintBg = Color(0xFF28A745),
                showDivider = false,
                onClick = {
                    val intent = Intent(
                        Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                        Uri.parse("package:${context.packageName}"),
                    )
                    runCatching { context.startActivity(intent) }
                },
            )

            TelegramSectionGap()

            // Device & Debug
            TelegramSectionHeader(title = "О приложении")
            TelegramSettingsRow(
                title = "Устройство",
                subtitle = "${deviceUa.deviceName} · ${deviceUa.osVersion} (${deviceUa.arch})",
                icon = Icons.Rounded.PhoneAndroid,
                iconTintBg = Color(0xFF6B7785),
                showDivider = onOpenDevTools != null,
            )
            if (onOpenDevTools != null) {
                TelegramSettingsRow(
                    title = "DevTools / Инспектор",
                    icon = Icons.Rounded.Code,
                    iconTintBg = Color(0xFF536DFE),
                    showDivider = false,
                    onClick = onOpenDevTools,
                )
            }

            TelegramSectionGap()

            // Account / Logout
            TelegramSettingsRow(
                title = "Выйти из аккаунта",
                icon = Icons.AutoMirrored.Rounded.Logout,
                iconTintBg = colors.destructiveText,
                isDestructive = true,
                showDivider = false,
                onClick = { showLogoutDialog = true },
            )

            Spacer(Modifier.height(bottomContentPadding))
        }
    }

    if (showProxyDialog) {
        AlertDialog(
            onDismissRequest = { showProxyDialog = false },
            containerColor = colors.surfaceBar,
            titleContentColor = colors.primaryText,
            textContentColor = colors.primaryText,
            title = { Text("SOCKS5 / HTTP прокси", fontWeight = FontWeight.Medium) },
            text = {
                OutlinedTextField(
                    value = proxyDraft,
                    onValueChange = { proxyDraft = it },
                    label = { Text("URL прокси") },
                    placeholder = { Text("socks5://user:pass@host:1080") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showProxyDialog = false
                        scope.launch {
                            preferences.setProxyUrl(proxyDraft)
                            repository.reconnectNow()
                        }
                    },
                ) {
                    Text("Сохранить", color = colors.accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { showProxyDialog = false }) {
                    Text("Отмена", color = colors.secondaryText)
                }
            },
        )
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            containerColor = colors.surfaceBar,
            titleContentColor = colors.primaryText,
            textContentColor = colors.secondaryText,
            title = { Text("Выйти из аккаунта?", fontWeight = FontWeight.Medium) },
            text = { Text("Локальная сессия и сохранённые закрепления будут очищены.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogoutDialog = false
                        scope.launch {
                            try {
                                repository.logout()
                                preferences.clearAccountChatFlags()
                            } catch (e: kotlinx.coroutines.CancellationException) {
                                throw e
                            } catch (_: Exception) {
                                android.widget.Toast.makeText(
                                    context,
                                    "Не удалось удалить сессию. Повторите выход.",
                                    android.widget.Toast.LENGTH_LONG,
                                ).show()
                                return@launch
                            }
                            onLoggedOut()
                        }
                    },
                ) {
                    Text("Выйти", color = colors.destructiveText)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) {
                    Text("Отмена", color = colors.secondaryText)
                }
            },
        )
    }
}
