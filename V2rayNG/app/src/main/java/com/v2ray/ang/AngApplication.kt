package com.v2ray.ang

import android.app.Application
import android.content.Context
import androidx.work.Configuration
import androidx.work.WorkManager
import com.v2ray.ang.AppConfig.ANG_PACKAGE
import com.v2ray.ang.dto.entities.SubscriptionItem
import com.v2ray.ang.handler.AppLocaleManager
import com.v2ray.ang.handler.MmkvManager
import com.v2ray.ang.handler.SettingsManager
import com.v2ray.ang.ui.mobile.compose.ThemeManager

class AngApplication : Application() {
    companion object {
        lateinit var application: AngApplication
    }

    override fun attachBaseContext(base: Context?) {
        super.attachBaseContext(base)
        application = this
    }

    private val workManagerConfiguration: Configuration = Configuration.Builder()
        .setDefaultProcessName("${ANG_PACKAGE}:bg")
        .build()

    override fun onCreate() {
        super.onCreate()
        MmkvManager.initialize(this)
        installDefaultSubscriptions()
        AppLocaleManager.initialize(this)
        WorkManager.initialize(this, workManagerConfiguration)
        SettingsManager.initApp(this)
        ThemeManager.refresh()
    }

    /**
     * Install the seven NetiShield subscription sources once.
     * Stable IDs ensure user edits are never overwritten on later launches.
     */
    private fun installDefaultSubscriptions() {
        val defaults = listOf(
            "https://raw.githubusercontent.com/nifi2008/netishield-sub-pro/HEAD/subscriptions/1.txt",
            "https://raw.githubusercontent.com/nifi2008/netishield-sub-pro/HEAD/subscriptions/2.txt",
            "https://raw.githubusercontent.com/nifi2008/netishield-sub-pro/HEAD/subscriptions/3.txt",
            "https://raw.githubusercontent.com/nifi2008/netishield-sub-pro/HEAD/subscriptions/4.txt",
            "https://raw.githubusercontent.com/nifi2008/netishield-sub-pro/HEAD/subscriptions/5.txt",
            "https://raw.githubusercontent.com/nifi2008/netishield-sub-pro/HEAD/subscriptions/6.txt",
            "https://raw.githubusercontent.com/nifi2008/netishield-sub-pro/HEAD/subscriptions/7.txt"
        )
        val existingIds = MmkvManager.decodeSubsList().toSet()
        defaults.forEachIndexed { index, url ->
            val id = "netishield-default-${index + 1}"
            if (id !in existingIds) {
                MmkvManager.encodeSubscription(
                    id,
                    SubscriptionItem(
                        remarks = "NetiShield • Default ${index + 1}",
                        url = url,
                        enabled = true,
                        autoUpdate = false
                    )
                )
            }
        }
    }
}
