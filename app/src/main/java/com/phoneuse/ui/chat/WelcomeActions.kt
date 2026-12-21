package com.phoneuse.ui.chat

import androidx.compose.foundation.layout.*
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.foundation.BorderStroke
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.phoneuse.ui.theme.pu

enum class WelcomeAction(val label:String,val mode:String,val prompt:String){
    IMAGE("Generate image","chat","Generate an image of "),
    DESKTOP("Use Desktop","chat","@terhoncommander "),
    RESEARCH("Research","bot","Research "),
    PHONE("Control phone","agent","On my phone, "),
    CALL("Make a call","agent","Call [person] and discuss [topic].")
}

@Composable
fun WelcomeActions(onAction:(WelcomeAction)->Unit,modifier:Modifier=Modifier){
    val c=pu
    Column(modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(4.dp)){
        for(row in listOf(listOf(WelcomeAction.IMAGE,WelcomeAction.DESKTOP),listOf(WelcomeAction.RESEARCH,WelcomeAction.PHONE),listOf(WelcomeAction.CALL))){
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                for(action in row){
                    OutlinedButton(
                        onClick={onAction(action)},
                        border=BorderStroke(1.dp,c.line),
                        colors=ButtonDefaults.outlinedButtonColors(contentColor=c.text,containerColor=c.surface),
                        contentPadding=PaddingValues(horizontal=12.dp,vertical=5.dp),
                        modifier=Modifier.glass(androidx.compose.foundation.shape.RoundedCornerShape(50))
                    ){Text(action.label,fontSize=13.sp,maxLines=1)}
                }
            }
        }
    }
}
