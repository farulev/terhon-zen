package com.phoneuse.ui.chat

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.phoneuse.ui.theme.pu
import kotlinx.coroutines.flow.MutableStateFlow

object TerhonNav{
    val request=MutableStateFlow<String?>(null)
    fun open(dest:String){request.value=dest}
    fun consume(){request.value=null}
}
@Composable
fun TerhonNavGlyph(kind:String,color:Color,modifier:Modifier=Modifier){
    val dark=pu.dark
    Canvas(modifier){
        val d=size.minDimension
        fun p(x:Float,y:Float)=Offset(d*x,d*y)
        val w=d*.075f
        fun line(x:Float,y:Float,a:Float,b:Float)=drawLine(color,p(x,y),p(a,b),w,StrokeCap.Round)
        when(kind){
            "voice"->{
                for((i,h) in listOf(.34f,.78f,.56f,.27f).withIndex()){
                    val x=.19f+i*.205f
                    line(x,.5f-h/2,x,.5f+h/2)
                }
            }
            "grid"->for(x in listOf(.29f,.71f))for(y in listOf(.29f,.71f))drawCircle(color,d*.105f,p(x,y))
            "home"->{
                drawCircle(color,d*.40f,p(.5f,.5f),style=Stroke(w))
                line(.5f,.23f,.5f,.77f)
            }
            "swarm"->{
                val fill=if(dark)Color.Black else Color.White
                val eyes=if(dark)Color.White else Color.Black
                drawCircle(fill,d*.43f,p(.5f,.5f))
                drawCircle(color,d*.43f,p(.5f,.5f),style=Stroke(d*.045f))
                drawCircle(eyes,d*.072f,p(.36f,.48f))
                drawCircle(eyes,d*.072f,p(.64f,.48f))
            }
            else->{
                drawCircle(color,d*.37f,p(.5f,.5f),style=Stroke(w))
                line(.5f,.28f,.5f,.72f)
            }
        }
    }
}
@Composable
fun TerhonNavIcon(kind:String,label:String,onClick:()->Unit){
    Box(Modifier.size(44.dp).clickable(onClick=onClick).semantics{contentDescription=label},contentAlignment=Alignment.Center){
        TerhonNavGlyph(kind,pu.text,Modifier.size(25.dp))
    }
}
@Composable
fun TerhonBottomBar(onHome:()->Unit,onAnt:()->Unit,onIntegrations:()->Unit){
    Row(Modifier.fillMaxWidth().padding(horizontal=34.dp),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
        TerhonNavIcon("home","Home",onHome)
        TerhonNavIcon("swarm","Swarm",onAnt)
        TerhonNavIcon("grid","Integrations",onIntegrations)
    }
}
