package dev.maxgram.app.feature.auth.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.maxgram.app.core.prefs.DeviceIdMode
import dev.maxgram.app.core.rust.AndroidDeviceProfile
import dev.maxgram.app.feature.auth.AuthCountries
import dev.maxgram.app.feature.auth.AuthCountry
import dev.maxgram.app.feature.auth.AuthValidators
import dev.maxgram.app.feature.auth.ProxyConfig
import dev.maxgram.app.feature.auth.ProxyProtocol
import dev.maxgram.app.feature.auth.ProxyUrlCodec
import dev.maxgram.app.ui.components.TelegramHairlineDivider
import dev.maxgram.app.ui.theme.LocalMaxColors
import dev.maxgram.app.ui.theme.MaxDimens

@Composable
private fun authTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = LocalMaxColors.current.accent,
    unfocusedBorderColor = LocalMaxColors.current.secondaryText.copy(alpha = 0.42f),
    focusedLabelColor = LocalMaxColors.current.accent,
    unfocusedLabelColor = LocalMaxColors.current.secondaryText,
    focusedTextColor = LocalMaxColors.current.primaryText,
    unfocusedTextColor = LocalMaxColors.current.primaryText,
    cursorColor = LocalMaxColors.current.accent,
)

@Composable
fun CountryPickerOverlay(
    selectedCountry: AuthCountry,
    onSelect: (AuthCountry) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalMaxColors.current
    var isSearching by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    val filtered = remember(query) { AuthCountries.filterCountries(query) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.listBackground)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(MaxDimens.actionBarHeight)
                .background(colors.surfaceBar)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = {
                if (isSearching) {
                    isSearching = false
                    query = ""
                } else {
                    onDismiss()
                }
            }) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Назад", tint = colors.primaryText)
            }
            if (isSearching) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Поиск страны или кода", color = colors.secondaryText) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent,
                        focusedTextColor = colors.primaryText,
                        unfocusedTextColor = colors.primaryText,
                        cursorColor = colors.accent,
                    ),
                    modifier = Modifier.weight(1f),
                )
            } else {
                Text(
                    text = "Выберите страну",
                    color = colors.primaryText,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 8.dp),
                )
            }
            IconButton(onClick = {
                isSearching = !isSearching
                if (!isSearching) query = ""
            }) {
                Icon(
                    imageVector = if (isSearching) Icons.Rounded.Close else Icons.Rounded.Search,
                    contentDescription = if (isSearching) "Очистить поиск" else "Поиск",
                    tint = colors.primaryText,
                )
            }
        }
        TelegramHairlineDivider()

        LazyColumn(modifier = Modifier.fillMaxSize()) {
            items(filtered, key = { it.code }) { country ->
                val isSelected = country.code == selectedCountry.code
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelect(country) }
                        .padding(horizontal = 18.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(text = country.flagEmoji, fontSize = 22.sp)
                    Spacer(Modifier.width(14.dp))
                    Text(
                        text = country.nameRu,
                        color = colors.primaryText,
                        fontSize = 16.sp,
                        fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
                        modifier = Modifier.weight(1f),
                    )
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Выбрано",
                            tint = colors.accent,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                    }
                    Text(
                        text = country.dialCode,
                        color = if (isSelected) colors.accent else colors.secondaryText,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
                TelegramHairlineDivider(startPadding = 54.dp)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProxySettingsSheet(
    currentProxyUrl: String,
    onSave: (ProxyConfig) -> String?,
    onDismiss: () -> Unit,
) {
    val colors = LocalMaxColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var config by remember(currentProxyUrl) { mutableStateOf(ProxyUrlCodec.parse(currentProxyUrl)) }
    var localError by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surfaceBar,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
        ) {
            Text(
                text = "Настройки прокси",
                color = colors.primaryText,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (currentProxyUrl.isBlank()) {
                    "Сейчас подключение идёт напрямую"
                } else {
                    "Активен: $currentProxyUrl"
                },
                color = colors.secondaryText,
                fontSize = 13.sp,
            )
            Spacer(Modifier.height(16.dp))

            // Segmented protocol picker
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.listBackground)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                ProxyProtocol.entries.forEach { proto ->
                    val selected = config.protocol == proto
                    val pillBg by animateColorAsState(
                        targetValue = if (selected) colors.accent else Color.Transparent,
                        animationSpec = tween(150),
                        label = "proxy_pill",
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(pillBg)
                            .clickable {
                                localError = null
                                config = config.copy(
                                    protocol = proto,
                                    port = if (proto != ProxyProtocol.NONE && config.port.isBlank()) proto.defaultPort else config.port,
                                )
                            }
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = proto.label,
                            color = if (selected) Color.White else colors.primaryText,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = config.protocol != ProxyProtocol.NONE,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = config.host,
                            onValueChange = {
                                localError = null
                                config = config.copy(host = it)
                            },
                            label = { Text("Сервер (host)") },
                            placeholder = { Text("127.0.0.1") },
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            colors = authTextFieldColors(),
                            modifier = Modifier.weight(2.2f),
                        )
                        OutlinedTextField(
                            value = config.port,
                            onValueChange = {
                                localError = null
                                config = config.copy(port = it.filter(Char::isDigit).take(5))
                            },
                            label = { Text("Порт") },
                            placeholder = { Text(config.protocol.defaultPort) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            colors = authTextFieldColors(),
                            modifier = Modifier.weight(1f),
                        )
                    }
                    OutlinedTextField(
                        value = config.username,
                        onValueChange = { config = config.copy(username = it) },
                        label = { Text("Логин (необязательно)") },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        colors = authTextFieldColors(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = config.password,
                        onValueChange = { config = config.copy(password = it) },
                        label = { Text("Пароль (необязательно)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        colors = authTextFieldColors(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    val preview = ProxyUrlCodec.format(config)
                    if (preview.isNotBlank()) {
                        Text(
                            text = "URL: $preview",
                            color = colors.secondaryText,
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace,
                        )
                    }
                }
            }

            localError?.let { err ->
                Spacer(Modifier.height(10.dp))
                Text(text = err, color = colors.destructiveText, fontSize = 13.sp)
            }

            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (currentProxyUrl.isNotBlank()) {
                    OutlinedButton(
                        onClick = {
                            onSave(ProxyConfig(protocol = ProxyProtocol.NONE))
                            onDismiss()
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).height(46.dp),
                    ) {
                        Text("Отключить", color = colors.destructiveText)
                    }
                }
                Button(
                    onClick = {
                        val err = onSave(config)
                        if (err != null) localError = err else onDismiss()
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
                    modifier = Modifier.weight(1f).height(46.dp),
                ) {
                    Text("Сохранить", color = Color.White, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SessionImportSheet(
    onPickFile: () -> Unit,
    onImportJson: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalMaxColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var pasteText by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surfaceBar,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
        ) {
            Text(
                text = "Импорт сессии MAX",
                color = colors.primaryText,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Выберите файл max.session.json или вставьте его содержимое. Токен должен храниться в поле login_token.",
                color = colors.secondaryText,
                fontSize = 13.sp,
                lineHeight = 18.sp,
            )
            Spacer(Modifier.height(14.dp))

            OutlinedButton(
                onClick = {
                    onDismiss()
                    onPickFile()
                },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().height(46.dp),
            ) {
                Icon(
                    Icons.Rounded.FileOpen,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text("Выбрать файл .json", color = colors.accent, fontWeight = FontWeight.Medium)
            }

            Spacer(Modifier.height(14.dp))
            OutlinedTextField(
                value = pasteText,
                onValueChange = {
                    pasteText = it
                    localError = null
                },
                label = { Text("Содержимое max.session.json") },
                minLines = 4,
                maxLines = 7,
                shape = RoundedCornerShape(10.dp),
                colors = authTextFieldColors(),
                modifier = Modifier.fillMaxWidth(),
            )
            localError?.let { err ->
                Spacer(Modifier.height(8.dp))
                Text(text = err, color = colors.destructiveText, fontSize = 13.sp)
            }

            Spacer(Modifier.height(16.dp))
            Button(
                onClick = {
                    val result = AuthValidators.validateSessionJson(pasteText)
                    if (result.isFailure) {
                        localError = result.exceptionOrNull()?.message ?: "Неверный JSON"
                    } else {
                        onDismiss()
                        onImportJson(result.getOrThrow())
                    }
                },
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
                modifier = Modifier.fillMaxWidth().height(46.dp),
            ) {
                Text("Войти по JSON", color = Color.White, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeviceIdSheet(
    currentMode: DeviceIdMode,
    currentCustomId: String,
    onSave: (DeviceIdMode, String) -> String?,
    onDismiss: () -> Unit,
) {
    val colors = LocalMaxColors.current
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var modeDraft by remember(currentMode) { mutableStateOf(currentMode) }
    var customDraft by remember(currentCustomId) { mutableStateOf(currentCustomId) }
    var localError by remember { mutableStateOf<String?>(null) }
    val ua = remember(context) { AndroidDeviceProfile.buildUserAgent(context) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surfaceBar,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
        ) {
            Text(
                text = "Device ID и устройство",
                color = colors.primaryText,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "По умолчанию генерируется случайный 16-символьный hex ID.",
                color = colors.secondaryText,
                fontSize = 13.sp,
            )
            Spacer(Modifier.height(10.dp))

            DeviceIdMode.entries.forEach { mode ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            modeDraft = mode
                            localError = null
                        }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(
                        selected = modeDraft == mode,
                        onClick = {
                            modeDraft = mode
                            localError = null
                        },
                    )
                    Text(text = mode.label, color = colors.primaryText, fontSize = 15.sp)
                }
            }

            AnimatedVisibility(visible = modeDraft == DeviceIdMode.CUSTOM) {
                Column {
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = customDraft,
                        onValueChange = {
                            customDraft = it.filter { ch -> ch in '0'..'9' || ch in 'a'..'f' || ch in 'A'..'F' }.take(16)
                            localError = null
                        },
                        label = { Text("Свой deviceId (16 hex)") },
                        placeholder = { Text("a1b2c3d4e5f60718") },
                        singleLine = true,
                        trailingIcon = {
                            IconButton(onClick = {
                                customDraft = AuthValidators.generateRandomDeviceIdHex()
                                localError = null
                            }) {
                                Icon(Icons.Rounded.Casino, contentDescription = "Сгенерировать", tint = colors.accent)
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = authTextFieldColors(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            localError?.let { err ->
                Spacer(Modifier.height(8.dp))
                Text(text = err, color = colors.destructiveText, fontSize = 13.sp)
            }

            Spacer(Modifier.height(14.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.listBackground)
                    .padding(12.dp),
            ) {
                Text(
                    text = "Профиль: ${ua.deviceName} · ${ua.osVersion}\nВерсия клиента: ${ua.appVersion} (${ua.buildNumber})",
                    color = colors.secondaryText,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                )
            }

            Spacer(Modifier.height(18.dp))
            Button(
                onClick = {
                    val err = onSave(modeDraft, customDraft)
                    if (err != null) localError = err else onDismiss()
                },
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
                modifier = Modifier.fillMaxWidth().height(46.dp),
            ) {
                Text("Сохранить", color = Color.White, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TermsOfServiceSheet(onDismiss: () -> Unit) {
    val colors = LocalMaxColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scrollState = rememberScrollState()
    val progress = if (scrollState.maxValue > 0) {
        (scrollState.value.toFloat() / scrollState.maxValue.toFloat()).coerceIn(0f, 1f)
    } else {
        1f
    }
    val finished = progress >= 0.96f

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surfaceBar,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp)
                .padding(bottom = 22.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Условия использования",
                    color = colors.primaryText,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Закрыть", tint = colors.secondaryText)
                }
            }
            Spacer(Modifier.height(8.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(280.dp)
                    .verticalScroll(scrollState),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "MaxGram — независимый неофициальный клиент для мессенджера MAX. " +
                        "Приложение не связано с разработчиками официального сервиса MAX и Telegram.",
                    color = colors.primaryText,
                    fontSize = 14.5.sp,
                    lineHeight = 20.sp,
                )
                Text(
                    text = "1. Учётная запись и безопасность. Вы используете собственный номер телефона и " +
                        "сессию MAX. Токены и локальная база сообщений хранятся только на вашем устройстве.",
                    color = colors.secondaryText,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                )
                Text(
                    text = "2. Экспериментальные режимы. Включение Web-рукопожатия («Всегда отправлять SMS»), " +
                        "прокси и ручная подмена Device ID могут приводить к сбросу активных сессий или " +
                        "дополнительным проверкам безопасности со стороны сервера.",
                    color = colors.secondaryText,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                )
                Text(
                    text = "3. Приватность и локальные функции. Режим невидимки, сохранение удалённых сообщений " +
                        "и очистка EXIF работают локально. Приложение не передаёт переписку сторонним серверам.",
                    color = colors.secondaryText,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                )
                Text(
                    text = "4. Отказ от гарантий. Поскольку протокол стороннего сервиса может меняться без " +
                        "уведомления, отдельные функции (вход по QR-коду, загрузка контактов и preset-аватары) " +
                        "могут быть временно ограничены.",
                    color = colors.secondaryText,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                )
            }
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(colors.divider),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(colors.accent),
                    )
                }
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .alpha(if (finished) 1f else 0.35f)
                        .clip(CircleShape)
                        .background(colors.accent)
                        .clickable(enabled = finished, onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = "Принять", tint = Color.White)
                }
            }
        }
    }
}

@Composable
fun PhoneConfirmDialog(
    displayPhone: String,
    onEdit: () -> Unit,
    onConfirm: () -> Unit,
) {
    val colors = LocalMaxColors.current
    AlertDialog(
        onDismissRequest = onEdit,
        containerColor = colors.surfaceBar,
        shape = RoundedCornerShape(16.dp),
        title = {
            Text(
                text = "Это правильный номер?",
                color = colors.secondaryText,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Normal,
            )
        },
        text = {
            Text(
                text = displayPhone,
                color = colors.primaryText,
                fontSize = 20.sp,
                fontWeight = FontWeight.Medium,
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("Да", color = colors.accent, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            }
        },
        dismissButton = {
            TextButton(onClick = onEdit) {
                Text("Изменить", color = colors.accent, fontWeight = FontWeight.Medium, fontSize = 15.sp)
            }
        },
    )
}

@Composable
fun ExperimentalSmsWarningDialog(
    onCancel: () -> Unit,
    onAccept: () -> Unit,
) {
    val colors = LocalMaxColors.current
    AlertDialog(
        onDismissRequest = onCancel,
        containerColor = colors.surfaceBar,
        shape = RoundedCornerShape(16.dp),
        title = {
            Text(
                text = "Экспериментальный SMS-вход",
                color = colors.destructiveText,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
            )
        },
        text = {
            Text(
                text = "В этом режиме приложение представляется браузером (deviceType = WEB), " +
                    "чтобы сервер отправил код по SMS вместо push-уведомления. " +
                    "Использование веб-рукопожатия может сбросить текущую проверку или " +
                    "вызвать дополнительные ограничения безопасности.",
                color = colors.primaryText,
                fontSize = 14.sp,
                lineHeight = 20.sp,
            )
        },
        confirmButton = {
            TextButton(onClick = onAccept) {
                Text("Принять", color = colors.accent, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onCancel) {
                Text("Отмена", color = colors.secondaryText, fontWeight = FontWeight.Medium)
            }
        },
    )
}
