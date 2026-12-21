package com.phoneuse.organism

import android.app.ActivityManager
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.PowerManager
import com.phoneuse.service.PhoneUseAccessibilityService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Samples only on demand. No persistent background service. */
object OrganismRuntime {
    private val governor = Homeostasis()
    private val mutable = MutableStateFlow<Homeostasis.State?>(null)
    val state: StateFlow<Homeostasis.State?> = mutable

    @Synchronized fun sample(context: Context): Homeostasis.State {
        val power = context.getSystemService(PowerManager::class.java)
        val battery = context.getSystemService(BatteryManager::class.java)
        val info = ActivityManager.MemoryInfo()
        context.getSystemService(ActivityManager::class.java)?.getMemoryInfo(info)
        val net = context.getSystemService(ConnectivityManager::class.java)
        val caps = net?.getNetworkCapabilities(net.activeNetwork)
        val charge = battery?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
            ?.takeIf { it in 0..100 } ?: -1
        val v = Homeostasis.Vitals(
            charge, power?.currentThermalStatus ?: -1, battery?.isCharging == true,
            info.lowMemory, power?.isPowerSaveMode == true,
            caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true,
            PhoneUseAccessibilityService.connected.value
        )
        return governor.update(v).also { mutable.value = it }
    }
}
