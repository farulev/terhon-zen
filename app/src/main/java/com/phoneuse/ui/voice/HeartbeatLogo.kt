package com.phoneuse.ui.voice

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.math.sin
import kotlin.math.exp
import androidx.core.graphics.PathParser

// Original vector trace from website markLobes.ts; animation from globals.css.
private val lobeData=listOf(
    """M454.0 1480.7C453.7 1480.4 447.2 1479.5 439.4 1478.6C431.7 1477.8 422.7 1476.4 419.5 1475.5C416.2 1474.7 412.6 1474.0 411.5 1474.0C410.4 1474.0 405.4 1472.9 400.5 1471.5C395.5 1470.1 388.1 1468.0 384.0 1466.9C379.9 1465.8 375.6 1464.5 374.5 1464.0C373.4 1463.4 368.7 1461.7 364.0 1460.0C322.3 1444.9 284.0 1422.6 252.4 1394.8C200.1 1348.9 163.5 1296.5 142.2 1237.0C139.4 1229.0 138.4 1225.8 133.0 1207.1C129.3 1194.3 125.1 1171.4 122.9 1151.5C121.6 1139.8 121.6 1088.1 122.9 1076.5C125.8 1051.4 127.3 1043.5 133.6 1018.9C146.1 969.9 179.7 905.7 209.5 873.5C211.2 871.7 217.0 865.4 222.5 859.5C237.8 843.0 260.8 822.9 277.0 811.9C280.6 809.5 285.1 806.3 287.0 804.8C310.7 786.9 359.5 761.4 392.9 749.5C437.9 733.4 486.2 730.7 527.5 741.9C586.8 757.9 632.2 804.9 644.7 863.2C647.7 877.1 647.2 908.3 643.8 922.0C639.3 939.8 632.6 956.7 624.9 969.1C618.0 980.4 617.9 980.5 609.2 989.4C591.3 1007.7 575.5 1018.3 504.0 1059.8C498.8 1062.8 490.9 1067.6 486.5 1070.5C455.1 1090.8 441.4 1097.0 431.2 1095.5C411.3 1092.5 405.3 1085.7 387.0 1045.5C380.0 1030.1 378.7 1026.8 375.9 1018.6C374.3 1013.6 372.6 1008.9 372.1 1008.1C367.7 1001.1 345.9 1038.0 337.3 1067.0C325.7 1106.2 328.1 1141.4 345.0 1179.2C374.4 1244.9 450.2 1282.6 519.2 1265.8C524.3 1264.6 524.2 1262.2 518.6 1256.2C505.6 1242.3 481.8 1210.3 474.8 1197.4C470.9 1190.1 470.5 1188.9 470.2 1180.2C469.8 1171.0 469.8 1170.7 473.5 1163.4C479.7 1151.3 477.0 1153.1 549.7 1110.3C561.2 1103.5 571.9 1097.2 573.5 1096.1C603.8 1076.6 623.8 1067.0 647.0 1060.8C660.7 1057.1 701.3 1057.4 715.5 1061.2C746.4 1069.5 767.5 1081.4 787.6 1101.7C807.6 1122.0 818.6 1141.8 827.3 1173.5C830.4 1184.7 830.6 1231.0 827.7 1243.0C826.6 1247.1 824.7 1254.9 823.4 1260.2C812.3 1304.9 785.1 1346.8 746.5 1378.6C703.2 1414.3 649.2 1445.3 601.0 1462.1C591.9 1465.3 571.0 1471.3 562.0 1473.2C534.5 1479.1 523.5 1480.2 486.5 1480.7C468.9 1480.9 454.3 1480.9 454.0 1480.7Z""",
    """M1203.0 1479.3C1181.6 1476.7 1158.4 1471.8 1139.5 1465.9C1106.0 1455.5 1056.4 1431.4 1028.8 1412.3C1024.2 1409.1 1017.9 1404.7 1014.6 1402.5C1011.4 1400.3 1004.0 1394.7 998.1 1390.0C992.3 1385.3 984.6 1379.3 981.0 1376.7C972.5 1370.4 954.3 1352.4 948.5 1344.6C922.3 1309.2 909.5 1282.2 900.9 1244.0C898.7 1234.4 898.5 1231.2 898.5 1207.5C898.5 1179.5 898.2 1181.9 905.0 1158.9C908.2 1148.2 917.7 1130.3 924.9 1121.3C926.4 1119.6 928.7 1116.5 930.3 1114.3C942.4 1097.4 969.8 1076.2 988.2 1069.5C1017.6 1058.6 1040.9 1055.2 1066.0 1058.0C1092.4 1060.9 1105.3 1066.7 1171.5 1106.0C1175.9 1108.6 1188.5 1116.0 1199.5 1122.5C1225.4 1137.8 1242.4 1148.5 1247.8 1153.0C1258.5 1161.8 1261.9 1179.5 1255.4 1193.0C1249.5 1205.3 1226.1 1238.0 1212.4 1252.9C1203.6 1262.5 1203.3 1265.3 1210.9 1266.5C1212.9 1266.8 1218.0 1267.7 1222.3 1268.5C1248.7 1273.5 1288.8 1266.3 1314.7 1251.9C1358.6 1227.4 1385.8 1190.7 1395.7 1142.5C1397.9 1131.4 1398.3 1095.5 1396.2 1085.0C1393.5 1071.4 1389.0 1057.1 1384.2 1047.0C1374.0 1025.6 1362.1 1008.0 1358.0 1008.0C1356.3 1008.0 1354.0 1011.8 1354.0 1014.5C1354.0 1017.3 1339.2 1052.4 1335.4 1058.5C1334.8 1059.6 1333.9 1061.5 1333.5 1062.8C1332.0 1067.8 1323.9 1080.8 1319.3 1085.3C1311.5 1093.2 1301.9 1096.7 1291.1 1095.7C1282.1 1094.9 1278.3 1092.9 1223.5 1059.8C1215.8 1055.2 1202.8 1047.4 1194.5 1042.5C1186.2 1037.7 1177.9 1032.7 1176.0 1031.5C1174.1 1030.2 1168.5 1026.9 1163.5 1024.0C1121.7 999.6 1095.5 966.1 1084.3 922.5C1081.4 911.1 1081.7 871.9 1084.8 859.0C1091.8 830.2 1102.7 811.6 1127.0 786.7C1135.0 778.5 1142.7 771.2 1144.2 770.4C1145.6 769.7 1150.3 766.5 1154.7 763.4C1170.9 751.6 1198.8 740.8 1222.2 737.1C1265.1 730.4 1318.3 739.2 1364.5 760.5C1416.5 784.5 1460.2 814.6 1498.9 852.8C1524.2 878.0 1539.0 896.5 1557.7 927.0C1567.2 942.3 1584.9 984.0 1589.4 1001.5C1590.2 1004.2 1591.9 1010.5 1593.4 1015.5C1610.1 1071.7 1610.2 1147.5 1593.6 1208.5C1587.9 1229.5 1583.0 1243.4 1574.9 1261.5C1551.8 1313.4 1517.3 1359.1 1472.6 1396.9C1417.9 1443.2 1353.6 1470.8 1280.2 1479.5C1263.8 1481.5 1220.0 1481.3 1203.0 1479.3Z""",
    """M658.5 722.9C616.9 719.5 582.9 701.1 547.7 663.1C527.3 641.0 508.2 612.4 502.0 594.6C501.0 591.8 499.2 586.8 498.0 583.5C495.1 575.6 492.3 565.3 490.5 555.6C489.7 551.3 488.6 546.1 488.0 544.1C484.1 529.6 484.2 456.6 488.1 434.5C488.7 431.2 489.8 424.7 490.5 420.0C497.8 373.6 515.4 329.9 545.6 283.0C580.0 229.5 639.6 176.9 695.5 150.5C738.9 130.0 787.7 116.9 833.0 113.5C906.5 107.9 969.5 119.6 1032.6 150.5C1048.2 158.1 1073.1 172.3 1081.4 178.4C1115.2 202.9 1147.5 234.1 1168.7 262.5C1174.0 269.6 1183.9 283.7 1185.4 286.5C1186.3 288.1 1188.5 291.8 1190.2 294.5C1194.6 301.7 1205.6 322.3 1206.5 325.0C1206.9 326.3 1208.9 330.9 1211.0 335.4C1217.8 350.0 1227.9 379.5 1232.4 398.2C1236.4 414.5 1238.3 424.0 1241.0 443.0C1242.6 453.2 1243.3 506.8 1242.1 520.9C1236.1 593.1 1198.5 657.4 1138.6 698.0C1124.4 707.6 1109.3 714.1 1088.0 719.7C1076.3 722.8 1048.0 723.8 1028.1 721.9C991.2 718.3 946.1 689.0 923.6 654.1C921.0 650.0 918.4 645.7 917.9 644.6C917.4 643.4 916.6 641.8 916.1 641.0C911.6 633.9 904.4 614.5 901.9 603.0C898.3 586.4 897.9 577.2 898.2 511.0C898.6 436.2 898.2 439.8 908.1 429.8C917.8 420.0 923.5 418.8 957.0 419.2C972.0 419.5 988.0 420.3 998.2 421.5C1018.5 423.7 1019.0 423.6 1015.9 415.7C1007.8 394.9 985.7 366.9 964.4 350.5C932.0 325.5 903.3 316.4 859.7 317.2C827.6 317.9 808.4 323.1 781.5 338.8C753.2 355.2 723.8 387.5 712.6 414.4C708.9 423.2 709.3 423.3 734.7 420.9C762.6 418.3 795.1 418.3 803.8 421.0C815.9 424.8 820.9 428.8 825.7 439.0L829.4 446.5L829.4 517.5C829.4 581.8 829.3 589.3 827.7 596.5C816.4 647.5 793.2 679.4 748.4 705.4C723.9 719.6 692.4 725.8 658.5 722.9Z"""
)
private val ease=CubicBezierEasing(.42f,0f,.58f,1f)
private fun fraction(t:Float,period:Float,offset:Float):Float{
    val x=(t+offset)%period
    return (if(x<0f)x+period else x)/period
}
private fun breath(p:Float)=ease.transform(if(p<=.5f)p*2f else (1f-p)*2f)
@Composable
fun HeartbeatLogo(phase:String, level:Float=0f, modifier:Modifier=Modifier.size(156.dp)){
    val busy=phase in setOf("Listening","Speaking","Connecting","Reconnecting","Processing speech","Working","Generating","Queued")
    val low=phase=="Error"||phase=="Unavailable"
    val paths=remember{lobeData.map{data->
        val p=PathParser.createPathFromPathData(data).asComposePath()
        p.fillType=PathFillType.EvenOdd
        p
    }}
    val mark=remember(paths){Path().apply{fillType=PathFillType.EvenOdd;paths.forEach{addPath(it)}}}
    val markBounds=remember(mark){mark.getBounds()}
    var time by remember{mutableFloatStateOf(0f)}
    LaunchedEffect(Unit){
        val start=withFrameNanos{it}
        while(true){withFrameNanos{time=(it-start)/1_000_000_000f}}
    }
    val brand=Color(0xFFF69915)
    val speaking=phase=="Speaking"
    val listening=phase=="Listening"
    val beatPeriod=if(low)2.8f else if(busy)1.05f else 1.7f
    fun heartbeat(t:Float):Float{
        val x=fraction(t,beatPeriod,0f)
        fun bump(c:Float,w:Float):Float{val d=(x-c)/w;return exp(-d*d)}
        return (bump(.13f,.073f)+.60f*bump(.31f,.082f)).coerceIn(0f,1f)
    }
    Box(modifier.semantics{contentDescription="Terhon"}.clip(androidx.compose.foundation.shape.CircleShape).background(Color.Black),contentAlignment=Alignment.Center){
        // The organism's light is a separate layer. The brand mark never changes hue.
        Canvas(Modifier.fillMaxSize()){
            val d=size.minDimension
            if(d<48.dp.toPx())return@Canvas
            val t=time
            val beat=heartbeat(t)
            val a=if(low).55f else 1f
            val center=Offset(size.width/2,size.height/2)
            val slow=(.5f+.5f*sin(t*1.3f))
            val warm=if(listening)Color(0xFFFFD88A) else if(speaking)Color(0xFFFFB356) else Color(0xFFFFC45B)
            val deep=if(low)Color(0xFF995B19) else if(busy)Color(0xFFFF681F) else Color(0xFFF28A17)
            val radius=d*(.49f+.065f*beat)
            val light=(if(busy).25f else .17f)+beat*.20f
            drawCircle(Brush.radialGradient(
                0f to warm.copy(alpha=light*.60f*a),
                .39f to lerp(warm,deep,slow).copy(alpha=light*.80f*a),
                .72f to deep.copy(alpha=light*.36f*a),
                1f to Color.Transparent,center=center,radius=radius
            ),radius,center)

        }
        Canvas(Modifier.fillMaxSize()){
            val t=time
            val beat=heartbeat(t)
            val d=size.minDimension
            val compact=d<64.dp.toPx()
            val opacity=if(low).58f else 1f
            // One rigid, synchronous double beat. All lobes keep their relative positions.
            val amplitude=if(compact).045f else if(busy).12f else .09f
            // Fit and center actual vector bounds, not the original SVG viewport.
            val f=(if(compact).64f else .65f)*(1f+amplitude*beat)
            val k=d*f/maxOf(markBounds.width,markBounds.height)
            translate(size.width/2,size.height/2){
                scale(k,k,pivot=Offset.Zero){
                    // Optical center of filled amber area, measured from the original mark.
                    // Lower lobes carry more visual weight than the upper lobe.
                    translate(-markBounds.center.x+markBounds.width*.0013f,-markBounds.center.y-markBounds.width*.072f){
                        drawPath(mark,brand,alpha=opacity)
                    }
                }
            }
        }
    }
}
