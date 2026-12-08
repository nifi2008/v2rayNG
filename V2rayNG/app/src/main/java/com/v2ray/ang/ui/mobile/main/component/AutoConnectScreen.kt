package com.v2ray.ang.ui.mobile.main.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.unit.dp
import com.v2ray.ang.dto.entities.ProfileItem
import com.v2ray.ang.extension.isComplexType
import com.v2ray.ang.handler.AngConfigManager
import com.v2ray.ang.handler.MmkvManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
    var message by remember { mutableStateOf("برای شروع، هر هفت منبع اشتراک به‌روزرسانی و سرورها بررسی می‌شوند.") }
    var bestGuid by remember { mutableStateOf<String?>(null) }

    suspend fun scan(refreshSubscriptions: Boolean): List<AutoConnectCandidate> =
        withContext(Dispatchers.IO) {
            if (refreshSubscriptions) {
                runCatching { AngConfigManager.updateConfigViaSubAll() }
            }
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

            profiles.mapNotNull { (guid, profile) ->
                val host = profile.server!!.trim().removePrefix("[").removeSuffix("]")
                val port = profile.serverPort!!.toInt()
                val started = System.nanoTime()
                val reachable = runCatching {
                    Socket().use { socket ->
                        socket.connect(InetSocketAddress(host, port), 1800)
                    }
                }.isSuccess
                if (reachable) AutoConnectCandidate(
                    guid,
                    profile,
                    (System.nanoTime() - started) / 1_000_000L
                ) else null
            }.sortedBy { it.latencyMs }
        }

    fun applyBest(list: List<AutoConnectCandidate>, forceFailover: Boolean) {
        if (list.isEmpty()) {
            message = "هیچ سرور قابل دسترسی پیدا نشد. اتصال اینترنت و اشتراک‌ها را بررسی کن."
            return
        }
        val best = list.first()
        val current = list.firstOrNull { it.guid == selectedGuid }
        val shouldSwitch = forceFailover || current == null ||
            (best.guid != current.guid &&
                best.latencyMs < current.latencyMs * 0.65 &&
                current.latencyMs - best.latencyMs >= 120)
        if (shouldSwitch) {
            bestGuid = best.guid
            message = "سریع‌ترین سرور انتخاب شد: ${best.profile.remarks} • ${best.latencyMs} ms"
            onConnect(best.guid)
        } else {
            bestGuid = current?.guid ?: best.guid
            message = "اتصال پایدار است؛ تغییر سرور لازم نیست. بهترین زمان فعلی: ${best.latencyMs} ms"
        }
    }

    LaunchedEffect(autoMode, isRunning, selectedGuid) {
        if (!autoMode || !isRunning) return@LaunchedEffect
        var failedCurrentChecks = 0
        var betterCandidateChecks = 0
        while (isActive && autoMode) {
            delay(25_000)
            val latest = scan(refreshSubscriptions = false)
            candidates = latest
            val current = latest.firstOrNull { it.guid == selectedGuid }
            val best = latest.firstOrNull()
            if (current == null) failedCurrentChecks++ else failedCurrentChecks = 0
            if (current != null && best != null && best.guid != current.guid &&
                best.latencyMs < current.latencyMs * 0.65 &&
                current.latencyMs - best.latencyMs >= 120
            ) betterCandidateChecks++ else betterCandidateChecks = 0

            if (failedCurrentChecks >= 2 || betterCandidateChecks >= 2) {
                applyBest(latest, forceFailover = failedCurrentChecks >= 2)
                failedCurrentChecks = 0
                betterCandidateChecks = 0
            } else if (current != null) {
                message = "اتصال تحت پایش است؛ آخرین پینگ سرور فعلی ${current.latencyMs} ms"
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = onBack) { Text("بازگشت") }
            Text("اتصال اتوماتیک", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = 12.dp))
        }
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(if (autoMode) "پایش هوشمند فعال" else "انتخاب سریع‌ترین سرور")
                Text(message, style = MaterialTheme.typography.bodyMedium)
                if (busy) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator()
                        Text("در حال بررسی سرورها…", modifier = Modifier.padding(start = 12.dp))
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        enabled = !busy,
                        onClick = {
                            scope.launch {
                                busy = true
                                message = "در حال به‌روزرسانی هفت اشتراک و سنجش دسترسی سرورها…"
                                val result = scan(refreshSubscriptions = true)
                                candidates = result
                                applyBest(result, forceFailover = true)
                                autoMode = result.isNotEmpty()
                                busy = false
                            }
                        }
                    ) { Text(if (autoMode) "اسکن دوباره" else "اتصال خودکار") }
                    OutlinedButton(
                        enabled = autoMode,
                        onClick = {
                            autoMode = false
                            message = "پایش خودکار متوقف شد."
                        }
                    ) { Text("توقف پایش") }
                }
            }
        }
        Text("سرورهای قابل دسترسی از ۷ ساب‌لینک", style = MaterialTheme.typography.titleMedium)
        if (candidates.isEmpty() && !busy) {
            Text("هنوز نتیجه‌ای وجود ندارد. دکمه اتصال خودکار را بزن.")
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(candidates, key = { it.guid }) { item ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = if (item.guid == bestGuid) MaterialTheme.colorScheme.secondaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant
                        )
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(item.profile.remarks, style = MaterialTheme.typography.titleSmall)
                            Text("${item.profile.server} : ${item.profile.serverPort}", style = MaterialTheme.typography.bodyMedium)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("${item.latencyMs} ms", color = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.weight(1f))
                                if (item.guid == selectedGuid) Text("سرور انتخاب‌شده")
                                else OutlinedButton(onClick = { autoMode = false; onConnect(item.guid) }) {
                                    Text("اتصال")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
