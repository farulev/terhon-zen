package com.phoneuse.remote

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Resumes PC remote control after a reboot or an app update (only if the owner paired this phone). */
class RemoteBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED || intent.action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            intent.action == "android.intent.action.LOCKED_BOOT_COMPLETED") {
            RemoteControlClient.start(context)
        }
    }
}
