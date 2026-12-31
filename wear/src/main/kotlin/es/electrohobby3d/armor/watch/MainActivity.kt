// =============================================================================
// ARMOR-WATCH - wear/src/main/kotlin/es/electrohobby3d/armor/watch/MainActivity.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
package es.electrohobby3d.armor.watch

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Text
import armor.watch.AlertLine
import armor.watch.ConfirmResult
import armor.watch.Severity
import armor.watch.SolarSummary
import armor.watch.WatchScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    // The notifications of the events of the battery service mode need the permission of the person (Wear OS 13 and later); without it the alerts are still on the screen.
    private val notifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ServiceNotifier.ensureChannels(this)
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) notifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        val runtime = WatchRuntimeHolder.get(this)
        setContent { WatchApp(runtime, update = { UpdateButton() }) { on -> WatchRuntimeHolder.setBindSender(this, on) } }
    }

    // After installing, or back from the screen that allows it: what is waiting is looked at again.
    override fun onResume() {
        super.onResume()
        AppUpdater.refresh(this)
    }
}

private val RED = Color(0xFFEE6B80)
private val AMBER = Color(0xFFF3BA55)
private val CYAN = Color(0xFF38D4E6)

private fun colourOf(severity: Severity): Color = when (severity) {
    Severity.CRITICAL -> RED
    Severity.WARNING -> AMBER
    Severity.INFO -> CYAN
}

@Composable
fun WatchApp(runtime: WatchRuntime, update: @Composable () -> Unit = {}, onBindSender: (Boolean) -> Unit = {}) {
    // an alert that expires leaves the screen without any message, so the screen looks at the clock once a second
    LaunchedEffect(runtime) {
        while (true) {
            delay(1000)
            runtime.refresh()
        }
    }
    val screen by runtime.screen.collectAsState()
    val solar by runtime.solar.collectAsState()
    MaterialTheme {
        when (val current = screen) {
            WatchScreen.Off -> Message(stringResource(R.string.alerts_off), null, runtime, update, onBindSender)
            WatchScreen.Quiet -> Message(stringResource(R.string.no_alerts), solar, runtime, update, onBindSender)
            is WatchScreen.Alerts -> AlertList(current.lines, solar, runtime, update, onBindSender)
        }
    }
}

@Composable
private fun Message(text: String, solar: SolarSummary?, runtime: WatchRuntime, update: @Composable () -> Unit, onBindSender: (Boolean) -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text, textAlign = TextAlign.Center)
        if (solar != null) Solar(solar)
        update()
        BindSenderButton(runtime, onBindSender)
    }
}

@Composable
private fun Solar(summary: SolarSummary) {
    Text(summary.title, color = AMBER, textAlign = TextAlign.Center)
    Text(summary.text, textAlign = TextAlign.Center)
}

/** Shown only while a newer version of this app, received from the phone, is waiting. Nothing is installed until it is pressed, and the system asks again. */
@Composable
private fun UpdateButton() {
    val version by AppUpdater.readyVersion.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var result by remember { mutableStateOf<InstallStart?>(null) }
    val waiting = version ?: return
    Button(onClick = { scope.launch { result = withContext(Dispatchers.IO) { AppUpdater.install(context) } } }) {
        Text(stringResource(R.string.update_install, waiting), textAlign = TextAlign.Center)
    }
    val notice = when (result) {
        InstallStart.ALLOW_FIRST -> R.string.update_allow_first
        InstallStart.NOT_ALLOWED -> R.string.update_not_allowed
        InstallStart.FAILED -> R.string.update_failed
        else -> null
    }
    if (notice != null) Text(stringResource(notice), color = AMBER, textAlign = TextAlign.Center)
}

/** The setting `bindSender`: off (any phone in reach may send, the default) or on (only the phone that switched the alerts on). The label says what a tap does next. */
@Composable
private fun BindSenderButton(runtime: WatchRuntime, onBindSender: (Boolean) -> Unit) {
    var bound by remember { mutableStateOf(runtime.bindSender) }
    Button(onClick = { bound = !bound; onBindSender(bound) }) {
        Text(stringResource(if (bound) R.string.bind_sender_on else R.string.bind_sender_off), textAlign = TextAlign.Center)
    }
}

@Composable
private fun AlertList(lines: List<AlertLine>, solar: SolarSummary?, runtime: WatchRuntime, update: @Composable () -> Unit, onBindSender: (Boolean) -> Unit) {
    val scope = rememberCoroutineScope()
    var notice by remember { mutableStateOf<ConfirmResult?>(null) }
    ScalingLazyColumn(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        items(lines, key = { it.alertId }) { line ->
            Column(Modifier.padding(horizontal = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                if (line.service) Text(stringResource(R.string.service_tag), color = CYAN, textAlign = TextAlign.Center)
                Text(line.title, color = colourOf(line.severity), textAlign = TextAlign.Center)
                Text(line.text, textAlign = TextAlign.Center)
                if (line.outcome == false) Text(stringResource(R.string.result_failed), color = AMBER, textAlign = TextAlign.Center)
                if (line.confirmed) {
                    Text(stringResource(if (line.outcome == true) R.string.result_done else R.string.confirmed), color = CYAN, textAlign = TextAlign.Center)
                } else if (line.canConfirm) {
                    Button(onClick = {
                        // the Data Layer is waited for: never on the main thread
                        scope.launch { notice = withContext(Dispatchers.IO) { runtime.confirm(line.alertId) } }
                    }) { Text(stringResource(R.string.confirm)) }
                }
            }
        }
        if (notice == ConfirmResult.LINK_DOWN) {
            item { Text(stringResource(R.string.phone_out_of_reach), color = AMBER, textAlign = TextAlign.Center) }
        }
        if (solar != null) item { Column(horizontalAlignment = Alignment.CenterHorizontally) { Solar(solar) } }
        item { Column(horizontalAlignment = Alignment.CenterHorizontally) { update() } }
        item { BindSenderButton(runtime, onBindSender) }
    }
}
