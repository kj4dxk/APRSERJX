package org.aprserj64

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.*
import org.aprsfoundation.core.AprsStation
import org.maplibre.compose.camera.CameraPosition
import kotlin.math.roundToInt

/** Stable Compose sprites above a Full-map snapshot; paths and shapes remain in the map. */
@Composable internal fun StationMapOverlay(camera:CameraPosition,stations:List<AprsStation>,labels:List<MapLabel>,symbols:Boolean,pixels:Int,labelText:(AprsStation)->String) {
    val density=LocalDensity.current.density
    BoxWithConstraints(Modifier.fillMaxSize().clipToBounds()) {
        val width=maxWidth.value.toDouble();val height=maxHeight.value.toDouble()
        Canvas(Modifier.fillMaxSize()) {
            fun drawAt(image:androidx.compose.ui.graphics.ImageBitmap,x:Double,y:Double,w:Int,h:Int) {
                drawImage(image,dstOffset=IntOffset((x*density).roundToInt(),(y*density).roundToInt()),dstSize=IntSize((w*density).roundToInt().coerceAtLeast(1),(h*density).roundToInt().coerceAtLeast(1)))
            }
            fun point(s:AprsStation)=mapScreenPoint(s.latitude,s.longitude,camera.center.latitude,camera.center.longitude,camera.zoom,width,height)
            stations.forEach {s->val (x,y)=point(s)
                if(x in -pixels.toDouble()..width+pixels && y in -pixels.toDouble()..height+pixels) {
                    if(symbols)drawAt(StationSymbols.bitmap(s.symbolTable,s.symbol,pixels),x-pixels/2.0,y-pixels/2.0,pixels,pixels)
                    else drawCircle(Color(0xff008577),6*density,Offset((x*density).toFloat(),(y*density).toFloat()))
                }
            }
            labels.forEach {(s,dx,dy)->val (x,y)=point(s);val image=StationSymbols.label(labelText(s));drawAt(image,x+dx-image.width/2.0,y+dy-image.height/2.0,image.width,image.height)}
        }
    }
}
