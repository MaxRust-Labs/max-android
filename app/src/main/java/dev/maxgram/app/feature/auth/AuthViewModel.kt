package dev.maxgram.app.feature.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import dev.maxgram.app.core.prefs.AppPreferences
import dev.maxgram.app.core.prefs.DeviceIdMode
import dev.maxgram.app.core.prefs.ThemePreset
import dev.maxgram.app.core.rust.MaxRepository
import dev.maxgram.app.core.rust.readableMessage
import dev.maxgram.app.core.rust.uniffi.AuthStateDto
import dev.maxgram.app.core.rust.uniffi.ConnectionStateDto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AuthStep {
    CHECKING,
    INTRO,
    PHONE,
    CODE,
    PASSWORD,
    REGISTER,
    SUCCESS,
}

data class AuthUiState(
    val step: AuthStep = AuthStep.CHECKING,
    val navigationForward: Boolean = true,
    val selectedCountry: AuthCountry = AuthCountries.DEFAULT_RU,
    val nationalDigits: String = "",
    val code: String = "",
    val codeLength: Int = 6,
    val codeErrorSeq: Int = 0,
    val resendSecondsLeft: Int = 0,
    val password: String = "",
    val passwordHint: String? = null,
    val passwordEmail: String? = null,
    val passwordVisible: Boolean = false,
    val passwordErrorSeq: Int = 0,
    val firstName: String = "",
    val lastName: String = "",
    val isLoading: Boolean = false,
    val isVerifiedCheck: Boolean = false,
    val showSlowHint: Boolean = false,
    val error: String? = null,
    val infoToast: String? = null,
    val infoToastSeq: Int = 0,
    val showConfirmPhoneDialog: Boolean = false,
    val alwaysSendSms: Boolean = false,
    val showSmsWarningDialog: Boolean = false,
    val proxyUrl: String = "",
    val deviceIdMode: DeviceIdMode = DeviceIdMode.RANDOM_HEX,
    val customDeviceId: String = "",
    val connectionState: ConnectionStateDto = ConnectionStateDto.Disconnected,
    val connectionDroppedOnStep: Boolean = false,
    val loggedInName: String = "",
    val currentTheme: ThemePreset = ThemePreset.SYSTEM,
    val hasSeenIntro: Boolean = false,
) {
    val formattedNationalPhone: String
        get() = PhoneMaskFormatter.formatNational(nationalDigits, selectedCountry)

    val displayPhone: String
        get() = PhoneMaskFormatter.formatDisplayPhone(selectedCountry, nationalDigits)

    val e164Phone: String
        get() = PhoneMaskFormatter.toE164(selectedCountry, nationalDigits)

    val isPhoneComplete: Boolean
        get() = PhoneMaskFormatter.isComplete(nationalDigits, selectedCountry)

    val isProxyActive: Boolean
        get() = proxyUrl.isNotBlank()

    val isOfflineDuringVerification: Boolean
        get() = connectionDroppedOnStep && step in setOf(AuthStep.CODE, AuthStep.PASSWORD, AuthStep.REGISTER)
}

interface AuthBackend {
    val connectionState: StateFlow<ConnectionStateDto>
    suspend fun hasSavedSession(): Boolean
    suspend fun connectWithSavedSession()
    suspend fun connectForAuth(webHandshake: Boolean): AuthStateDto
    suspend fun requestAuthCode(phone: String, resend: Boolean): AuthStateDto
    suspend fun verifyAuthCode(code: String): AuthStateDto
    suspend fun verifyAuthPassword(password: String): AuthStateDto
    suspend fun confirmRegistration(firstName: String, lastName: String?): AuthStateDto
    suspend fun importSessionJson(json: String)
    suspend fun reconnectNow()
    suspend fun loadHasSeenIntro(): Boolean
    suspend fun markIntroSeen()
    suspend fun loadProxyUrl(): String
    suspend fun saveProxyUrl(url: String)
    suspend fun loadDeviceIdConfig(): Pair<DeviceIdMode, String>
    suspend fun saveDeviceIdConfig(mode: DeviceIdMode, customId: String)
    suspend fun loadTheme(): ThemePreset
    suspend fun saveTheme(preset: ThemePreset)
}

private class RepositoryAuthBackend(
    private val repository: MaxRepository,
    private val preferences: AppPreferences,
) : AuthBackend {
    override val connectionState: StateFlow<ConnectionStateDto> = repository.connectionState

    override suspend fun hasSavedSession(): Boolean = repository.hasSavedSession()
    override suspend fun connectWithSavedSession() = repository.connectWithSavedSession()
    override suspend fun connectForAuth(webHandshake: Boolean): AuthStateDto =
        repository.connectForAuth(webHandshake = webHandshake)
    override suspend fun requestAuthCode(phone: String, resend: Boolean): AuthStateDto =
        repository.requestAuthCode(phone, resend)
    override suspend fun verifyAuthCode(code: String): AuthStateDto = repository.verifyAuthCode(code)
    override suspend fun verifyAuthPassword(password: String): AuthStateDto =
        repository.verifyAuthPassword(password)
    override suspend fun confirmRegistration(firstName: String, lastName: String?): AuthStateDto =
        repository.confirmRegistration(firstName, lastName)
    override suspend fun importSessionJson(json: String) = repository.importSessionJson(json)
    override suspend fun reconnectNow() = repository.reconnectNow()

    override suspend fun loadHasSeenIntro(): Boolean = preferences.settingsFlow.first().hasSeenIntro
    override suspend fun markIntroSeen() = preferences.setHasSeenIntro(true)
    override suspend fun loadProxyUrl(): String = preferences.settingsFlow.first().proxyUrl
    override suspend fun saveProxyUrl(url: String) = preferences.setProxyUrl(url)
    override suspend fun loadDeviceIdConfig(): Pair<DeviceIdMode, String> {
        val s = preferences.settingsFlow.first()
        return s.deviceIdMode to s.customDeviceId
    }
    override suspend fun saveDeviceIdConfig(mode: DeviceIdMode, customId: String) =
        preferences.setDeviceIdConfig(mode, customId)
    override suspend fun loadTheme(): ThemePreset = preferences.settingsFlow.first().theme
    override suspend fun saveTheme(preset: ThemePreset) = preferences.setTheme(preset)
}

class AuthViewModel(
    private val backend: AuthBackend,
    private val onLoginTransitionHold: (Boolean) -> Unit = {},
) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    private var resendJob: Job? = null
    private var slowHintJob: Job? = null
    private var toastJob: Job? = null
    private var wasConnectedForAuth = false

    init {
        viewModelScope.launch {
            backend.connectionState.collect { conn ->
                val isConnected = conn is ConnectionStateDto.Connected
                if (isConnected) wasConnectedForAuth = true
                val currentStep = _uiState.value.step
                val dropped = wasConnectedForAuth &&
                    !isConnected &&
                    currentStep in setOf(AuthStep.CODE, AuthStep.PASSWORD, AuthStep.REGISTER)
                _uiState.update {
                    it.copy(
                        connectionState = conn,
                        connectionDroppedOnStep = if (isConnected) false else dropped || it.connectionDroppedOnStep,
                    )
                }
            }
        }

        viewModelScope.launch {
            val proxyUrl = backend.loadProxyUrl()
            val (deviceMode, customId) = backend.loadDeviceIdConfig()
            val theme = backend.loadTheme()
            val seenIntro = backend.loadHasSeenIntro()
            _uiState.update {
                it.copy(
                    proxyUrl = proxyUrl,
                    deviceIdMode = deviceMode,
                    customDeviceId = customId,
                    currentTheme = theme,
                    hasSeenIntro = seenIntro,
                )
            }
            try {
                if (backend.hasSavedSession()) {
                    _uiState.update { it.copy(isLoading = true, error = null) }
                    onLoginTransitionHold(false)
                    backend.connectWithSavedSession()
                    return@launch
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(error = e.readableMessage()) }
            }
            _uiState.update {
                it.copy(
                    step = if (seenIntro) AuthStep.PHONE else AuthStep.INTRO,
                    isLoading = false,
                    navigationForward = true,
                )
            }
        }
    }

    fun startFromIntro() {
        viewModelScope.launch {
            backend.markIntroSeen()
            _uiState.update {
                it.copy(
                    step = AuthStep.PHONE,
                    hasSeenIntro = true,
                    navigationForward = true,
                    error = null,
                )
            }
        }
    }

    fun backToIntro() {
        cancelTimers()
        _uiState.update {
            it.copy(
                step = AuthStep.INTRO,
                navigationForward = false,
                error = null,
            )
        }
    }

    fun backToPhone() {
        cancelTimers()
        _uiState.update {
            it.copy(
                step = AuthStep.PHONE,
                navigationForward = false,
                code = "",
                password = "",
                passwordVisible = false,
                error = null,
                isLoading = false,
                isVerifiedCheck = false,
                connectionDroppedOnStep = false,
            )
        }
    }

    fun toggleTheme(currentlyDark: Boolean) {
        val next = if (currentlyDark) ThemePreset.DAYLIGHT else ThemePreset.MIDNIGHT
        _uiState.update { it.copy(currentTheme = next) }
        viewModelScope.launch { backend.saveTheme(next) }
    }

    fun onCountrySelected(country: AuthCountry) {
        _uiState.update {
            it.copy(
                selectedCountry = country,
                nationalDigits = PhoneMaskFormatter.clampDigits(it.nationalDigits, country),
                error = null,
            )
        }
    }

    fun onPhoneTextEdited(newFormatted: String) {
        val state = _uiState.value
        val pasted = PhoneMaskFormatter.extractDigits(newFormatted)
        if (newFormatted.trimStart().startsWith('+') || pasted.length > state.selectedCountry.digits &&
            pasted.length > state.nationalDigits.length + 1
        ) {
            pastePhoneText(newFormatted)
            return
        }
        val digits = PhoneMaskFormatter.applyFormattedEdit(
            previousFormatted = state.formattedNationalPhone,
            newFormatted = newFormatted,
            country = state.selectedCountry,
        )
        _uiState.update { it.copy(nationalDigits = digits, error = null) }
    }

    fun appendPhoneDigit(digit: String) {
        val clean = digit.filter(Char::isDigit)
        if (clean.isEmpty()) return
        val state = _uiState.value
        val next = PhoneMaskFormatter.clampDigits(state.nationalDigits + clean, state.selectedCountry)
        if (next != state.nationalDigits) {
            _uiState.update { it.copy(nationalDigits = next, error = null) }
        }
    }

    fun deletePhoneDigit() {
        val state = _uiState.value
        if (state.nationalDigits.isNotEmpty()) {
            _uiState.update { it.copy(nationalDigits = state.nationalDigits.dropLast(1), error = null) }
        }
    }

    fun pastePhoneText(raw: String) {
        val state = _uiState.value
        val (country, digits) = PhoneMaskFormatter.parsePastedPhone(raw, state.selectedCountry)
        _uiState.update {
            it.copy(selectedCountry = country, nationalDigits = digits, error = null)
        }
        showInfoToast("РќРѕРјРµСЂ РІСЃС‚Р°РІР»РµРЅ")
    }

    fun appendCodeDigit(digit: String) {
        val state = _uiState.value
        if (state.isLoading || state.step != AuthStep.CODE) return
        val clean = digit.filter(Char::isDigit)
        if (clean.isEmpty()) return
        val next = (state.code + clean).take(state.codeLength.coerceAtLeast(4))
        _uiState.update { it.copy(code = next, error = null) }
        if (next.length == state.codeLength) {
            verifyCode()
        }
    }

    fun deleteCodeDigit() {
        val state = _uiState.value
        if (state.isLoading || state.code.isEmpty()) return
        _uiState.update { it.copy(code = state.code.dropLast(1), error = null) }
    }

    fun pasteCodeText(raw: String) {
        val digits = raw.filter(Char::isDigit).take(_uiState.value.codeLength.coerceAtLeast(4))
        if (digits.isEmpty()) return
        _uiState.update { it.copy(code = digits, error = null) }
        if (digits.length == _uiState.value.codeLength) {
            verifyCode()
        }
    }

    fun onCodeChanged(v: String) {
        val clean = v.filter(Char::isDigit).take(_uiState.value.codeLength.coerceAtLeast(4))
        _uiState.update { it.copy(code = clean, error = null) }
        if (clean.length == _uiState.value.codeLength && !_uiState.value.isLoading) {
            verifyCode()
        }
    }

    fun onPasswordChanged(v: String) = _uiState.update { it.copy(password = v, error = null) }
    fun togglePasswordVisible() = _uiState.update { it.copy(passwordVisible = !it.passwordVisible) }
    fun onFirstNameChanged(v: String) = _uiState.update { it.copy(firstName = v, error = null) }
    fun onLastNameChanged(v: String) = _uiState.update { it.copy(lastName = v, error = null) }

    fun toggleAlwaysSendSms(enabled: Boolean) {
        if (enabled) {
            _uiState.update { it.copy(showSmsWarningDialog = true) }
        } else {
            _uiState.update { it.copy(alwaysSendSms = false) }
            showInfoToast("РћР±С‹С‡РЅС‹Р№ Android-РІС…РѕРґ РІРѕСЃСЃС‚Р°РЅРѕРІР»РµРЅ")
        }
    }

    fun confirmAlwaysSendSmsWarning() {
        _uiState.update { it.copy(alwaysSendSms = true, showSmsWarningDialog = false) }
        showInfoToast("Р­РєСЃРїРµСЂРёРјРµРЅС‚Р°Р»СЊРЅС‹Р№ SMS-СЂРµР¶РёРј (Web) РІРєР»СЋС‡С‘РЅ")
    }

    fun dismissAlwaysSendSmsWarning() {
        _uiState.update { it.copy(alwaysSendSms = false, showSmsWarningDialog = false) }
    }

    fun requestPhoneConfirmation() {
        val state = _uiState.value
        if (state.isLoading) return
        if (!state.isPhoneComplete) {
            val missing = state.selectedCountry.digits - state.nationalDigits.length
            _uiState.update {
                it.copy(error = "Р’РІРµРґРёС‚Рµ РµС‰С‘ $missing ${pluralDigits(missing)} РЅРѕРјРµСЂР°")
            }
            return
        }
        _uiState.update { it.copy(showConfirmPhoneDialog = true, error = null) }
    }

    fun dismissPhoneConfirmation() {
        _uiState.update { it.copy(showConfirmPhoneDialog = false) }
    }

    fun confirmAndRequestCode() {
        _uiState.update { it.copy(showConfirmPhoneDialog = false) }
        requestCode(resend = false)
    }

    fun requestCode(resend: Boolean = false) {
        val state = _uiState.value
        if (state.isLoading) return
        if (resend && state.resendSecondsLeft > 0) return
        val phone = state.e164Phone
        if (!state.isPhoneComplete && phone.length < 6) {
            _uiState.update { it.copy(error = "РџСЂРѕРІРµСЂСЊС‚Рµ РЅРѕРјРµСЂ С‚РµР»РµС„РѕРЅР°") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null, showSlowHint = false) }
            startSlowHintTimer()
            try {
                if (!resend) {
                    val initState = backend.connectForAuth(webHandshake = state.alwaysSendSms)
                    if (initState is AuthStateDto.NeedsPassword) {
                        stopSlowHintTimer()
                        _uiState.update {
                            it.copy(
                                step = AuthStep.PASSWORD,
                                navigationForward = true,
                                passwordHint = initState.hint,
                                passwordEmail = initState.email,
                                isLoading = false,
                                showSlowHint = false,
                            )
                        }
                        return@launch
                    }
                }
                val res = backend.requestAuthCode(phone, resend)
                applyAuthOutcome(res, isResend = resend)
            } catch (e: Exception) {
                stopSlowHintTimer()
                _uiState.update {
                    it.copy(isLoading = false, showSlowHint = false, error = e.readableMessage())
                }
            }
        }
    }

    fun verifyCode() {
        val state = _uiState.value
        if (state.isLoading) return
        val code = state.code.trim()
        if (code.isEmpty()) {
            _uiState.update {
                it.copy(error = "Р’РІРµРґРёС‚Рµ РєРѕРґ РїРѕРґС‚РІРµСЂР¶РґРµРЅРёСЏ", codeErrorSeq = it.codeErrorSeq + 1)
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null, showSlowHint = false) }
            startSlowHintTimer()
            try {
                onLoginTransitionHold(true)
                val res = backend.verifyAuthCode(code)
                applyAuthOutcome(res, isResend = false)
            } catch (e: Exception) {
                onLoginTransitionHold(false)
                stopSlowHintTimer()
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        showSlowHint = false,
                        code = "",
                        error = e.readableMessage(),
                        codeErrorSeq = it.codeErrorSeq + 1,
                    )
                }
            }
        }
    }

    fun verifyPassword() {
        val state = _uiState.value
        if (state.isLoading) return
        val password = state.password
        if (password.isEmpty()) {
            _uiState.update {
                it.copy(
                    error = "Р’РІРµРґРёС‚Рµ РѕР±Р»Р°С‡РЅС‹Р№ РїР°СЂРѕР»СЊ",
                    passwordErrorSeq = it.passwordErrorSeq + 1
                )
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null, showSlowHint = false) }
            startSlowHintTimer()
            try {
                onLoginTransitionHold(true)
                val res = backend.verifyAuthPassword(password)
                applyAuthOutcome(res, isResend = false)
            } catch (e: Exception) {
                onLoginTransitionHold(false)
                stopSlowHintTimer()
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        showSlowHint = false,
                        error = e.readableMessage(),
                        passwordErrorSeq = it.passwordErrorSeq + 1,
                    )
                }
            }
        }
    }

    fun confirmRegistration() {
        val state = _uiState.value
        if (state.isLoading) return
        val first = state.firstName.trim()
        val last = state.lastName.trim().takeIf { it.isNotEmpty() }
        if (first.isEmpty()) {
            _uiState.update { it.copy(error = "РЈРєР°Р¶РёС‚Рµ РёРјСЏ") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null, showSlowHint = false) }
            startSlowHintTimer()
            try {
                onLoginTransitionHold(true)
                val res = backend.confirmRegistration(first, last)
                applyAuthOutcome(res, isResend = false)
            } catch (e: Exception) {
                onLoginTransitionHold(false)
                stopSlowHintTimer()
                _uiState.update {
                    it.copy(isLoading = false, showSlowHint = false, error = e.readableMessage())
                }
            }
        }
    }

    private fun saveLoginSetting(message: String, save: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                save()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _uiState.update { it.copy(error = message) }
            }
        }
    }

    fun saveProxyConfig(config: ProxyConfig): String? {
        val error = ProxyUrlCodec.validate(config)
        if (error != null) return error
        val url = ProxyUrlCodec.format(config)
        saveLoginSetting("Не удалось сохранить прокси") {
            backend.saveProxyUrl(url)
            _uiState.update { it.copy(proxyUrl = url) }
            showInfoToast(if (url.isBlank()) "РџСЂРѕРєСЃРё РѕС‚РєР»СЋС‡С‘РЅ" else "РџСЂРѕРєСЃРё СЃРѕС…СЂР°РЅС‘РЅ")
        }
        return null
    }

    fun saveDeviceIdConfig(mode: DeviceIdMode, customId: String): String? {
        val clean = customId.trim().lowercase()
        if (mode == DeviceIdMode.CUSTOM) {
            AuthValidators.validateCustomDeviceId(clean)?.let { return it }
        }
        saveLoginSetting("Не удалось сохранить Device ID") {
            backend.saveDeviceIdConfig(mode, clean)
            _uiState.update { it.copy(deviceIdMode = mode, customDeviceId = clean) }
            showInfoToast("РќР°СЃС‚СЂРѕР№РєРё Device ID СЃРѕС…СЂР°РЅРµРЅС‹")
        }
        return null
    }

    fun importSessionJson(json: String) {
        val validated = AuthValidators.validateSessionJson(json)
        validated.onFailure { err ->
            _uiState.update { it.copy(error = err.message ?: "РќРµРІРµСЂРЅС‹Р№ С„РѕСЂРјР°С‚ JSON") }
            return
        }
        val cleanJson = validated.getOrThrow()
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null, showSlowHint = false) }
            startSlowHintTimer()
            try {
                backend.importSessionJson(cleanJson)
                onLoginTransitionHold(false)
                backend.connectWithSavedSession()
            } catch (e: Exception) {
                onLoginTransitionHold(false)
                stopSlowHintTimer()
                _uiState.update {
                    it.copy(
                        step = AuthStep.PHONE,
                        isLoading = false,
                        showSlowHint = false,
                        error = e.readableMessage(),
                    )
                }
            }
        }
    }

    fun retryConnection() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            try {
                backend.reconnectNow()
                _uiState.update { it.copy(isLoading = false, connectionDroppedOnStep = false) }
                showInfoToast("РџРѕРґРєР»СЋС‡РµРЅРёРµ РІРѕСЃСЃС‚Р°РЅРѕРІР»РµРЅРѕ")
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, error = e.readableMessage()) }
            }
        }
    }

    fun showInfoToast(message: String, durationMs: Long = 2800L) {
        toastJob?.cancel()
        _uiState.update { it.copy(infoToast = message, infoToastSeq = it.infoToastSeq + 1) }
        toastJob = viewModelScope.launch {
            delay(durationMs)
            _uiState.update { it.copy(infoToast = null) }
        }
    }

    fun finishSuccessTransition() {
        onLoginTransitionHold(false)
    }

    private fun applyAuthOutcome(res: AuthStateDto, isResend: Boolean) {
        stopSlowHintTimer()
        when (res) {
            is AuthStateDto.ReadyForPhone -> {
                onLoginTransitionHold(false)
                _uiState.update {
                    it.copy(step = AuthStep.PHONE, isLoading = false, showSlowHint = false)
                }
            }

            is AuthStateDto.CodeSent -> {
                onLoginTransitionHold(false)
                val seconds = computeResendSeconds(res.hintDurationMs)
                _uiState.update {
                    it.copy(
                        step = AuthStep.CODE,
                        navigationForward = true,
                        code = if (isResend) "" else it.code,
                        codeLength = res.codeLength.coerceIn(4, 8),
                        isLoading = false,
                        showSlowHint = false,
                        error = null,
                        resendSecondsLeft = seconds,
                    )
                }
                startResendCountdown(seconds)
                if (isResend) showInfoToast("РљРѕРґ РѕС‚РїСЂР°РІР»РµРЅ РїРѕРІС‚РѕСЂРЅРѕ")
            }

            is AuthStateDto.NeedsPassword -> {
                onLoginTransitionHold(false)
                _uiState.update {
                    it.copy(
                        step = AuthStep.PASSWORD,
                        navigationForward = true,
                        passwordHint = res.hint,
                        passwordEmail = res.email,
                        isLoading = false,
                        showSlowHint = false,
                        error = null,
                    )
                }
            }

            is AuthStateDto.NeedsRegistration -> {
                onLoginTransitionHold(false)
                _uiState.update {
                    it.copy(
                        step = AuthStep.REGISTER,
                        navigationForward = true,
                        isLoading = false,
                        showSlowHint = false,
                        error = null,
                    )
                }
            }

            is AuthStateDto.LoggedIn -> {
                cancelTimers()
                _uiState.update {
                    it.copy(
                        step = AuthStep.SUCCESS,
                        navigationForward = true,
                        isLoading = false,
                        isVerifiedCheck = true,
                        showSlowHint = false,
                        error = null,
                        loggedInName = res.displayName.ifBlank { it.firstName.ifBlank { "MaxGram" } },
                    )
                }
            }
        }
    }

    private fun startResendCountdown(initialSeconds: Int) {
        resendJob?.cancel()
        if (initialSeconds <= 0) return
        resendJob = viewModelScope.launch {
            var remaining = initialSeconds
            while (remaining > 0) {
                delay(1_000L)
                remaining -= 1
                _uiState.update { it.copy(resendSecondsLeft = remaining) }
            }
        }
    }

    private fun startSlowHintTimer() {
        slowHintJob?.cancel()
        slowHintJob = viewModelScope.launch {
            delay(4_000L)
            if (_uiState.value.isLoading) {
                _uiState.update { it.copy(showSlowHint = true) }
            }
        }
    }

    private fun stopSlowHintTimer() {
        slowHintJob?.cancel()
        slowHintJob = null
    }

    private fun cancelTimers() {
        resendJob?.cancel()
        slowHintJob?.cancel()
        resendJob = null
        slowHintJob = null
    }

    override fun onCleared() {
        cancelTimers()
        toastJob?.cancel()
        super.onCleared()
    }

    class Factory(
        private val repository: MaxRepository,
        private val preferences: AppPreferences,
        private val onLoginTransitionHold: (Boolean) -> Unit = {},
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AuthViewModel(
                backend = RepositoryAuthBackend(repository, preferences),
                onLoginTransitionHold = onLoginTransitionHold,
            ) as T
        }
    }

    companion object {
        fun computeResendSeconds(hintDurationMs: Long): Int = when {
            hintDurationMs <= 0L -> 60
            hintDurationMs < 1_000L -> hintDurationMs.toInt().coerceIn(15, 300)
            else -> (hintDurationMs / 1_000L).toInt().coerceIn(15, 300)
        }

        private fun pluralDigits(n: Int): String = when {
            n % 100 in 11..14 -> "С†РёС„СЂ"
            n % 10 == 1 -> "С†РёС„СЂСѓ"
            n % 10 in 2..4 -> "С†РёС„СЂС‹"
            else -> "С†РёС„СЂ"
        }
    }
}
