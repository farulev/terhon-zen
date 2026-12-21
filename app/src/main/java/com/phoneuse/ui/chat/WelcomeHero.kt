package com.phoneuse.ui.chat

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.phoneuse.ui.theme.pu
import com.phoneuse.ui.voice.HeartbeatLogo

/** Shared empty-state geometry and typography, independent of chat mode. */
@Composable
fun WelcomeHero(modifier:Modifier=Modifier,phase:String="Idle"){
    val c=pu
    Column(modifier.fillMaxWidth().padding(start=32.dp,end=32.dp,top=24.dp,bottom=12.dp),
        horizontalAlignment=Alignment.CenterHorizontally,
        verticalArrangement=Arrangement.spacedBy(12.dp)){
        // alpha117: over a nature scene the logo stays in place as a translucent overlay and the text gets a soft shadow.
        val scene=LocalScene.current!=null
        val shade=if(scene) androidx.compose.ui.text.TextStyle(shadow=androidx.compose.ui.graphics.Shadow(androidx.compose.ui.graphics.Color(0xCC000000),androidx.compose.ui.geometry.Offset(0f,2f),10f)) else androidx.compose.ui.text.TextStyle.Default
        HeartbeatLogo(phase,modifier=Modifier.size(92.dp).graphicsLayer{alpha=if(scene)0.6f else 1f})
        Text("What's next?",fontSize=24.sp,fontWeight=FontWeight.Bold,
            color=c.text,textAlign=TextAlign.Center,style=shade)
        Text("Ask. Create. Explore.",fontSize=14.sp,
            color=c.textSub,textAlign=TextAlign.Center,style=shade)
    }
}
