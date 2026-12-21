package com.phoneuse.organism

import android.content.Context
import android.net.Uri
import android.provider.ContactsContract
import com.phoneuse.phone.Recipient
import com.phoneuse.phone.SmsTool
import com.phoneuse.security.KeystoreSecretBox
import org.json.JSONObject

/** User-selected phone row; never infers kinship or sends contact data to a planner. */
object FamilyContacts {
    private val secret = KeystoreSecretBox("terhon_family_v1")
    private fun prefs(c: Context) = c.getSharedPreferences("terhon_family", Context.MODE_PRIVATE)
    fun key(text: String): String? = ContactRoles.key(text)
    fun customKeys(c:Context):List<String> = prefs(c).all.keys.filter {
        it.startsWith("custom:") && ContactRoles.valid(it)
    }.sorted()
    private data class Row(val name:String,val number:String)
    private fun read(c:Context,uri:Uri):Row? {
        if(uri.scheme!="content" || uri.authority!=ContactsContract.AUTHORITY) return null
        return c.contentResolver.query(uri,arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER),null,null,null)?.use { cursor ->
            if(!cursor.moveToFirst()) return@use null
            val name=cursor.getString(0)?.trim().orEmpty()
            val n=SmsTool.normalizeNumber(cursor.getString(1).orEmpty()) ?: return@use null
            if(cursor.moveToNext() || name.isBlank()) null else Row(name,n)
        }
    }
    private fun stored(c:Context,key:String):JSONObject? = runCatching {
        val raw=prefs(c).getString(key,null) ?: return@runCatching null
        JSONObject(secret.open(raw) ?: return@runCatching null)
    }.getOrNull()
    fun label(c:Context,key:String):String? = stored(c,key)?.optString("name")
    fun bind(c:Context,key:String,uri:Uri):String {
        require(ContactRoles.valid(key))
        val row=read(c,uri) ?: error("Choose a contact with a single phone number.")
        val data=JSONObject().put("uri",uri.toString()).put("name",row.name).put("number",row.number)
        check(prefs(c).edit().putString(key,secret.seal(data.toString())).commit())
        return row.name
    }
    fun clear(c:Context,key:String){prefs(c).edit().remove(key).apply()}
    /** A changed/deleted phone row fails closed, instead of calling a different person. */
    fun resolve(c:Context,asked:String):Recipient? {
        val k=key(asked) ?: ContactRoles.customKey(asked) ?: return null
        if(!prefs(c).contains(k)) return null
        val o=stored(c,k) ?: return Recipient.Unclear("Saved family contact is unavailable. Select it again in Settings > Family contacts.")
        val row=try{read(c,Uri.parse(o.getString("uri")))}catch(e:SecurityException){return Recipient.NeedsContacts}catch(_:Exception){null}
        if(row==null || row.number!=o.optString("number") || row.name!=o.optString("name"))
            return Recipient.Unclear("Saved family contact changed. Select it again in Settings > Family contacts.")
        return Recipient.Found(row.number,row.name,null,requiresConfirmation=true)
    }
}
