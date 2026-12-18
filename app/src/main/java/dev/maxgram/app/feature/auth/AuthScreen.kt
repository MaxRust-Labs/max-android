package dev.maxgram.app.feature.auth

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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.maxgram.app.core.prefs.DeviceIdMode
import dev.maxgram.app.ui.theme.LocalMaxColors

@Composable
fun AuthScreen(
    viewModel: AuthViewModel,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = LocalMaxColors.current
    val context = LocalContext.current

    var showPasteDialog by remember { mutableStateOf(false) }
    var pasteText by remember { mutableStateOf("") }
    var showProxyDialog by remember { mutableStateOf(false) }
    var proxyInput by remember(state.proxyUrl) { mutableStateOf(state.proxyUrl) }
    var showAdvancedDialog by remember { mutableStateOf(false) }
    var deviceIdModeDraft by remember(state.deviceIdMode) { mutableStateOf(state.deviceIdMode) }
    var customDeviceIdDraft by remember(state.customDeviceId) { mutableStateOf(state.customDeviceId) }

    val sessionPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            val json = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            if (!json.isNullOrBlank()) {
                viewModel.importSessionJson(json)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.chatBackground)
            .statusBarsPadding()
            .imePadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (state.step == AuthStep.CHECKING) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(color = colors.accent)
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "Подключение к MAX...",
                    color = colors.primaryText,
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(76.dp)
                        .clip(CircleShape)
                        .background(colors.accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(38.dp),
                    )
                }

                Spacer(Modifier.height(16.dp))
                Text(
                    text = "MaxGram",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.primaryText,
                )
                Text(
                    text = "Быстрый приватный клиент MAX на Rust",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.secondaryText,
                )

                Spacer(Modifier.height(24.dp))

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = colors.surfaceBar),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        when (state.step) {
                            AuthStep.PHONE -> {
                                Text(
                                    text = "Вход по номеру телефона",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.primaryText,
                                )
                                OutlinedTextField(
                                    value = state.phone,
                                    onValueChange = viewModel::onPhoneChanged,
                                    label = { Text("Телефон") },
                                    leadingIcon = { Icon(Icons.Rounded.Phone, contentDescription = null) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Button(
                                    onClick = { viewModel.requestCode(resend = false) },
                                    enabled = !state.isLoading,
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
                                ) {
                                    if (state.isLoading) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = colors.onAccent,
                                        )
                                    } else {
                                        Text("Получить код")
                                    }
                                }
                            }

                            AuthStep.CODE -> {
                                Text(
                                    text = "Код подтверждения (${state.codeLength} цифр)",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.primaryText,
                                )
                                Text(
                                    text = "Отправлен на ${state.phone}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.secondaryText,
                                )
                                OutlinedTextField(
                                    value = state.code,
                                    onValueChange = viewModel::onCodeChanged,
                                    label = { Text("Код из SMS") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    OutlinedButton(
                                        onClick = { viewModel.requestCode(resend = true) },
                                        enabled = !state.isLoading,
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Text("Повторить")
                                    }
                                    Button(
                                        onClick = viewModel::verifyCode,
                                        enabled = !state.isLoading,
                                        modifier = Modifier.weight(1f),
                                        colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
                                    ) {
                                        Text("Войти")
                                    }
                                }
                            }

                            AuthStep.PASSWORD -> {
                                Text(
                                    text = "Облачный пароль (2FA)",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.primaryText,
                                )
                                state.passwordHint?.takeIf { it.isNotBlank() }?.let { hint ->
                                    Text(
                                        text = "Подсказка: $hint",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.secondaryText,
                                    )
                                }
                                OutlinedTextField(
                                    value = state.password,
                                    onValueChange = viewModel::onPasswordChanged,
                                    label = { Text("Пароль") },
                                    leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
                                    visualTransformation = PasswordVisualTransformation(),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Button(
                                    onClick = viewModel::verifyPassword,
                                    enabled = !state.isLoading,
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
                                ) {
                                    Text("Подтвердить")
                                }
                            }

                            AuthStep.REGISTER -> {
                                Text(
                                    text = "Регистрация профиля",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.primaryText,
                                )
                                OutlinedTextField(
                                    value = state.firstName,
                                    onValueChange = viewModel::onFirstNameChanged,
                                    label = { Text("Имя") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                OutlinedTextField(
                                    value = state.lastName,
                                    onValueChange = viewModel::onLastNameChanged,
                                    label = { Text("Фамилия (необязательно)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Button(
                                    onClick = viewModel::confirmRegistration,
                                    enabled = !state.isLoading,
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
                                ) {
                                    Text("Завершить")
                                }
                            }

                            AuthStep.CHECKING -> Unit
                        }

                        state.error?.let { err ->
                            Text(
                                text = err,
                                color = colors.antiDeleteBorder,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = { sessionPicker.launch(arrayOf("application/json", "*/*")) },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FileOpen,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.size(6.dp))
                        Text("Импорт .json")
                    }
                    OutlinedButton(
                        onClick = { showPasteDialog = true },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Вставить JSON")
                    }
                }

                TextButton(onClick = { showProxyDialog = true }) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.size(6.dp))
                    Text(
                        if (state.proxyUrl.isBlank()) "Настроить прокси"
                        else "Прокси: ${state.proxyUrl}",
                    )
                }

                TextButton(onClick = { showAdvancedDialog = true }) {
                    Text(
                        text = if (state.deviceIdMode == DeviceIdMode.RANDOM_HEX) {
                            "Для продвинутых · deviceId: случайный hex"
                        } else {
                            "Для продвинутых · ${state.deviceIdMode.label}"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.secondaryText,
                    )
                }
            }
        }
    }

    if (showAdvancedDialog) {
        AlertDialog(
            onDismissRequest = { showAdvancedDialog = false },
            title = { Text("Для продвинутых · deviceId") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "По умолчанию при регистрации генерируется случайный 16-символьный hex ID.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondaryText,
                    )
                    DeviceIdMode.entries.forEach { mode ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = deviceIdModeDraft == mode,
                                onClick = { deviceIdModeDraft = mode },
                            )
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.primaryText,
                            )
                        }
                    }
                    if (deviceIdModeDraft == DeviceIdMode.CUSTOM) {
                        OutlinedTextField(
                            value = customDeviceIdDraft,
                            onValueChange = { customDeviceIdDraft = it },
                            label = { Text("Свой deviceId (hex)") },
                            placeholder = { Text("a1b2c3d4e5f60718") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.saveDeviceIdConfig(deviceIdModeDraft, customDeviceIdDraft)
                        showAdvancedDialog = false
                    },
                ) {
                    Text("Сохранить")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAdvancedDialog = false }) {
                    Text("Отмена")
                }
            },
        )
    }

    if (showPasteDialog) {
        AlertDialog(
            onDismissRequest = { showPasteDialog = false },
            title = { Text("Импорт max.session.json") },
            text = {
                OutlinedTextField(
                    value = pasteText,
                    onValueChange = { pasteText = it },
                    label = { Text("Вставьте JSON сессии") },
                    minLines = 4,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showPasteDialog = false
                        viewModel.importSessionJson(pasteText)
                    },
                ) {
                    Text("Войти")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPasteDialog = false }) {
                    Text("Отмена")
                }
            },
        )
    }

    if (showProxyDialog) {
        AlertDialog(
            onDismissRequest = { showProxyDialog = false },
            title = { Text("SOCKS5 / HTTP прокси") },
            text = {
                OutlinedTextField(
                    value = proxyInput,
                    onValueChange = { proxyInput = it },
                    label = { Text("socks5://user:pass@host:port") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.saveProxy(proxyInput)
                        showProxyDialog = false
                    },
                ) {
                    Text("Сохранить")
                }
            },
            dismissButton = {
                TextButton(onClick = { showProxyDialog = false }) {
                    Text("Отмена")
                }
            },
        )
    }
}
