package com.phoneuse.organism

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import com.phoneuse.chat.ChatDb
import com.phoneuse.chat.MessageRole
import com.phoneuse.memory.MemoryKind
import com.phoneuse.memory.MemorySecrets
import com.phoneuse.memory.MemoryStore
import org.json.JSONArray
import org.json.JSONObject

/** Stable record identities across device-local SQLite integer IDs.
 * Phase one is additive: never overwrite existing memory or resurrect a locally removed mapped record.
 */
internal object SharedHistory {
    private val validId=Regex("[0-9a-f]{32}:[cmr]:[1-9][0-9]{0,18}")
    data class Imported(val chats:Int=0,val messages:Int=0,val memories:Int=0)
    private fun table(kind:String)=when(kind){"c"->"conversations";"m"->"messages";"r"->"memories";else->error("Invalid kind")}
    private fun prepare(db:SQLiteDatabase){
        db.execSQL("CREATE TABLE IF NOT EXISTS account_sync_links(account TEXT NOT NULL,kind TEXT NOT NULL,gid TEXT NOT NULL,lid INTEGER NOT NULL,PRIMARY KEY(account,kind,gid))")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_sync_local ON account_sync_links(account,kind,lid)")
    }
    private fun local(db:SQLiteDatabase,a:String,k:String,g:String):Long? =
        db.rawQuery("SELECT lid FROM account_sync_links WHERE account=? AND kind=? AND gid=?",arrayOf(a,k,g)).use{if(it.moveToFirst())it.getLong(0)else null}
    private fun link(db:SQLiteDatabase,a:String,k:String,g:String,l:Long){
        require(validId.matches(g)&&g.substringAfter(':').startsWith("$k:")&&l>0)
        db.insertOrThrow("account_sync_links",null,ContentValues().apply{put("account",a);put("kind",k);put("gid",g);put("lid",l)})
    }
    private fun gid(db:SQLiteDatabase,a:String,d:String,k:String,l:Long):String{
        val existing=db.rawQuery("SELECT gid FROM account_sync_links WHERE account=? AND kind=? AND lid=? ORDER BY gid LIMIT 1",arrayOf(a,k,l.toString())).use{if(it.moveToFirst())it.getString(0)else null}
        return existing ?: "$d:$k:$l".also{link(db,a,k,it,l)}
    }
    private fun exists(db:SQLiteDatabase,k:String,id:Long):Boolean =
        db.rawQuery("SELECT 1 FROM "+table(k)+" WHERE id=?",arrayOf(id.toString())).use{it.moveToFirst()}
    private fun record(o:JSONObject,d:String,k:String):String =
        o.optString("gid").ifEmpty{"$d:$k:"+o.getLong("id")}.also{require(validId.matches(it)&&it.substringAfter(':').startsWith("$k:"))}
    fun export(c:Context,a:String,d:String):Pair<JSONArray,JSONArray>{
        val db=ChatDb.get(c).writable;db.beginTransaction()
        try{
            prepare(db)
            val chats=JSONArray();val memories=JSONArray()
            db.rawQuery("SELECT id,title,updated_at FROM conversations WHERE third_party_seen=0 AND NOT EXISTS (SELECT 1 FROM messages WHERE conversation_id=conversations.id AND (cards_json IS NOT NULL OR attachments_json IS NOT NULL OR steps_json!='[]')) ORDER BY id",null).use{cur->
                while(cur.moveToNext()){
                    val id=cur.getLong(0);val list=JSONArray()
                    db.rawQuery("SELECT id,role,text,created_at FROM messages WHERE conversation_id=? ORDER BY created_at,id",arrayOf(id.toString())).use{m->
                        while(m.moveToNext())list.put(JSONObject().put("id",m.getLong(0)).put("gid",gid(db,a,d,"m",m.getLong(0))).put("role",m.getString(1)).put("text",m.getString(2)).put("created",m.getLong(3)))
                    }
                    chats.put(JSONObject().put("id",id).put("gid",gid(db,a,d,"c",id)).put("title",cur.getString(1)).put("updated",cur.getLong(2)).put("messages",list))
                }
            }
            db.rawQuery("SELECT id,text,kind,updated_at FROM memories WHERE confidence='SURE' AND kind!='APP_TIP' ORDER BY id",null).use{m->
                while(m.moveToNext())memories.put(JSONObject().put("id",m.getLong(0)).put("gid",gid(db,a,d,"r",m.getLong(0))).put("text",m.getString(1)).put("kind",m.getString(2)).put("updated",m.getLong(3)))
            }
            db.setTransactionSuccessful()
            return chats to memories
        }finally{db.endTransaction()}
    }
    fun merge(c:Context,a:String,d:String,data:JSONObject):Imported{
        require(Regex("[0-9a-f]{32}").matches(d)&&Regex("[0-9a-f]{64}").matches(a))
        val db=ChatDb.get(c).writable;db.beginTransaction()
        var chats=0;var messages=0;var memories=0
        try{
            prepare(db)
            val cs=data.getJSONArray("chats");val rs=data.getJSONArray("memories")
            require(cs.length()<=10000 && rs.length()<=20000)
            for(i in 0 until cs.length()){
                val chat=cs.getJSONObject(i);val g=record(chat,d,"c")
                val known=local(db,a,"c",g)
                if(known!=null && !exists(db,"c",known))continue // local deletion stays deleted
                val id=known ?: db.insertOrThrow("conversations",null,ContentValues().apply{
                    put("title",chat.getString("title").take(500));put("updated_at",chat.getLong("updated"))
                    put("third_party_seen",0)
                }).also{link(db,a,"c",g,it);chats++}
                val safe=db.rawQuery("SELECT third_party_seen FROM conversations WHERE id=?",arrayOf(id.toString())).use{it.moveToFirst()&&it.getInt(0)==0}
                if(!safe)continue
                val ms=chat.getJSONArray("messages");require(ms.length()<=20000)
                for(j in 0 until ms.length()){
                    val m=ms.getJSONObject(j);val mg=record(m,d,"m")
                    if(local(db,a,"m",mg)!=null)continue
                    val role=MessageRole.valueOf(m.getString("role"));val created=m.getLong("created")
                    val text=m.getString("text");require(text.length<=500000)
                    val mid=db.insertOrThrow("messages",null,ContentValues().apply{
                        put("conversation_id",id);put("role",role.name);put("text",text)
                        put("created_at",created);put("steps_json","[]")
                    })
                    link(db,a,"m",mg,mid);messages++
                    db.execSQL("UPDATE conversations SET updated_at=MAX(updated_at,?) WHERE id=?",arrayOf(created,id))
                }
            }
            for(i in 0 until rs.length()){
                val r=rs.getJSONObject(i);val g=record(r,d,"r")
                if(local(db,a,"r",g)!=null)continue // no overwrite or resurrection
                val kind=MemoryKind.valueOf(r.getString("kind"));if(kind==MemoryKind.APP_TIP)continue
                val text=MemoryStore.clean(r.getString("text"))
                if(text.isBlank()||runCatching{MemorySecrets.check(text)}.isFailure)continue
                val same=db.rawQuery("SELECT id FROM memories WHERE lower(text)=lower(?) LIMIT 1",arrayOf(text)).use{if(it.moveToFirst())it.getLong(0)else null}
                val id=same ?: db.insertOrThrow("memories",null,ContentValues().apply{
                    put("text",text);put("kind",kind.name);put("confidence","SURE")
                    put("created_at",r.getLong("updated"));put("updated_at",r.getLong("updated"))
                }).also{memories++}
                link(db,a,"r",g,id)
            }
            db.setTransactionSuccessful()
            return Imported(chats,messages,memories)
        }finally{db.endTransaction()}
    }
}
