package com.phoneuse.remote

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.widget.Toast
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Pairing and status screen for PC remote control. Opened by a terhon://remote-pair?u=<url>&u=<url>&c=<code>&n=<name>
 * link (code is single-use, 15 minutes). The owner must tap Allow; opening this screen without a link shows status
 * and a Disconnect button. Nothing is paired or started without the tap.
 */
class RemotePairActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val data = intent?.data
        val urls = data?.getQueryParameters("u").orEmpty()
        val code = data?.getQueryParameter("c").orEmpty()
        val name = data?.getQueryParameter("n").orEmpty().ifBlank { android.os.Build.MODEL }
        val existing = RemoteControlClient.pairing(this)
        if (code.isBlank() || urls.isEmpty()) {
            val b = AlertDialog.Builder(this).setTitle("PC remote control")
            if (existing != null) {
                b.setMessage("Paired as " + existing.name + ".\nStatus: " + RemoteControlClient.status +
                    "\nThe accessibility service must be on for commands to run.")
                    .setPositiveButton("Keep") { _, _ -> finish() }
                    .setNegativeButton("Disconnect") { _, _ -> RemoteControlClient.disconnect(this); Toast.makeText(this, "Disconnected", Toast.LENGTH_SHORT).show(); finish() }
            } else b.setMessage("Not paired. Ask your PC agent for a pairing link.").setPositiveButton("OK") { _, _ -> finish() }
            b.setOnCancelListener { finish() }.show()
            return
        }
        AlertDialog.Builder(this).setTitle("Allow PC agents to control this phone?")
            .setMessage("Your FARULEV PC agents will be able to see this screen, tap, type and open apps on this phone over the internet until you disconnect here.\n\nRelay: " + urls.first())
            .setPositiveButton("Allow") { _, _ ->
                CoroutineScope(Dispatchers.Main).launch {
                    val r = RemoteControlClient.pair(applicationContext, urls, code, name)
                    Toast.makeText(applicationContext, if (r == "ok") "Paired. Turn on Terhon in Accessibility if it is off." else r, Toast.LENGTH_LONG).show()
                    finish()
                }
            }
            .setNegativeButton("Cancel") { _, _ -> finish() }
            .setOnCancelListener { finish() }.show()
    }
}
