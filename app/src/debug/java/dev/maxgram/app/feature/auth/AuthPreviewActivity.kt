package dev.maxgram.app.feature.auth

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import dev.maxgram.app.core.prefs.DeviceIdMode
import dev.maxgram.app.core.prefs.ThemePreset
import dev.maxgram.app.core.rust.uniffi.AuthStateDto
import dev.maxgram.app.core.rust.uniffi.ConnectionStateDto
import dev.maxgram.app.ui.theme.MaxGramTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Debug-only preview harness to inspect and interact with all AuthScreen states
 * on a physical device WITHOUT touching or clearing the user's real MAX session.
 */
class AuthPreviewActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val initialTheme = ThemePreset.fromId(intent?.getStringExtra("theme")).let {
            if (it == ThemePreset.SYSTEM) ThemePreset.MIDNIGHT else it
        }
        val startAtPhone = intent?.getBooleanExtra("start_phone", false) == true
        val startStep = intent?.getStringExtra("step")?.uppercase()

        val themeFlow = MutableStateFlow(initialTheme)
        val backend = FakePreviewAuthBackend(
            seenIntro = startAtPhone || startStep != null && startStep != "INTRO",
            themeFlow = themeFlow,
            forceMode = startStep,
        )
        val vm = AuthViewModel(
            backend = backend,
            onLoginTransitionHold = {},
        )

        setContent {
            val theme by themeFlow.collectAsState()
            MaxGramTheme(preset = theme) {
                AuthScreen(viewModel = vm)
            }
        }
    }

    private class FakePreviewAuthBackend(
        private var seenIntro: Boolean,
        private val themeFlow: MutableStateFlow<ThemePreset>,
        private val forceMode: String?,
    ) : AuthBackend {
        private val conn = MutableStateFlow<ConnectionStateDto>(ConnectionStateDto.Connected)
        override val connectionState: StateFlow<ConnectionStateDto> = conn

        private var proxyUrl = ""
        private var deviceMode = DeviceIdMode.RANDOM_HEX
        private var customId = ""

        override suspend fun hasSavedSession(): Boolean = false
        override suspend fun connectWithSavedSession() {}
        override suspend fun connectForAuth(webHandshake: Boolean): AuthStateDto {
            delay(350)
            return if (forceMode == "PASSWORD") {
                AuthStateDto.NeedsPassword(hint = "кличка кота", email = "s***@mail.ru")
            } else {
                AuthStateDto.ReadyForPhone
            }
        }

        override suspend fun requestAuthCode(phone: String, resend: Boolean): AuthStateDto {
            delay(450)
            return AuthStateDto.CodeSent(codeLength = 6, hintDurationMs = 45_000L)
        }

        override suspend fun verifyAuthCode(code: String): AuthStateDto {
            delay(350)
            return when (code) {
                "000000" -> throw IllegalArgumentException("Неверный код. Попробуйте ещё раз.")
                "222222" -> AuthStateDto.NeedsPassword(hint = "кличка кота", email = "s***@mail.ru")
                "333333" -> AuthStateDto.NeedsRegistration
                else -> AuthStateDto.LoggedIn(userId = 1001L, displayName = "Степан")
            }
        }

        override suspend fun verifyAuthPassword(password: String): AuthStateDto {
            delay(350)
            require(password != "bad") { "Неверный облачный пароль" }
            return AuthStateDto.LoggedIn(userId = 1001L, displayName = "Степан")
        }

        override suspend fun confirmRegistration(firstName: String, lastName: String?): AuthStateDto {
            delay(350)
            return AuthStateDto.LoggedIn(
                userId = 1001L,
                displayName = listOfNotNull(firstName, lastName).joinToString(" ")
            )
        }

        override suspend fun importSessionJson(json: String) {
            delay(200)
            throw IllegalArgumentException("Preview-режим: импорт не изменяет реальную сессию")
        }

        override suspend fun reconnectNow() {
            conn.value = ConnectionStateDto.Connected
        }

        override suspend fun loadHasSeenIntro(): Boolean = seenIntro
        override suspend fun markIntroSeen() { seenIntro = true }
        override suspend fun loadProxyUrl(): String = proxyUrl
        override suspend fun saveProxyUrl(url: String) { proxyUrl = url }
        override suspend fun loadDeviceIdConfig(): Pair<DeviceIdMode, String> = deviceMode to customId
        override suspend fun saveDeviceIdConfig(mode: DeviceIdMode, customId: String) {
            this.deviceMode = mode
            this.customId = customId
        }
        override suspend fun loadTheme(): ThemePreset = themeFlow.value
        override suspend fun saveTheme(preset: ThemePreset) { themeFlow.value = preset }
    }
}
