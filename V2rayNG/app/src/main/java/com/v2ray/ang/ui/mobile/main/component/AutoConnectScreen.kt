package com.v2ray.ang.ui.mobile.main.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.v2ray.ang.dto.entities.ProfileItem
import com.v2ray.ang.extension.isComplexType
import com.v2ray.ang.handler.AngConfigManager
import com.v2ray.ang.handler.MmkvManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.net.InetSocketAddress
import java.net.Socket

private data class AutoConnectCandidate(
    val guid: String,
    val profile: ProfileItem,
    val latencyMs: Long
)

@Composable
fun AutoConnectScreen(
    isRunning: Boolean,
    selectedGuid: String?,
    onBack: () -> Unit,
    onConnect: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var candidates by remember { mutableStateOf<List<AutoConnectCandidate>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    var autoMode by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("با یک اسکن سریع، سرورهای سالم را پیدا و بهترین گزینه را انتخاب کن.") }
    var bestGuid by remember { mutableStateOf<String?>(null) }

    suspend fun scan(): List<AutoConnectCandidate> = withContext(Dispatchers.IO) {
        val ids = (1..7).map { "netishield-default-$it" }
        val profiles = ids.flatMap { subId ->
            MmkvManager.decodeServerList(subId).mapNotNull { guid ->
                val profile = MmkvManager.decodeServerConfig(guid) ?: return@mapNotNull null
                if (profile.configType.isComplexType()) return@mapNotNull null
                val host = profile.server?.trim()?.removePrefix("[")?.removeSuffix("]")
                val port = profile.serverPort?.toIntOrNull()
                if (host.isNullOrBlank() || port == null || port !in 1..65535) null
                else guid to profile
            }
        }.distinctBy { it.first }

        val semaphore = Semaphore(16)
        withTimeoutOrNull(22_000) {
            coroutineScope {
                profiles.map { (guid, profile) ->
                    async {
                        semaphore.withPermit {
                            val host = profile.server!!.trim().removePrefix("[").removeSuffix("]")
                            val port = profile.serverPort!!.toInt()
                            val started = System.nanoTime()
                            val reachable = runCatching {
                                Socket().use { socket ->
                                    socket.connect(InetSocketAddress(host, port), 1_200)
                                }
                            }.isSuccess
                            if (!reachable) null else AutoConnectCandidate(
                                guid, profile, (System.nanoTime() - started) / 1_000_000L
                            )
                        }
                    }
                }.awaitAll().filterNotNull().sortedBy { it.latencyMs }
            }
        } ?: emptyList()
    }

    fun applyBest(list: List<AutoConnectCandidate>, forceFailover: Boolean) {
        if (list.isEmpty()) {
            message = "در مهلت اسکن، سرور پاسخ‌گو پیدا نشد. اینترنت یا ساب‌لینک‌ها را بررسی کن."
            return
        }
        val best = list.first()
        val current = list.firstOrNull { it.guid == selectedGuid }
        val shouldSwitch = forceFailover || current == null ||
            (best.guid != current.guid &&
                best.latencyMs < current.latencyMs * 0.70 &&
                current.latencyMs - best.latencyMs >= 90)
        if (shouldSwitch) {
            bestGuid = best.guid
            message = "بهترین گزینه پیدا شد: ${best.profile.remarks} • ${best.latencyMs} ms"
            onConnect(best.guid)
        } else {
            bestGuid = current.guid
            message = "اتصال فعلی مناسب است؛ پینگ ${current.latencyMs} ms"
        }
    }

    LaunchedEffect(autoMode, isRunning, selectedGuid) {
        if (!autoMode || !isRunning) return@LaunchedEffect
        var failedCurrentChecks = 0
        var betterCandidateChecks = 0
        while (isActive && autoMode) {
            delay(20_000)
            val latest = scan()
            candidates = latest
            val current = latest.firstOrNull { it.guid == selectedGuid }
            val best = latest.firstOrNull()
            if (current == null) failedCurrentChecks++ else failedCurrentChecks = 0
            if (current != null && best != null && best.guid != current.guid &&
                best.latencyMs < current.latencyMs * 0.70 &&
                current.latencyMs - best.latencyMs >= 90
            ) betterCandidateChecks++ else betterCandidateChecks = 0

            if (failedCurrentChecks >= 2 || betterCandidateChecks >= 2) {
                applyBest(latest, forceFailover = failedCurrentChecks >= 2)
                failedCurrentChecks = 0
                betterCandidateChecks = 0
            } else if (current != null) {
                message = "پایش فعال است • پینگ سرور فعلی ${current.latencyMs} ms"
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = onBack) { Text("بازگشت") }
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text("اتصال هوشمند", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("NETISHIELD • SMART ROUTE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, letterSpacing = 1.2.sp)
            }
        }
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.extraLarge,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
        ) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f), shape = CircleShape) {
                        Text("✦", Modifier.padding(12.dp), color = MaterialTheme.colorScheme.primary, fontSize = 22.sp)
                    }
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        Text(if (autoMode) "پایش هوشمند روشن" else "پیدا کردن بهترین کانفیگ", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("بررسی هم‌زمان سرورها با مهلت حداکثر ۲۲ ثانیه", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (busy) CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                }
                Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        modifier = Modifier.weight(1f),
                        enabled = !busy,
                        onClick = {
                            scope.launch {
                                busy = true
                                message = "در حال سنجش هم‌زمان کانفیگ‌های هفت ساب‌لینک…"
                                val result = scan()
                                candidates = result
                                applyBest(result, forceFailover = true)
                                autoMode = result.isNotEmpty()
                                busy = false
                                if (result.isNotEmpty()) {
                                    scope.launch(Dispatchers.IO) {
                                        runCatching { AngConfigManager.updateConfigViaSubAll() }
                                    }
                                }
                            }
                        }
                    ) { Text(if (autoMode) "اسکن مجدد" else "اتصال خودکار") }
                    OutlinedButton(
                        enabled = autoMode,
                        onClick = { autoMode = false; message = "پایش خودکار متوقف شد." }
                    ) { Text("توقف") }
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("نتایج اسکن", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Text("${candidates.size} سرور سالم", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }
        if (candidates.isEmpty() && !busy) {
            Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow) {
                Text("هنوز نتیجه‌ای نداریم. اتصال خودکار را بزن تا سرورها بررسی شوند.", Modifier.padding(18.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                items(candidates, key = { it.guid }) { item ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(
                            containerColor = if (item.guid == bestGuid) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceContainer
                        )
                    ) {
                        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(item.profile.remarks, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text("${item.profile.server}:${item.profile.serverPort}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("${item.latencyMs} ms", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                if (item.guid == selectedGuid) Text("متصل", style = MaterialTheme.typography.labelSmall)
                                else OutlinedButton(onClick = { autoMode = false; onConnect(item.guid) }) { Text("اتصال") }
                            }
                        }
                    }
                }
            }
        }
    }
}
