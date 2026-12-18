package dev.maxgram.app.feature.devtools

import android.content.ClipData
import android.content.ClipboardManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.maxgram.app.core.rust.MaxRepository
import dev.maxgram.app.core.rust.readableMessage
import dev.maxgram.app.core.rust.uniffi.IntegrityInfoDto
import dev.maxgram.app.ui.theme.LocalMaxColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun DevToolsScreen(
    repository: MaxRepository,
    onBack: () -> Unit,
    onOpenChatListFixture: () -> Unit = {},
    onOpenChatFixture: () -> Unit = {},
) {
    val colors = LocalMaxColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var integrityInfo by remember { mutableStateOf<IntegrityInfoDto?>(null) }
    var apkVersion by remember { mutableStateOf("26.44.1") }
    var apkLoading by remember { mutableStateOf(false) }
    var apkStatus by remember { mutableStateOf<String?>(null) }

    var opcodeStr by remember { mutableStateOf("96") }
    var jsonBody by remember { mutableStateOf("{}") }
    var rpcOutput by remember { mutableStateOf("") }
    var rpcLoading by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        integrityInfo = runCatching { repository.getActiveIntegrityInfo() }.getOrNull()
    }

    val apkPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                apkLoading = true
                apkStatus = null
                val tmp = File(context.cacheDir, "max_update_${System.currentTimeMillis()}.apk")
                try {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            tmp.outputStream().use { output -> input.copyTo(output) }
                        } ?: error("Не удалось открыть APK")
                    }
                    val info = repository.extractAndSaveIntegrityFromApk(tmp.absolutePath, apkVersion.trim())
                    integrityInfo = info
                    apkStatus = "Baseline сохранён (${info.version} / ${info.abi}). Нажмите Переподключить в настройках для применения."
                } catch (e: Exception) {
                    apkStatus = "Ошибка: ${e.readableMessage()}"
                } finally {
                    tmp.delete()
                    apkLoading = false
                }
            }
        }
    }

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
                        text = "DevTools & Инспектор",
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
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = colors.surfaceBar),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Синтетические витрины UI (0.2.1+)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.accent,
                    )
                    Text(
                        text = "Автономные фикстуры без реальных переписок и токенов для проверки вёрстки 1:1 и снятия кадров.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondaryText,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = onOpenChatListFixture,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("Витрина списка (фикстура)", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = onOpenChatFixture,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("Витрина чата (фикстура)", maxLines = 1)
                        }
                    }
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = colors.surfaceBar),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "On-device APK Integrity Updater",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.accent,
                    )
                    Text(
                        text = "Извлечение sigHash / dexMeta / soMeta из нового MAX.apk без пересборки MaxGram.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondaryText,
                    )
                    OutlinedTextField(
                        value = apkVersion,
                        onValueChange = { apkVersion = it },
                        label = { Text("Метка версии APK") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        onClick = {
                            apkPicker.launch(arrayOf("application/vnd.android.package-archive", "*/*"))
                        },
                        enabled = !apkLoading,
                        colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (apkLoading) {
                            CircularProgressIndicator(strokeWidth = 2.dp, color = colors.onAccent)
                        } else {
                            Text("Выбрать MAX.apk")
                        }
                    }

                    apkStatus?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = colors.primaryText)
                    }

                    integrityInfo?.let { info ->
                        SelectionContainer {
                            Text(
                                text = "Custom baseline: ${info.version} (${info.abi})\n" +
                                    "sigHash: ${info.sigHashHex}\n" +
                                    "dexMeta: ${info.dexMetaHex}\n" +
                                    "soMeta:  ${info.soMetaHex}",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                color = colors.primaryText,
                            )
                        }
                    } ?: Text(
                        text = "Активен встроенный baseline MAX 26.44.1 (build 6954).",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondaryText,
                    )
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = colors.surfaceBar),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Raw RPC Console (192 опкода)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.accent,
                    )
                    OutlinedTextField(
                        value = opcodeStr,
                        onValueChange = { opcodeStr = it },
                        label = { Text("Opcode (u16, напр. 96 = SESSIONS_INFO)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = jsonBody,
                        onValueChange = { jsonBody = it },
                        label = { Text("JSON Payload") },
                        minLines = 3,
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                val op = opcodeStr.trim().toIntOrNull()
                                if (op == null || op !in 0..65535) {
                                    rpcOutput = "Некорректный opcode"
                                    return@Button
                                }
                                scope.launch {
                                    rpcLoading = true
                                    rpcOutput = runCatching {
                                        repository.rawRpcJson(op, jsonBody)
                                    }.getOrElse { "Ошибка: ${it.readableMessage()}" }
                                    rpcLoading = false
                                }
                            },
                            enabled = !rpcLoading,
                            colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(if (rpcLoading) "Запрос..." else "Выполнить RPC")
                        }
                        if (rpcOutput.isNotBlank()) {
                            OutlinedButton(
                                onClick = {
                                    val cm = context.getSystemService(ClipboardManager::class.java)
                                    cm?.setPrimaryClip(ClipData.newPlainText("RawRPC", rpcOutput))
                                },
                            ) {
                                Text("Копировать")
                            }
                        }
                    }

                    if (rpcOutput.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        SelectionContainer {
                            Text(
                                text = rpcOutput,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                color = colors.primaryText,
                            )
                        }
                    }
                }
            }
        }
    }
}
