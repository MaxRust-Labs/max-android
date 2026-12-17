package dev.maxgram.app.feature.settings

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.maxgram.app.core.prefs.AppPreferences
import dev.maxgram.app.core.prefs.DevicePresetOption
import dev.maxgram.app.core.prefs.ResourceProfileOption
import dev.maxgram.app.core.prefs.ThemePreset
import dev.maxgram.app.core.rust.MaxRepository
import dev.maxgram.app.ui.theme.LocalMaxColors
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    repository: MaxRepository,
    preferences: AppPreferences,
    onBack: () -> Unit,
    onLoggedOut: () -> Unit,
) {
    val settings by repository.settings.collectAsStateWithLifecycle()
    val colors = LocalMaxColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var proxyDraft by remember(settings.proxyUrl) { mutableStateOf(settings.proxyUrl) }

    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { }

    Scaffold(
        containerColor = colors.chatBackground,
        topBar = {
            Surface(color = colors.surfaceBar, tonalElevation = 2.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .height(56.dp)
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Назад",
                            tint = colors.primaryText,
                        )
                    }
                    Text(
                        text = "Настройки MaxGram",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.primaryText,
                    )
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SettingsCard("Оформление") {
                ThemePreset.entries.forEach { preset ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { scope.launch { preferences.setTheme(preset) } }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = settings.theme == preset,
                            onClick = { scope.launch { preferences.setTheme(preset) } },
                        )
                        Text(preset.label, color = colors.primaryText)
                    }
                }
            }

            SettingsCard("👻 Режим призрака (AyuGram)") {
                SettingsToggle(
                    title = "Глобальный режим призрака",
                    subtitle = "Скрывать статус прочтения и набор текста во всех чатах",
                    checked = settings.ghost.globalEnabled,
                    onCheckedChange = { v -> scope.launch { preferences.setGhostGlobal(v) } },
                )
                SettingsToggle(
                    title = "Не отправлять галочки (CHAT_MARK)",
                    subtitle = "Читать сообщения незаметно для собеседника",
                    checked = settings.ghost.hideReadReceipts,
                    onCheckedChange = { v -> scope.launch { preferences.setGhostHideRead(v) } },
                )
                SettingsToggle(
                    title = "Не отправлять «печатает...» (MSG_TYPING)",
                    subtitle = "Блокировать уведомления о наборе текста",
                    checked = settings.ghost.hideTyping,
                    onCheckedChange = { v -> scope.launch { preferences.setGhostHideTyping(v) } },
                )
                SettingsToggle(
                    title = "Читать только после моего ответа",
                    subtitle = "Автоматически отправлять CHAT_MARK при отправке ответа",
                    checked = settings.ghost.readOnReply,
                    onCheckedChange = { v -> scope.launch { preferences.setGhostReadOnReply(v) } },
                )
            }

            SettingsCard("Приватность и история") {
                SettingsToggle(
                    title = "Anti-Delete (сохранять удалённые)",
                    subtitle = "Удалённые собеседником сообщения остаются с коралловой рамкой",
                    checked = settings.preserveDeletedMessages,
                    onCheckedChange = { v -> scope.launch { preferences.setPreserveDeleted(v) } },
                )
                SettingsToggle(
                    title = "Очищать EXIF / GPS у фото",
                    subtitle = "Удалять геолокацию и модель камеры перед отправкой",
                    checked = settings.stripExif,
                    onCheckedChange = { v -> scope.launch { preferences.setStripExif(v) } },
                )
            }

            SettingsCard("Сеть и отпечаток устройства") {
                OutlinedTextField(
                    value = proxyDraft,
                    onValueChange = { proxyDraft = it },
                    label = { Text("SOCKS5 / HTTP прокси") },
                    placeholder = { Text("socks5://user:pass@host:1080") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            scope.launch {
                                preferences.setProxyUrl(proxyDraft)
                                repository.reconnectNow()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Применить")
                    }
                    OutlinedButton(
                        onClick = { scope.launch { repository.reconnectNow() } },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Переподключить")
                    }
                }

                HorizontalDivider(color = colors.divider, modifier = Modifier.padding(vertical = 10.dp))
                Text(
                    text = "DevicePreset (USER_AGENT)",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.secondaryText,
                )
                DevicePresetOption.entries.forEach { preset ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { scope.launch { preferences.setDevicePreset(preset) } }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = settings.devicePreset == preset,
                            onClick = { scope.launch { preferences.setDevicePreset(preset) } },
                        )
                        Text(preset.label, color = colors.primaryText)
                    }
                }

                HorizontalDivider(color = colors.divider, modifier = Modifier.padding(vertical = 10.dp))
                Text(
                    text = "Профиль памяти SDK (ResourceProfile)",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.secondaryText,
                )
                ResourceProfileOption.entries.forEach { profile ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { scope.launch { preferences.setResourceProfile(profile) } }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = settings.resourceProfile == profile,
                            onClick = { scope.launch { preferences.setResourceProfile(profile) } },
                        )
                        Text(profile.label, color = colors.primaryText)
                    }
                }
            }

            SettingsCard("Android 16 фон и уведомления") {
                OutlinedButton(
                    onClick = {
                        val intent = Intent(
                            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                            Uri.parse("package:${context.packageName}"),
                        )
                        runCatching { context.startActivity(intent) }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Отключить оптимизацию батареи")
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = { notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Запросить разрешение на уведомления")
                    }
                }
            }

            Button(
                onClick = {
                    scope.launch {
                        try {
                            repository.logout()
                        } catch (e: kotlinx.coroutines.CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            android.widget.Toast.makeText(
                                context, "Не удалось удалить сессию. Повторите выход.",
                                android.widget.Toast.LENGTH_LONG,
                            ).show()
                            return@launch
                        }
                        onLoggedOut()
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = colors.antiDeleteBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Выйти из аккаунта")
            }
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit,
) {
    val colors = LocalMaxColors.current
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = colors.surfaceBar),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = colors.accent,
            )
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun SettingsToggle(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = LocalMaxColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, color = colors.primaryText, style = MaterialTheme.typography.bodyLarge)
            Text(text = subtitle, color = colors.secondaryText, style = MaterialTheme.typography.bodySmall)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
