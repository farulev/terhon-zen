package com.phoneuse.ui.chat

import com.phoneuse.i18n.tr
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.phoneuse.chat.Conversation
import com.phoneuse.ui.theme.MonoStyle
import com.phoneuse.ui.theme.PuIcons
import com.phoneuse.ui.theme.pu
import java.time.ZoneId

/**
 * The Drawer board: app name + 새 대화, conversations grouped by day, settings with the sign-in line.
 * Long-press a conversation to delete it.
 */
@Composable
fun DrawerContent(
    conversations: List<Conversation>,
    current: Long?,
    accountLine: String,
    onNewChat: () -> Unit,
    onSelect: (Long) -> Unit,
    onDelete: (Long) -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
    /** The board's "루틴 n" tool button; [routinesOn] is how many are switched on. */
    onRoutines: (() -> Unit)? = null,
    routinesOn: Int = 0,
    onNavigate: (String) -> Unit = {},
) {
    val c = pu
    var confirmDelete by remember { mutableStateOf<Conversation?>(null) }
    val context=androidx.compose.ui.platform.LocalContext.current
    val account by com.phoneuse.organism.TerhonAccount.status.collectAsState()
    val prefs=remember(context,account.accountId){context.getSharedPreferences("terhon_pins_"+(account.accountId ?: "local"),0)}
    var pins by remember(prefs){mutableStateOf(prefs.getStringSet("ids",emptySet()).orEmpty().toSet())}
    var menu by remember{mutableStateOf<Conversation?>(null)}
    fun pin(id:Long){
        val key=id.toString()
        pins=if(key in pins)pins-key else pins+key
        prefs.edit().putStringSet("ids",pins).apply()
    }

    Column(modifier.fillMaxHeight().windowInsetsPadding(WindowInsets.systemBars)) {
        Row(Modifier.fillMaxWidth().padding(horizontal=20.dp,vertical=12.dp).clickable(onClick=onSettings),
            verticalAlignment=Alignment.CenterVertically){
            val identity=account.name?.takeIf{it.isNotBlank()} ?: account.email
            Box(Modifier.size(40.dp).clip(CircleShape).background(c.bubble),contentAlignment=Alignment.Center){
                Text(identity?.firstOrNull()?.uppercase() ?: "?",color=c.text,fontSize=18.sp,fontWeight=FontWeight.Bold)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)){
                Text(if(account.signedIn) identity ?: "Terhon account" else "Sign in",fontSize=16.sp,fontWeight=FontWeight.Bold,color=c.text,maxLines=1,overflow=TextOverflow.Ellipsis)
                if(account.signedIn){
                    account.email?.takeIf{it!=identity}?.let{Text(it,fontSize=12.sp,color=c.textSub,maxLines=1,overflow=TextOverflow.Ellipsis)}
                    Text("Terhon "+account.planLabel,fontSize=13.sp,color=c.textSub)
                }else Text("Connect your Google account",fontSize=13.sp,color=c.textSub)
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 18.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            com.phoneuse.ui.voice.HeartbeatLogo("Idle",modifier=Modifier.size(44.dp))
            Spacer(Modifier.width(6.dp))
            Text("Terhon", Modifier.weight(1f), fontSize = 18.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp, color = c.text)
            val pill = RoundedCornerShape(20.dp)
            Row(
                Modifier
                    .height(40.dp)
                    .clip(pill)
                    .background(c.surface)
                    .border(1.dp, c.line, pill)
                    .clickable(role = Role.Button, onClick = onNewChat)
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(PuIcons.Plus, null, tint = c.text, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(tr("New chat", "새 대화"), fontSize = 14.sp, fontWeight = FontWeight.Medium, color = c.text)
            }
        }

        Row(Modifier.fillMaxWidth().padding(horizontal=16.dp).height(44.dp).clickable{onNavigate("integrations")}.padding(horizontal=8.dp),
            verticalAlignment=Alignment.CenterVertically){
            TerhonNavGlyph("grid",c.text,Modifier.size(20.dp))
            Spacer(Modifier.width(14.dp))
            Text("Integrations",color=c.text,fontSize=15.sp)
        }
        // alpha113: opens the native live Terrarium instead of leaving the app for the browser.
        Row(Modifier.fillMaxWidth().padding(horizontal=16.dp).height(44.dp).clickable{onNavigate("terrarium")}.padding(horizontal=8.dp), verticalAlignment=Alignment.CenterVertically) {
            TerhonNavGlyph("swarm",c.text,Modifier.size(20.dp))
            Spacer(Modifier.width(14.dp))
            Text("Terrarium",color=c.text,fontSize=15.sp)
        }
        Row(Modifier.fillMaxWidth().padding(horizontal=16.dp).height(44.dp).clickable{onNavigate("commander")}.padding(horizontal=8.dp),verticalAlignment=Alignment.CenterVertically){
            TerhonNavGlyph("grid",c.text,Modifier.size(20.dp))
            Spacer(Modifier.width(14.dp))
            Text("Commander",color=c.text,fontSize=15.sp)
        }
        Row(Modifier.fillMaxWidth().padding(horizontal=16.dp).height(44.dp).clickable{onNavigate("commander_session")}.padding(horizontal=8.dp),verticalAlignment=Alignment.CenterVertically){
            TerhonNavGlyph("grid",c.text,Modifier.size(20.dp))
            Spacer(Modifier.width(14.dp))
            Text("Commander session",color=c.text,fontSize=15.sp)
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(),contentPadding=PaddingValues(horizontal=8.dp,vertical=4.dp)){
            items(conversations.sortedWith(compareByDescending<Conversation>{it.id.toString() in pins}.thenByDescending{it.updatedAt}),key={it.id}){conv->
                ConversationRow(conv,selected=conv.id==current,pinned=conv.id.toString() in pins,onClick={onSelect(conv.id)},onLongClick={menu=conv})
            }
        }

        Box(Modifier.fillMaxWidth().height(1.dp).background(c.lineSoft))
        Row(
            Modifier
                .padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 18.dp)
                .fillMaxWidth()
                .height(56.dp)
                .clip(RoundedCornerShape(14.dp))
                .clickable(role = Role.Button, onClick = onSettings)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(36.dp).clip(CircleShape).background(c.bubble), contentAlignment = Alignment.Center) {
                Icon(PuIcons.Gear, null, tint = c.text2, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(tr("Settings", "설정"), fontSize = 14.5.sp, fontWeight = FontWeight.Medium, color = c.text)
                Text(accountLine, fontSize = 12.5.sp, color = c.textSub, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }

    menu?.let{conv->
        AlertDialog(onDismissRequest={menu=null},title={Text(conv.title.ifBlank{"Chat"})},
            text={Column{
                TextButton(onClick={pin(conv.id);menu=null}){Text(if(conv.id.toString() in pins)"Unpin chat" else "Pin chat")}
                TextButton(onClick={menu=null;confirmDelete=conv}){Text("Delete chat",color=c.danger)}
            }},
            confirmButton={TextButton(onClick={menu=null}){Text("Close")}})
    }
    confirmDelete?.let { conv ->
        DeleteDialog(
            title = tr("Delete this chat?", "대화를 지울까요?"),
            body = tr("“${conv.title}” and all its messages will be deleted. This can't be undone.", "‘${conv.title}’ 대화와 메시지가 모두 지워져요. 되돌릴 수 없어요."),
            confirm = tr("Delete", "삭제"),
            onConfirm = {
                onDelete(conv.id)
                confirmDelete = null
            },
            onDismiss = { confirmDelete = null },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ConversationRow(conv: Conversation, selected: Boolean, pinned:Boolean=false, onClick: () -> Unit, onLongClick: () -> Unit) {
    val c = pu
    val haptics = LocalHapticFeedback.current
    Row(
        Modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) c.bubble else Color.Transparent)
            .combinedClickable(
                onClick = onClick,
                onLongClickLabel = tr("Chat options", "대화 삭제"),
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongClick()
                },
            )
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if(pinned){Text("◆",color=c.accent,fontSize=12.sp);Spacer(Modifier.width(8.dp))}
        Text(
            conv.title.ifBlank { tr("New chat", "새 대화") },
            Modifier.weight(1f),
            fontSize = 14.5.sp,
            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
            color = c.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** A plain confirmation dialog whose confirm action is drawn in the danger colour. */
@Composable
fun DeleteDialog(title: String, body: String, confirm: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val c = pu
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        shape = RoundedCornerShape(22.dp),
        title = { Text(title, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = c.text) },
        text = { Text(body, fontSize = 14.5.sp, lineHeight = 21.sp, color = c.text2) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(confirm, color = c.danger, fontWeight = FontWeight.SemiBold, fontSize = 15.sp) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(tr("Cancel", "취소"), color = c.text, fontSize = 15.sp) }
        },
    )
}
