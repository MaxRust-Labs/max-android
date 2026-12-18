package dev.maxgram.app.feature.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import dev.maxgram.app.core.prefs.AppPreferences
import dev.maxgram.app.core.prefs.DeviceIdMode
import dev.maxgram.app.core.rust.MaxRepository
import dev.maxgram.app.core.rust.readableMessage
import dev.maxgram.app.core.rust.uniffi.AuthStateDto
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AuthStep {
    CHECKING,
    PHONE,
    CODE,
    PASSWORD,
    REGISTER,
}

data class AuthUiState(
    val step: AuthStep = AuthStep.CHECKING,
    val phone: String = "+7",
    val code: String = "",
    val codeLength: Int = 6,
    val password: String = "",
    val passwordHint: String? = null,
    val firstName: String = "",
    val lastName: String = "",
    val isLoading: Boolean = false,
    val error: String? = null,
    val proxyUrl: String = "",
    val deviceIdMode: DeviceIdMode = DeviceIdMode.RANDOM_HEX,
    val customDeviceId: String = "",
)

class AuthViewModel(
    private val repository: MaxRepository,
    private val preferences: AppPreferences,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val s = repository.settings.value
            _uiState.update {
                it.copy(
                    proxyUrl = s.proxyUrl,
                    deviceIdMode = s.deviceIdMode,
                    customDeviceId = s.customDeviceId,
                )
            }
            try {
                if (repository.hasSavedSession()) {
                    _uiState.update { it.copy(isLoading = true, error = null) }
                    repository.connectWithSavedSession()
                    return@launch
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(error = e.readableMessage()) }
            }
            _uiState.update { it.copy(step = AuthStep.PHONE, isLoading = false) }
        }
    }

    fun onPhoneChanged(v: String) = _uiState.update { it.copy(phone = v, error = null) }
    fun onCodeChanged(v: String) = _uiState.update { it.copy(code = v, error = null) }
    fun onPasswordChanged(v: String) = _uiState.update { it.copy(password = v, error = null) }
    fun onFirstNameChanged(v: String) = _uiState.update { it.copy(firstName = v, error = null) }
    fun onLastNameChanged(v: String) = _uiState.update { it.copy(lastName = v, error = null) }

    fun saveProxy(url: String) {
        viewModelScope.launch {
            preferences.setProxyUrl(url)
            _uiState.update { it.copy(proxyUrl = url.trim()) }
        }
    }

    fun saveDeviceIdConfig(mode: DeviceIdMode, customId: String) {
        val clean = customId.trim()
        viewModelScope.launch {
            preferences.setDeviceIdConfig(mode, clean)
            _uiState.update { it.copy(deviceIdMode = mode, customDeviceId = clean) }
        }
    }

    fun requestCode(resend: Boolean = false) {
        val phone = _uiState.value.phone.trim()
        if (phone.length < 6) {
            _uiState.update { it.copy(error = "Введите номер телефона в формате +7...") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            try {
                if (!resend) {
                    val initState = repository.connectForAuth()
                    if (initState is AuthStateDto.NeedsPassword) {
                        _uiState.update {
                            it.copy(
                                step = AuthStep.PASSWORD,
                                passwordHint = initState.hint,
                                isLoading = false,
                            )
                        }
                        return@launch
                    }
                }
                val res = repository.requestAuthCode(phone, resend)
                applyAuthOutcome(res)
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, error = e.readableMessage()) }
            }
        }
    }

    fun verifyCode() {
        val code = _uiState.value.code.trim()
        if (code.isEmpty()) {
            _uiState.update { it.copy(error = "Введите код из SMS") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            try {
                val res = repository.verifyAuthCode(code)
                applyAuthOutcome(res)
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, error = e.readableMessage()) }
            }
        }
    }

    fun verifyPassword() {
        val password = _uiState.value.password
        if (password.isEmpty()) {
            _uiState.update { it.copy(error = "Введите пароль 2FA") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            try {
                val res = repository.verifyAuthPassword(password)
                applyAuthOutcome(res)
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, error = e.readableMessage()) }
            }
        }
    }

    fun confirmRegistration() {
        val first = _uiState.value.firstName.trim()
        val last = _uiState.value.lastName.trim().takeIf { it.isNotEmpty() }
        if (first.isEmpty()) {
            _uiState.update { it.copy(error = "Введите имя") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            try {
                val res = repository.confirmRegistration(first, last)
                applyAuthOutcome(res)
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, error = e.readableMessage()) }
            }
        }
    }

    fun importSessionJson(json: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            try {
                repository.importSessionJson(json)
                repository.connectWithSavedSession()
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        step = AuthStep.PHONE,
                        isLoading = false,
                        error = e.readableMessage(),
                    )
                }
            }
        }
    }

    private fun applyAuthOutcome(res: AuthStateDto) {
        when (res) {
            is AuthStateDto.ReadyForPhone -> _uiState.update {
                it.copy(step = AuthStep.PHONE, isLoading = false)
            }
            is AuthStateDto.CodeSent -> _uiState.update {
                it.copy(step = AuthStep.CODE, codeLength = res.codeLength, isLoading = false)
            }
            is AuthStateDto.NeedsPassword -> _uiState.update {
                it.copy(step = AuthStep.PASSWORD, passwordHint = res.hint, isLoading = false)
            }
            is AuthStateDto.NeedsRegistration -> _uiState.update {
                it.copy(step = AuthStep.REGISTER, isLoading = false)
            }
            is AuthStateDto.LoggedIn -> _uiState.update {
                it.copy(isLoading = false)
            }
        }
    }

    class Factory(
        private val repository: MaxRepository,
        private val preferences: AppPreferences,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AuthViewModel(repository, preferences) as T
        }
    }
}
