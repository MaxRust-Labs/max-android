package dev.maxgram.app.feature.auth

import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MarkEmailRead
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.maxgram.app.feature.auth.ui.CountryPickerOverlay
import dev.maxgram.app.feature.auth.ui.DeviceIdSheet
import dev.maxgram.app.feature.auth.ui.ExperimentalSmsWarningDialog
import dev.maxgram.app.feature.auth.ui.PhoneConfirmDialog
import dev.maxgram.app.feature.auth.ui.ProxySettingsSheet
import dev.maxgram.app.feature.auth.ui.SessionImportSheet
import dev.maxgram.app.feature.auth.ui.TelegramAnimatedVisibilityIcon
import dev.maxgram.app.feature.auth.ui.TelegramCodeInputRow
import dev.maxgram.app.feature.auth.ui.TelegramInfoToastPill
import dev.maxgram.app.feature.auth.ui.TelegramIntroPage
import dev.maxgram.app.feature.auth.ui.TelegramOutlineField
import dev.maxgram.app.feature.auth.ui.TelegramPhoneKeypad
import dev.maxgram.app.feature.auth.ui.TelegramTransformLoginFab
import dev.maxgram.app.feature.auth.ui.TermsOfServiceSheet
import dev.maxgram.app.feature.auth.ui.rememberReducedMotion
import dev.maxgram.app.ui.theme.LocalMaxColors
import dev.maxgram.app.ui.theme.MaxMotion
import kotlinx.coroutines.delay

@Composable
fun AuthScreen(viewModel: AuthViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = LocalMaxColors.current
    val context = LocalContext.current
    val reducedMotion = rememberReducedMotion()

    var showCountryPicker by remember { mutableStateOf(false) }
    var showProxySheet by remember { mutableStateOf(false) }
    var showImportSheet by remember { mutableStateOf(false) }
    var showDeviceIdSheet by remember { mutableStateOf(false) }
    var showTosSheet by remember { mutableStateOf(false) }
    var showForgotPasswordDialog by remember { mutableStateOf(false) }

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

    BackHandler(enabled = showCountryPicker) { showCountryPicker = false }
    BackHandler(
        enabled = !showCountryPicker && state.step in setOf(AuthStep.CODE, AuthStep.PASSWORD, AuthStep.REGISTER)
    ) {
        viewModel.backToPhone()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.listBackground),
    ) {
        AnimatedContent(
            targetState = state.step,
            transitionSpec = {
                if (reducedMotion) {
                    fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                } else {
                    val forward = targetState.ordinal >= initialState.ordinal
                    val slideDir = if (forward) 1 else -1
                    (
                        slideInHorizontally(
                            animationSpec = tween(250, easing = MaxMotion.EaseOutQuintEasing),
                            initialOffsetX = { full -> slideDir * full / 4 },
                        ) + fadeIn(tween(200))
                        ) togetherWith (
                        slideOutHorizontally(
                            animationSpec = tween(220, easing = MaxMotion.EaseOutEasing),
                            targetOffsetX = { full -> -slideDir * full / 5 },
                        ) + fadeOut(tween(150))
                        )
                }
            },
            label = "auth_step_transition",
        ) { step ->
            when (step) {
                AuthStep.CHECKING -> CheckingStep()

                AuthStep.INTRO -> TelegramIntroPage(
                    onStartClick = viewModel::startFromIntro,
                    onToggleTheme = { viewModel.toggleTheme(currentlyDark = colors.isDark) },
                    reducedMotion = reducedMotion,
                )

                AuthStep.PHONE -> PhoneStep(
                    state = state,
                    reducedMotion = reducedMotion,
                    onBackToIntro = viewModel::backToIntro,
                    onOpenCountryPicker = { showCountryPicker = true },
                    onDigit = viewModel::appendPhoneDigit,
                    onBackspace = viewModel::deletePhoneDigit,
                    onPastePhone = {
                        readClipboardText(context)?.let(viewModel::pastePhoneText)
                            ?: viewModel.showInfoToast("Буфер обмена пуст")
                    },
                    onSubmit = viewModel::requestPhoneConfirmation,
                    onToggleAlwaysSms = viewModel::toggleAlwaysSendSms,
                    onOpenProxy = { showProxySheet = true },
                    onOpenImport = { showImportSheet = true },
                    onOpenDeviceId = { showDeviceIdSheet = true },
                    onOpenTos = { showTosSheet = true },
                    onDisabledStubClick = { label -> viewModel.showInfoToast("$label — скоро") },
                )

                AuthStep.CODE -> CodeStep(
                    state = state,
                    reducedMotion = reducedMotion,
                    onBack = viewModel::backToPhone,
                    onDigit = viewModel::appendCodeDigit,
                    onBackspace = viewModel::deleteCodeDigit,
                    onPasteCode = {
                        readClipboardText(context)?.let(viewModel::pasteCodeText)
                            ?: viewModel.showInfoToast("Буфер обмена пуст")
                    },
                    onSubmit = viewModel::verifyCode,
                    onResend = { viewModel.requestCode(resend = true) },
                    onRetryConnection = viewModel::retryConnection,
                )

                AuthStep.PASSWORD -> PasswordStep(
                    state = state,
                    reducedMotion = reducedMotion,
                    onBack = viewModel::backToPhone,
                    onPasswordChanged = viewModel::onPasswordChanged,
                    onToggleVisible = viewModel::togglePasswordVisible,
                    onForgotPassword = { showForgotPasswordDialog = true },
                    onSubmit = viewModel::verifyPassword,
                    onRetryConnection = viewModel::retryConnection,
                )

                AuthStep.REGISTER -> RegisterStep(
                    state = state,
                    reducedMotion = reducedMotion,
                    onBack = viewModel::backToPhone,
                    onFirstNameChanged = viewModel::onFirstNameChanged,
                    onLastNameChanged = viewModel::onLastNameChanged,
                    onSubmit = viewModel::confirmRegistration,
                )

                AuthStep.SUCCESS -> SuccessStep(
                    displayName = state.loggedInName,
                    reducedMotion = reducedMotion,
                    onFinished = viewModel::finishSuccessTransition,
                )
            }
        }

        // Slide-in country picker overlay
        AnimatedVisibility(
            visible = showCountryPicker,
            enter = if (reducedMotion) {
                fadeIn(tween(0))
            } else {
                slideInHorizontally(
                    animationSpec = tween(240, easing = MaxMotion.EaseOutQuintEasing),
                    initialOffsetX = { it },
                )
            },
            exit = if (reducedMotion) {
                fadeOut(tween(0))
            } else {
                slideOutHorizontally(
                    animationSpec = tween(200, easing = MaxMotion.EaseOutEasing),
                    targetOffsetX = { it },
                )
            },
        ) {
            CountryPickerOverlay(
                selectedCountry = state.selectedCountry,
                onSelect = { country ->
                    viewModel.onCountrySelected(country)
                    showCountryPicker = false
                },
                onDismiss = { showCountryPicker = false },
            )
        }
    }

    if (state.showConfirmPhoneDialog) {
        PhoneConfirmDialog(
            displayPhone = state.displayPhone,
            onEdit = viewModel::dismissPhoneConfirmation,
            onConfirm = viewModel::confirmAndRequestCode,
        )
    }

    if (state.showSmsWarningDialog) {
        ExperimentalSmsWarningDialog(
            onCancel = viewModel::dismissAlwaysSendSmsWarning,
            onAccept = viewModel::confirmAlwaysSendSmsWarning,
        )
    }

    if (showProxySheet) {
        ProxySettingsSheet(
            currentProxyUrl = state.proxyUrl,
            onSave = viewModel::saveProxyConfig,
            onDismiss = { showProxySheet = false },
        )
    }

    if (showImportSheet) {
        SessionImportSheet(
            onPickFile = { sessionPicker.launch(arrayOf("application/json", "*/*")) },
            onImportJson = viewModel::importSessionJson,
            onDismiss = { showImportSheet = false },
        )
    }

    if (showDeviceIdSheet) {
        DeviceIdSheet(
            currentMode = state.deviceIdMode,
            currentCustomId = state.customDeviceId,
            onSave = viewModel::saveDeviceIdConfig,
            onDismiss = { showDeviceIdSheet = false },
        )
    }

    if (showTosSheet) {
        TermsOfServiceSheet(onDismiss = { showTosSheet = false })
    }

    if (showForgotPasswordDialog) {
        val maskedEmail = state.passwordEmail?.takeIf { it.isNotBlank() }
        AlertDialog(
            onDismissRequest = { showForgotPasswordDialog = false },
            containerColor = colors.surfaceBar,
            shape = RoundedCornerShape(16.dp),
            title = { Text("Восстановление пароля", color = colors.primaryText, fontWeight = FontWeight.SemiBold) },
            text = {
                Text(
                    text = if (maskedEmail != null) {
                        "К аккаунту привязана почта $maskedEmail. Сброс пароля внутри MaxGram появится в " +
                            "следующих обновлениях — пока можно сбросить его в официальном клиенте MAX."
                    } else {
                        "Сброс облачного пароля пока недоступен в MaxGram. Используйте официальный клиент MAX или обратитесь в поддержку."
                    },
                    color = colors.secondaryText,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                )
            },
            confirmButton = {
                TextButton(onClick = { showForgotPasswordDialog = false }) {
                    Text("Понятно", color = colors.accent, fontWeight = FontWeight.Medium)
                }
            },
        )
    }
}

@Composable
private fun CheckingStep() {
    val colors = LocalMaxColors.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.listBackground)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(color = colors.accent, strokeWidth = 2.5.dp)
            Spacer(Modifier.height(16.dp))
            Text(
                text = "Подключение к MAX…",
                color = colors.primaryText,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PhoneStep(
    state: AuthUiState,
    reducedMotion: Boolean,
    onBackToIntro: () -> Unit,
    onOpenCountryPicker: () -> Unit,
    onDigit: (String) -> Unit,
    onBackspace: () -> Unit,
    onPastePhone: () -> Unit,
    onSubmit: () -> Unit,
    onToggleAlwaysSms: (Boolean) -> Unit,
    onOpenProxy: () -> Unit,
    onOpenImport: () -> Unit,
    onOpenDeviceId: () -> Unit,
    onOpenTos: () -> Unit,
    onDisabledStubClick: (String) -> Unit,
) {
    val colors = LocalMaxColors.current
    var menuExpanded by remember { mutableStateOf(false) }

    val cursorAlpha = if (reducedMotion) {
        1f
    } else {
        val inf = rememberInfiniteTransition(label = "phone_cursor")
        val a by inf.animateFloat(
            initialValue = 1f,
            targetValue = 0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 520, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "cursor_blink",
        )
        a
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.listBackground)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        // Top bar matching TG LoginActivity (back button + overflow ⋮ menu)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconButton(onClick = onBackToIntro) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "К обзору функций",
                    tint = colors.secondaryText,
                )
            }
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Дополнительные настройки",
                        tint = colors.primaryText,
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    shape = RoundedCornerShape(14.dp),
                    containerColor = colors.surfaceBar,
                ) {
                    DropdownMenuItem(
                        leadingIcon = {
                            Icon(
                                Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = if (state.isProxyActive) colors.e2eeAccent else colors.primaryText,
                            )
                        },
                        text = {
                            Text(
                                text = if (state.isProxyActive) "Настройки прокси (активен)" else "Настройки прокси",
                                color = colors.primaryText,
                                fontSize = 15.sp,
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onOpenProxy()
                        },
                    )
                    DropdownMenuItem(
                        leadingIcon = {
                            Icon(Icons.Rounded.FileOpen, contentDescription = null, tint = colors.primaryText)
                        },
                        text = { Text("Импорт сессии / JSON", color = colors.primaryText, fontSize = 15.sp) },
                        onClick = {
                            menuExpanded = false
                            onOpenImport()
                        },
                    )
                    DropdownMenuItem(
                        leadingIcon = {
                            Icon(Icons.Rounded.Smartphone, contentDescription = null, tint = colors.primaryText)
                        },
                        text = { Text("Device ID и устройство", color = colors.primaryText, fontSize = 15.sp) },
                        onClick = {
                            menuExpanded = false
                            onOpenDeviceId()
                        },
                    )
                    // Disabled stubs matching screenshot 1 & approved plan #2
                    DropdownMenuItem(
                        leadingIcon = {
                            Icon(
                                Icons.Rounded.QrCode2,
                                contentDescription = null,
                                tint = colors.secondaryText.copy(alpha = 0.55f),
                            )
                        },
                        text = {
                            Text(
                                text = "Вход по QR-коду (скоро)",
                                color = colors.secondaryText.copy(alpha = 0.65f),
                                fontSize = 15.sp,
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onDisabledStubClick("Вход по QR-коду")
                        },
                    )
                    DropdownMenuItem(
                        leadingIcon = {
                            Icon(
                                Icons.Rounded.QrCodeScanner,
                                contentDescription = null,
                                tint = colors.secondaryText.copy(alpha = 0.55f),
                            )
                        },
                        text = {
                            Text(
                                text = "Сканировать QR-код (скоро)",
                                color = colors.secondaryText.copy(alpha = 0.65f),
                                fontSize = 15.sp,
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onDisabledStubClick("Сканирование QR-кода")
                        },
                    )
                    DropdownMenuItem(
                        leadingIcon = {
                            Icon(Icons.Rounded.Description, contentDescription = null, tint = colors.primaryText)
                        },
                        text = { Text("Условия использования", color = colors.primaryText, fontSize = 15.sp) },
                        onClick = {
                            menuExpanded = false
                            onOpenTos()
                        },
                    )
                }
            }
        }

        // Main scrollable content above numeric keypad
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp)
                    .padding(top = 14.dp, bottom = 84.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "Номер телефона",
                    color = colors.primaryText,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Проверьте код страны и введите свой номер телефона.",
                    color = colors.secondaryText,
                    fontSize = 14.5.sp,
                    lineHeight = 20.sp,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(26.dp))

                // Country selector (OutlineTextContainerView geometry)
                TelegramOutlineField(
                    label = "Страна",
                    focused = false,
                    onClick = onOpenCountryPicker,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(text = state.selectedCountry.flagEmoji, fontSize = 20.sp)
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = state.selectedCountry.nameRu,
                            color = colors.primaryText,
                            fontSize = 16.5.sp,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = colors.secondaryText,
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                // Split phone input (+code | formatted number) with long-press paste
                TelegramOutlineField(
                    label = "Номер телефона",
                    focused = true,
                    isError = state.error != null,
                    modifier = Modifier.combinedClickable(
                        onClick = {},
                        onLongClick = onPastePhone,
                    ),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = state.selectedCountry.dialCode,
                            color = colors.primaryText,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier
                                .clickable(onClick = onOpenCountryPicker)
                                .padding(end = 12.dp),
                        )
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(24.dp)
                                .background(colors.secondaryText.copy(alpha = 0.35f)),
                        )
                        Spacer(Modifier.width(14.dp))
                        val formatted = state.formattedNationalPhone
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f),
                        ) {
                            if (formatted.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .width(2.dp)
                                        .height(21.dp)
                                        .alpha(cursorAlpha)
                                        .background(colors.accent),
                                )
                                Spacer(Modifier.width(2.dp))
                                Text(
                                    text = state.selectedCountry.maskHint,
                                    color = colors.secondaryText.copy(alpha = 0.45f),
                                    fontSize = 17.sp,
                                    letterSpacing = 0.4.sp,
                                )
                            } else {
                                Text(
                                    text = formatted,
                                    color = colors.primaryText,
                                    fontSize = 17.sp,
                                    letterSpacing = 0.4.sp,
                                )
                                Spacer(Modifier.width(1.5.dp))
                                Box(
                                    modifier = Modifier
                                        .width(2.dp)
                                        .height(21.dp)
                                        .alpha(cursorAlpha)
                                        .background(colors.accent),
                                )
                            }
                        }
                        IconButton(
                            onClick = onPastePhone,
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentPaste,
                                contentDescription = "Вставить номер из буфера",
                                tint = colors.secondaryText.copy(alpha = 0.72f),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Disabled Sync contacts stub matching screenshots 8/9 & approved plan #2
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onDisabledStubClick("Синхронизация контактов") }
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(modifier = Modifier.size(28.dp), contentAlignment = Alignment.Center) {
                        Checkbox(
                            checked = false,
                            onCheckedChange = null,
                            enabled = false,
                            colors = CheckboxDefaults.colors(
                                disabledUncheckedColor = colors.secondaryText.copy(alpha = 0.45f),
                            ),
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Синхронизировать контакты",
                        color = colors.secondaryText.copy(alpha = 0.68f),
                        fontSize = 14.5.sp,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "Скоро",
                        color = colors.secondaryText.copy(alpha = 0.6f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }

                // Experimental Komet "Always send SMS" web handshake checkbox with warning dialog
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onToggleAlwaysSms(!state.alwaysSendSms) }
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(modifier = Modifier.size(28.dp), contentAlignment = Alignment.Center) {
                        Checkbox(
                            checked = state.alwaysSendSms,
                            onCheckedChange = null,
                            colors = CheckboxDefaults.colors(
                                checkedColor = colors.accent,
                                uncheckedColor = colors.secondaryText,
                                checkmarkColor = Color.White,
                            ),
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Всегда отправлять SMS (Web)",
                        color = colors.primaryText,
                        fontSize = 14.5.sp,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        imageVector = Icons.Rounded.Sms,
                        contentDescription = null,
                        tint = if (state.alwaysSendSms) colors.accent else colors.secondaryText.copy(alpha = 0.6f),
                        modifier = Modifier.size(17.dp),
                    )
                }

                AnimatedVisibility(visible = state.error != null) {
                    Text(
                        text = state.error.orEmpty(),
                        color = colors.destructiveText,
                        fontSize = 13.5.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                    )
                }
            }

            // Floating Toast Pill above keypad (screenshot 9)
            val toastText = when {
                state.infoToast != null -> state.infoToast
                state.showSlowHint -> "Подключение занимает больше обычного. Проверьте сеть или прокси…"
                else -> null
            }
            TelegramInfoToastPill(
                visible = toastText != null,
                text = toastText.orEmpty(),
                icon = if (state.showSlowHint && state.infoToast == null) Icons.Rounded.Info else Icons.Rounded.Group,
                reducedMotion = reducedMotion,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 16.dp, end = 86.dp, bottom = 10.dp),
            )

            // Circular TransformableLoginButtonView FAB (arrow -> spinning arc/dot)
            TelegramTransformLoginFab(
                enabled = state.isPhoneComplete,
                isLoading = state.isLoading,
                isCheckmark = state.isVerifiedCheck,
                reducedMotion = reducedMotion,
                onClick = onSubmit,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = 10.dp),
            )
        }

        // Exact Telegram CustomPhoneKeyboardView
        TelegramPhoneKeypad(
            onDigit = onDigit,
            onBackspace = onBackspace,
        )
    }
}

@Composable
private fun CodeStep(
    state: AuthUiState,
    reducedMotion: Boolean,
    onBack: () -> Unit,
    onDigit: (String) -> Unit,
    onBackspace: () -> Unit,
    onPasteCode: () -> Unit,
    onSubmit: () -> Unit,
    onResend: () -> Unit,
    onRetryConnection: () -> Unit,
) {
    val colors = LocalMaxColors.current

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
                .height(48.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack, enabled = !state.isLoading) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Изменить номер",
                    tint = colors.primaryText,
                )
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp)
                    .padding(top = 10.dp, bottom = 84.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(68.dp)
                        .clip(CircleShape)
                        .background(colors.accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MarkEmailRead,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(34.dp),
                    )
                }
                Spacer(Modifier.height(18.dp))
                Text(
                    text = "Введите код",
                    color = colors.primaryText,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Мы отправили код из ${state.codeLength} цифр на\n${state.displayPhone}",
                    color = colors.secondaryText,
                    fontSize = 14.5.sp,
                    lineHeight = 20.sp,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(26.dp))

                TelegramCodeInputRow(
                    code = state.code,
                    codeLength = state.codeLength,
                    isError = state.error != null,
                    errorSeq = state.codeErrorSeq,
                    reducedMotion = reducedMotion,
                )

                Spacer(Modifier.height(14.dp))
                TextButton(onClick = onPasteCode, enabled = !state.isLoading) {
                    Icon(
                        Icons.Rounded.ContentPaste,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Вставить код из буфера", color = colors.accent, fontSize = 14.sp)
                }

                Spacer(Modifier.height(4.dp))
                if (state.resendSecondsLeft > 0) {
                    Text(
                        text = "Повторная отправка через ${formatMmSs(state.resendSecondsLeft)}",
                        color = colors.secondaryText,
                        fontSize = 14.sp,
                    )
                } else {
                    TextButton(onClick = onResend, enabled = !state.isLoading) {
                        Text(
                            "Отправить код повторно",
                            color = colors.accent,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                AnimatedVisibility(visible = state.isOfflineDuringVerification) {
                    Row(
                        modifier = Modifier
                            .padding(top = 10.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.destructiveText.copy(alpha = 0.14f))
                            .clickable(onClick = onRetryConnection)
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            Icons.Rounded.WifiOff,
                            contentDescription = null,
                            tint = colors.destructiveText,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Соединение потеряно. Нажмите для повтора",
                            color = colors.destructiveText,
                            fontSize = 13.sp,
                        )
                    }
                }

                AnimatedVisibility(visible = state.error != null) {
                    Text(
                        text = state.error.orEmpty(),
                        color = colors.destructiveText,
                        fontSize = 13.5.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 10.dp),
                    )
                }
            }

            val toastText = when {
                state.infoToast != null -> state.infoToast
                state.showSlowHint -> "Проверяем код на сервере MAX…"
                else -> null
            }
            TelegramInfoToastPill(
                visible = toastText != null,
                text = toastText.orEmpty(),
                icon = Icons.Rounded.Info,
                reducedMotion = reducedMotion,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 16.dp, end = 86.dp, bottom = 10.dp),
            )

            TelegramTransformLoginFab(
                enabled = state.code.length == state.codeLength,
                isLoading = state.isLoading,
                isCheckmark = state.isVerifiedCheck,
                reducedMotion = reducedMotion,
                onClick = onSubmit,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = 10.dp),
            )
        }

        TelegramPhoneKeypad(
            onDigit = onDigit,
            onBackspace = onBackspace,
        )
    }
}

@Composable
private fun PasswordStep(
    state: AuthUiState,
    reducedMotion: Boolean,
    onBack: () -> Unit,
    onPasswordChanged: (String) -> Unit,
    onToggleVisible: () -> Unit,
    onForgotPassword: () -> Unit,
    onSubmit: () -> Unit,
    onRetryConnection: () -> Unit,
) {
    val colors = LocalMaxColors.current
    val shakeX = remember { Animatable(0f) }

    LaunchedEffect(state.passwordErrorSeq) {
        if (state.passwordErrorSeq > 0 && !reducedMotion) {
            listOf(-10f, 10f, -7f, 7f, -4f, 0f).forEach { target ->
                shakeX.animateTo(target, tween(60))
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.listBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        IconButton(
            onClick = onBack,
            enabled = !state.isLoading,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(4.dp),
        ) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Назад", tint = colors.primaryText)
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(top = 80.dp, bottom = 96.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(colors.accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(34.dp)
                )
            }
            Spacer(Modifier.height(20.dp))
            Text(
                text = "Облачный пароль",
                color = colors.primaryText,
                fontSize = 22.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(8.dp))
            val subtitle = buildString {
                append("Ваш аккаунт защищён дополнительным паролем.")
                if (!state.passwordHint.isNullOrBlank()) {
                    append("\nПодсказка: ${state.passwordHint}")
                }
                if (!state.passwordEmail.isNullOrBlank()) {
                    append("\nПочта восстановления: ${state.passwordEmail}")
                }
            }
            Text(
                text = subtitle,
                color = colors.secondaryText,
                fontSize = 14.5.sp,
                lineHeight = 20.sp,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(26.dp))

            OutlinedTextField(
                value = state.password,
                onValueChange = onPasswordChanged,
                label = { Text("Пароль") },
                singleLine = true,
                enabled = !state.isLoading,
                isError = state.error != null,
                visualTransformation = if (state.passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onSubmit() }),
                trailingIcon = {
                    IconButton(onClick = onToggleVisible) {
                        TelegramAnimatedVisibilityIcon(
                            visible = state.passwordVisible,
                            tint = colors.secondaryText,
                        )
                    }
                },
                shape = RoundedCornerShape(10.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = colors.accent,
                    unfocusedBorderColor = colors.secondaryText.copy(alpha = 0.42f),
                    focusedLabelColor = colors.accent,
                    unfocusedLabelColor = colors.secondaryText,
                    focusedTextColor = colors.primaryText,
                    unfocusedTextColor = colors.primaryText,
                    cursorColor = colors.accent,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .offset(x = shakeX.value.dp),
            )

            Spacer(Modifier.height(6.dp))
            TextButton(onClick = onForgotPassword, enabled = !state.isLoading) {
                Text("Забыли пароль?", color = colors.accent, fontSize = 14.sp)
            }

            if (state.isOfflineDuringVerification) {
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = onRetryConnection) {
                    Icon(
                        Icons.Rounded.WifiOff,
                        contentDescription = null,
                        tint = colors.destructiveText,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Нет соединения. Повторить", color = colors.destructiveText, fontSize = 13.5.sp)
                }
            }

            AnimatedVisibility(visible = state.error != null) {
                Text(
                    text = state.error.orEmpty(),
                    color = colors.destructiveText,
                    fontSize = 13.5.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }

        if (state.showSlowHint) {
            TelegramInfoToastPill(
                visible = true,
                text = "Проверяем пароль, это может занять пару секунд…",
                icon = Icons.Rounded.Info,
                reducedMotion = reducedMotion,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 16.dp, end = 86.dp, bottom = 16.dp),
            )
        }

        TelegramTransformLoginFab(
            enabled = state.password.isNotEmpty(),
            isLoading = state.isLoading,
            isCheckmark = state.isVerifiedCheck,
            reducedMotion = reducedMotion,
            onClick = onSubmit,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 16.dp),
        )
    }
}

@Composable
private fun RegisterStep(
    state: AuthUiState,
    reducedMotion: Boolean,
    onBack: () -> Unit,
    onFirstNameChanged: (String) -> Unit,
    onLastNameChanged: (String) -> Unit,
    onSubmit: () -> Unit,
) {
    val colors = LocalMaxColors.current
    val initials = buildString {
        state.firstName.trim().firstOrNull()?.uppercaseChar()?.let(::append)
        state.lastName.trim().firstOrNull()?.uppercaseChar()?.let(::append)
    }.ifEmpty { "?" }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.listBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        IconButton(
            onClick = onBack,
            enabled = !state.isLoading,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(4.dp),
        ) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Назад", tint = colors.primaryText)
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(top = 72.dp, bottom = 96.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(listOf(Color(0xFF4AB7FF), colors.accent)),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = initials,
                    color = Color.White,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Spacer(Modifier.height(18.dp))
            Text(
                text = "Ваш профиль",
                color = colors.primaryText,
                fontSize = 22.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Укажите имя, которое будут видеть собеседники.",
                color = colors.secondaryText,
                fontSize = 14.5.sp,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(26.dp))

            val fieldColors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = colors.accent,
                unfocusedBorderColor = colors.secondaryText.copy(alpha = 0.42f),
                focusedLabelColor = colors.accent,
                unfocusedLabelColor = colors.secondaryText,
                focusedTextColor = colors.primaryText,
                unfocusedTextColor = colors.primaryText,
                cursorColor = colors.accent,
            )

            OutlinedTextField(
                value = state.firstName,
                onValueChange = onFirstNameChanged,
                label = { Text("Имя") },
                singleLine = true,
                enabled = !state.isLoading,
                shape = RoundedCornerShape(10.dp),
                colors = fieldColors,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = state.lastName,
                onValueChange = onLastNameChanged,
                label = { Text("Фамилия (необязательно)") },
                singleLine = true,
                enabled = !state.isLoading,
                shape = RoundedCornerShape(10.dp),
                colors = fieldColors,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onSubmit() }),
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(10.dp))
            Text(
                text = "Фото профиля можно будет установить позже в настройках.",
                color = colors.secondaryText.copy(alpha = 0.72f),
                fontSize = 12.5.sp,
                textAlign = TextAlign.Center,
            )

            AnimatedVisibility(visible = state.error != null) {
                Text(
                    text = state.error.orEmpty(),
                    color = colors.destructiveText,
                    fontSize = 13.5.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
        }

        TelegramTransformLoginFab(
            enabled = state.firstName.trim().isNotEmpty(),
            isLoading = state.isLoading,
            isCheckmark = state.isVerifiedCheck,
            reducedMotion = reducedMotion,
            onClick = onSubmit,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 16.dp),
        )
    }
}

@Composable
private fun SuccessStep(
    displayName: String,
    reducedMotion: Boolean,
    onFinished: () -> Unit,
) {
    val colors = LocalMaxColors.current
    var started by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (started || reducedMotion) 1f else 0.55f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 360f),
        label = "success_scale",
    )

    LaunchedEffect(Unit) {
        started = true
        delay(if (reducedMotion) 0L else 850L)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.listBackground)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        ) {
            Box(
                modifier = Modifier
                    .size(88.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF34C759)),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.size(44.dp)) {
                    val path = Path().apply {
                        moveTo(size.width * 0.16f, size.height * 0.52f)
                        lineTo(size.width * 0.40f, size.height * 0.76f)
                        lineTo(size.width * 0.84f, size.height * 0.28f)
                    }
                    drawPath(
                        path = path,
                        color = Color.White,
                        style = Stroke(width = 4.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                }
            }
            Spacer(Modifier.height(20.dp))
            Text(
                text = "Добро пожаловать,",
                color = colors.secondaryText,
                fontSize = 15.sp,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = displayName.ifBlank { "MaxGram" },
                color = colors.primaryText,
                fontSize = 24.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )
        }
    }
}

private fun formatMmSs(totalSeconds: Int): String {
    val safe = totalSeconds.coerceAtLeast(0)
    val mins = safe / 60
    val secs = safe % 60
    return "%02d:%02d".format(mins, secs)
}

private fun readClipboardText(context: Context): String? {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return null
    val item = clipboard.primaryClip?.getItemAt(0) ?: return null
    return item.coerceToText(context)?.toString()?.trim()?.takeIf { it.isNotEmpty() }
}
