// SPDX-License-Identifier: AGPL-3.0-only
package org.aprserj64

import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.flow.conflate
import org.maplibre.compose.camera.CameraPosition
import androidx.compose.ui.awt.ComposeWindow

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.DpSize
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import org.maplibre.compose.camera.CameraUpdate
import org.maplibre.compose.desktop.*
import org.maplibre.compose.map.*
import org.maplibre.compose.style.BaseStyle
import org.maplibre.compose.util.MaplibreComposable
import org.maplibre.spatialk.geojson.Position
import kotlin.math.*

internal val SoftwareMap = compositionLocalOf { false }

@Composable internal fun LinuxMapHost(window: ComposeWindow, snapshots: Boolean = true, content: @Composable () -> Unit) {
    val sessionType=remember {System.getenv("XDG_SESSION_TYPE")}
    val waylandDisplay=remember {System.getenv("WAYLAND_DISPLAY")}
    val forced=remember {System.getenv("APRSERJX_SOFTWARE_MAP")=="1"}
    fun compatiblePresentation()=useSnapshotMap(snapshots,window.renderApi.name,sessionType,waylandDisplay,forced)
    val software by produceState(compatiblePresentation(), window, snapshots) {
        while (true) {
            // Snapshots avoid Vulkan/OpenGL external-memory interop, which is
            // unavailable with common Mesa/VM graphics drivers.
            value = compatiblePresentation()
            delay(1000)
        }
    }
    CompositionLocalProvider(SoftwareMap provides software) {
        ProvideMapPresentationHost(host=rememberAwtComposeMapPresentationHost(window), content=content)
    }
}

internal suspend fun MapState.moveLinuxCamera(software: Boolean, update: CameraUpdate) {
    if (software) setCameraPosition(cameraPosition.copy(center=update.center ?: cameraPosition.center,
        zoom=update.zoom ?: cameraPosition.zoom))
    else animateCamera(update)
}

internal fun offsetPosition(center: Position, zoom: Double, dx: Double, dy: Double): Position {
    val world = 512.0 * 2.0.pow(zoom)
    val longitude = ((center.longitude + dx / world * 360 + 180) % 360 + 360) % 360 - 180
    val mercator = asinh(tan(Math.toRadians(center.latitude.coerceIn(-85.05113,85.05113)))) - dy/world*2*PI
    return Position(longitude, Math.toDegrees(atan(sinh(mercator.coerceIn(-PI, PI)))))
}

internal fun cursorZoomCenter(center:Position,oldZoom:Double,newZoom:Double,dx:Double,dy:Double):Position {
    val target=offsetPosition(center,oldZoom,dx,dy)
    return offsetPosition(target,newZoom,-dx,-dy)
}

internal data class SnapshotPreview(val scale:Float,val dx:Float,val dy:Float)
internal fun snapshotPreview(frame:CameraPosition,target:CameraPosition,width:Double,height:Double):SnapshotPreview {
 val point=mapScreenPoint(frame.center.latitude,frame.center.longitude,target.center.latitude,target.center.longitude,target.zoom,width,height)
 return SnapshotPreview(2.0.pow(target.zoom-frame.zoom).toFloat(),(point.first-width/2).toFloat(),(point.second-height/2).toFloat())
}

@Composable internal fun SoftwareMapImage(
    state: MapState, style: BaseStyle, revision: Any?, minZoom: Double, maxZoom: Double,
    tapped: (Position) -> Unit = {}, layers: @Composable @MaplibreComposable () -> Unit = {}
) {
    val currentLayers = rememberUpdatedState(layers)
    val snapshotter = remember(style) { DefaultMapRuntime.instance.createSnapshotter(style) { currentLayers.value() } }
    DisposableEffect(snapshotter) { onDispose { snapshotter.close() } }
    var image by remember { mutableStateOf<ImageBitmap?>(null) }
    var failure by remember { mutableStateOf("") }
    val density = LocalDensity.current
    val camera = state.cameraPosition
    var frameCamera by remember {mutableStateOf<CameraPosition?>(null)}
    val currentRevision=rememberUpdatedState(revision)
    val tap by rememberUpdatedState(tapped)
    BoxWithConstraints(Modifier.fillMaxSize().clipToBounds().pointerInput(state) {
        detectDragGestures { change, delta ->
            change.consume()
            val c = state.cameraPosition
            state.setCameraPosition(c.copy(center=offsetPosition(c.center,c.zoom,-delta.x/density.density.toDouble(),-delta.y/density.density.toDouble())))
        }
    }.pointerInput(state) {
        detectTapGestures { p ->
            val c=state.cameraPosition
            tap(offsetPosition(c.center,c.zoom,(p.x-size.width/2.0)/density.density,(p.y-size.height/2.0)/density.density))
        }
    }.pointerInput(state,minZoom,maxZoom) {
        awaitPointerEventScope {
            while (true) {
                val event=awaitPointerEvent()
                if(event.type==PointerEventType.Scroll){
                    val change=event.changes.first()
                    val c=state.cameraPosition
                    val zoom=(c.zoom-change.scrollDelta.y).coerceIn(minZoom,maxZoom)
                    state.setCameraPosition(c.copy(zoom=zoom,center=cursorZoomCenter(c.center,c.zoom,zoom,
                        (change.position.x-size.width/2.0)/density.density,(change.position.y-size.height/2.0)/density.density)))
                    change.consume()
                }
            }
        }
    }) {
        val extent = DpSize(maxWidth,maxHeight)
        LaunchedEffect(snapshotter,extent,density) {
            if(extent.width.value<=0 || extent.height.value<=0) return@LaunchedEffect
            snapshotFlow {state.cameraPosition to currentRevision.value}.conflate().collect {
                delay(33)
                val target=state.cameraPosition
                try {
                    val captured=snapshotter.capture(extent) {cameraPosition=target;this.density=density}
                    image=captured;frameCamera=target;failure=""
                    if(System.getProperty("aprserj64.probe")=="true")println("MAP_SOFTWARE_FRAME ${captured.width}x${captured.height}")
                } catch(e:CancellationException){throw e}
                catch(e:Exception){failure=e.message?:"Map image unavailable"}
            }
        }
        image?.let {
            val preview=frameCamera?.let {frame->snapshotPreview(frame,camera,maxWidth.value.toDouble(),maxHeight.value.toDouble())}
            Image(it,"Station map",Modifier.fillMaxSize().graphicsLayer {
                scaleX=preview?.scale?:1f;scaleY=preview?.scale?:1f
                translationX=(preview?.dx?:0f)*density.density;translationY=(preview?.dy?:0f)*density.density
            })
        }
        if(failure.isNotBlank()) HelpText(failure,Modifier.align(androidx.compose.ui.Alignment.BottomStart))
    }
}
