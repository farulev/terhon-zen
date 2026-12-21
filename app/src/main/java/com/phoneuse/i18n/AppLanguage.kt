package com.phoneuse.i18n

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.os.LocaleList
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

object AppLanguage {
    val options = listOf("" to "System default", "en" to "English", "ru" to "Русский", "zh" to "简体中文", "ja" to "日本語", "ko" to "한국어", "es" to "Español", "fr" to "Français", "de" to "Deutsch")
    private fun prefs(c: Context) = c.getSharedPreferences("terhon_app_language", Context.MODE_PRIVATE)
    fun legacyTag(c: Context): String = if (Build.VERSION.SDK_INT < 33) prefs(c).getString("tag","").orEmpty() else ""
    fun current(c: Context): String = if (Build.VERSION.SDK_INT >= 33) {
        val ls = c.getSystemService(LocaleManager::class.java).applicationLocales
        if (ls.isEmpty) "" else ls[0].language
    } else legacyTag(c)
    fun label(c: Context): String = options.firstOrNull { it.first == current(c) }?.second?.let(::localized) ?: localized("System default")
    fun set(c: Context, tag: String) {
        require(options.any { it.first == tag })
        if (Build.VERSION.SDK_INT >= 33) c.getSystemService(LocaleManager::class.java).applicationLocales = LocaleList.forLanguageTags(tag)
        else {
            prefs(c).edit().putString("tag",tag).apply()
            if(tag.isBlank()) Lang.update(c.resources.configuration.locales) else Lang.select(tag)
            var ctx = c
            while(ctx is ContextWrapper && ctx !is Activity) ctx = ctx.baseContext
            (ctx as? Activity)?.recreate()
        }
    }
}
@Composable fun AppLanguageDialog(onDismiss:()->Unit) {
    val c = LocalContext.current
    val current = AppLanguage.current(c)
    AlertDialog(onDismissRequest=onDismiss,title={Text(localized("App language"))},text={
        Column {
            AppLanguage.options.forEach { (tag,label) ->
                Row(Modifier.fillMaxWidth().padding(vertical=2.dp),verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {
                    RadioButton(selected=tag==current,onClick={onDismiss();AppLanguage.set(c,tag)})
                    TextButton(onClick={onDismiss();AppLanguage.set(c,tag)}) { Text(localized(label)) }
                }
            }
        }
    },confirmButton={TextButton(onClick=onDismiss){Text(localized("Close"))}})
}
