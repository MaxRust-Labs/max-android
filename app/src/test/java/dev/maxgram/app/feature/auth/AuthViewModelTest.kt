package dev.maxgram.app.feature.auth

import dev.maxgram.app.core.prefs.DeviceIdMode
import dev.maxgram.app.core.prefs.ThemePreset
import dev.maxgram.app.core.rust.uniffi.AuthStateDto
import dev.maxgram.app.core.rust.uniffi.ConnectionStateDto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AuthViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun freshLaunch_showsIntroOnlyOnce() = runTest(dispatcher) {
        val backend = FakeAuthBackend(seenIntro = false)
        val vm = AuthViewModel(backend)
        runCurrent()
        assertEquals(AuthStep.INTRO, vm.uiState.value.step)

        vm.startFromIntro()
        runCurrent()
        assertTrue(backend.seenIntro)
        assertEquals(AuthStep.PHONE, vm.uiState.value.step)

        // Second launch goes straight to PHONE
        val vm2 = AuthViewModel(backend)
        runCurrent()
        assertEquals(AuthStep.PHONE, vm2.uiState.value.step)
    }

    @Test
    fun fullFlow_codeToPasswordEmailToSuccess() = runTest(dispatcher) {
        val backend = FakeAuthBackend(seenIntro = true)
        backend.codeSent = AuthStateDto.CodeSent(codeLength = 4, hintDurationMs = 45_000L)
        backend.verifyCodeResult = AuthStateDto.NeedsPassword(hint = "кот", email = "u***@example.com")
        backend.verifyPasswordResult = AuthStateDto.LoggedIn(userId = 42L, displayName = "Иван")

        var holdState = false
        val vm = AuthViewModel(backend, onLoginTransitionHold = { holdState = it })
        runCurrent()
        assertEquals(AuthStep.PHONE, vm.uiState.value.step)

        "9284470237".forEach { vm.appendPhoneDigit(it.toString()) }
        assertTrue(vm.uiState.value.isPhoneComplete)

        vm.requestPhoneConfirmation()
        assertTrue(vm.uiState.value.showConfirmPhoneDialog)
        vm.confirmAndRequestCode()
        runCurrent()

        assertEquals(AuthStep.CODE, vm.uiState.value.step)
        assertEquals(4, vm.uiState.value.codeLength)
        assertEquals(45, vm.uiState.value.resendSecondsLeft)

        // Auto-submit on 4th digit
        "1234".forEach { vm.appendCodeDigit(it.toString()) }
        runCurrent()

        assertEquals(AuthStep.PASSWORD, vm.uiState.value.step)
        assertEquals("кот", vm.uiState.value.passwordHint)
        assertEquals("u***@example.com", vm.uiState.value.passwordEmail)

        vm.onPasswordChanged("secret")
        vm.verifyPassword()
        runCurrent()

        assertEquals(AuthStep.SUCCESS, vm.uiState.value.step)
        assertEquals("Иван", vm.uiState.value.loggedInName)
        assertTrue(holdState)

        vm.finishSuccessTransition()
        assertFalse(holdState)
    }

    @Test
    fun alwaysSendSms_requiresWarningAndUsesWebHandshake() = runTest(dispatcher) {
        val backend = FakeAuthBackend(seenIntro = true)
        val vm = AuthViewModel(backend)
        runCurrent()

        vm.toggleAlwaysSendSms(true)
        assertTrue(vm.uiState.value.showSmsWarningDialog)
        assertFalse(vm.uiState.value.alwaysSendSms)

        vm.dismissAlwaysSendSmsWarning()
        assertFalse(vm.uiState.value.showSmsWarningDialog)
        assertFalse(vm.uiState.value.alwaysSendSms)

        vm.toggleAlwaysSendSms(true)
        vm.confirmAlwaysSendSmsWarning()
        assertTrue(vm.uiState.value.alwaysSendSms)

        "9284470237".forEach { vm.appendPhoneDigit(it.toString()) }
        vm.requestCode(resend = false)
        runCurrent()
        assertTrue(backend.lastWebHandshake)
    }

    @Test
    fun connectionDropDuringCode_setsOfflineFlagAndRecovers() = runTest(dispatcher) {
        val backend = FakeAuthBackend(seenIntro = true)
        val vm = AuthViewModel(backend)
        runCurrent()

        "9284470237".forEach { vm.appendPhoneDigit(it.toString()) }
        vm.requestCode(resend = false)
        runCurrent()
        assertEquals(AuthStep.CODE, vm.uiState.value.step)

        backend.conn.value = ConnectionStateDto.Connected
        runCurrent()
        assertFalse(vm.uiState.value.isOfflineDuringVerification)

        backend.conn.value = ConnectionStateDto.Disconnected
        runCurrent()
        assertTrue(vm.uiState.value.isOfflineDuringVerification)

        vm.retryConnection()
        runCurrent()
        assertFalse(vm.uiState.value.isOfflineDuringVerification)
        assertEquals(1, backend.reconnectCalls)
    }

    @Test
    fun toggleTheme_switchesDaylightAndMidnight() = runTest(dispatcher) {
        val backend = FakeAuthBackend(seenIntro = false)
        val vm = AuthViewModel(backend)
        runCurrent()

        vm.toggleTheme(currentlyDark = true)
        advanceUntilIdle()
        assertEquals(ThemePreset.DAYLIGHT, backend.theme)

        vm.toggleTheme(currentlyDark = false)
        advanceUntilIdle()
        assertEquals(ThemePreset.MIDNIGHT, backend.theme)
    }

    private class FakeAuthBackend(
        var seenIntro: Boolean,
    ) : AuthBackend {
        val conn = MutableStateFlow<ConnectionStateDto>(ConnectionStateDto.Disconnected)
        override val connectionState: StateFlow<ConnectionStateDto> = conn

        var lastWebHandshake: Boolean = false
        var reconnectCalls: Int = 0
        var proxyUrl: String = ""
        var deviceMode: DeviceIdMode = DeviceIdMode.RANDOM_HEX
        var customId: String = ""
        var theme: ThemePreset = ThemePreset.SYSTEM

        var codeSent: AuthStateDto = AuthStateDto.CodeSent(codeLength = 6, hintDurationMs = 60_000L)
        var verifyCodeResult: AuthStateDto = AuthStateDto.NeedsRegistration
        var verifyPasswordResult: AuthStateDto = AuthStateDto.LoggedIn(1L, "Test")

        override suspend fun hasSavedSession(): Boolean = false
        override suspend fun connectWithSavedSession() {}
        override suspend fun connectForAuth(webHandshake: Boolean): AuthStateDto {
            lastWebHandshake = webHandshake
            return AuthStateDto.ReadyForPhone
        }

        override suspend fun requestAuthCode(phone: String, resend: Boolean): AuthStateDto = codeSent
        override suspend fun verifyAuthCode(code: String): AuthStateDto = verifyCodeResult
        override suspend fun verifyAuthPassword(password: String): AuthStateDto = verifyPasswordResult
        override suspend fun confirmRegistration(firstName: String, lastName: String?): AuthStateDto =
            AuthStateDto.LoggedIn(99L, firstName)

        override suspend fun importSessionJson(json: String) {}
        override suspend fun reconnectNow() {
            reconnectCalls += 1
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
        override suspend fun loadTheme(): ThemePreset = theme
        override suspend fun saveTheme(preset: ThemePreset) { theme = preset }
    }
}
