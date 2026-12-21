package com.phoneuse.organism

import android.content.Context
import android.content.Intent
import android.net.Uri

/** Optional external offline reader. Never claims to have searched an archive merely by opening it. */
object OfflineKnowledge {
    private val packages = listOf("org.kiwix.kiwixmobile", "org.kiwix.kiwixmobile.standalone")

    fun launchIntent(context: Context): Intent? =
        packages.firstNotNullOfOrNull { context.packageManager.getLaunchIntentForPackage(it) }

    fun available(context: Context): Boolean = launchIntent(context) != null

    fun wikiMedAvailable(context: Context): Boolean =
        context.packageManager.getLaunchIntentForPackage("org.kiwix.kiwixcustomwikimed") != null

    fun openWikiMed(context: Context): Boolean {
        val intent = context.packageManager.getLaunchIntentForPackage("org.kiwix.kiwixcustomwikimed") ?: return false
        return runCatching {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        }.getOrDefault(false)
    }

    fun open(context: Context): Boolean {
        val intent = launchIntent(context) ?: return false
        return runCatching {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        }.getOrDefault(false)
    }

    /** Only called by a visible user click; no automatic installation or network request. */
    fun openDownloadPage(context: Context): Boolean = runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=org.kiwix.kiwixmobile"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    }.getOrDefault(false)
}
