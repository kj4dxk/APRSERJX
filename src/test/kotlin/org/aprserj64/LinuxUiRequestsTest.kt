// SPDX-License-Identifier: AGPL-3.0-only
package org.aprserj64

import kotlin.test.*
import java.nio.file.Files
import java.net.ServerSocket
import java.awt.image.BufferedImage
import javax.imageio.ImageIO
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.aprsfoundation.core.*
import org.maplibre.compose.camera.CameraPosition
import org.maplibre.spatialk.geojson.Position

class LinuxUiRequestsTest {
 @Test fun enlargedIconsHaveMatchingHitTargetsAndPortableDisplayPreferences() {
  val station=AprsStation("N0CALL",0.0,0.0,'/','#',"",0)
  assertEquals(station,hitMapStation(listOf(station),emptyList(),427.0,300.0,0.0,0.0,8.0,800.0,600.0,64){80 to 20})
  assertNull(hitMapStation(listOf(station),emptyList(),427.0,300.0,0.0,0.0,8.0,800.0,600.0,24){80 to 20})
  val home=Files.createTempDirectory("linux-display-portable");val store=SettingsStore(home)
  mapOf("display.ui_scale" to "0.8","display.symbol_pixels" to "64","display.station_secondary" to "path","display.high_contrast" to "true","display.ribbon_hide_seconds" to "8").forEach {(k,v)->store.values.setProperty(k,v)}
  store.save();val saved=SettingsStore(home).values
  assertEquals("64",saved.getProperty("display.symbol_pixels"));assertEquals("path",saved.getProperty("display.station_secondary"))
  assertEquals("true",saved.getProperty("display.high_contrast"));assertEquals(0.8,saved.getProperty("display.ui_scale").toDouble())
 }
 @Test fun changingSourcesKeepsTheCurrentViewportAndConfiguredStationPosition() {
  AppModel(Files.createTempDirectory("map-source-view")).use {model->
   val latitude=model.settings.getProperty("position.latitude")
   model.recordMapView(49.2,-122.9,9.75)
   val source=NamedMapSource.parse("Test | https://tiles.example/{z}/{x}/{y}.png | Test")
   assertTrue(model.savePreferences(selectedMapSource(model.settings,source),model.entities))
   assertEquals(LastMapView(49.2,-122.9,9.75),model.currentMapView())
   assertEquals(latitude,model.settings.getProperty("position.latitude"))
  }
 }
 @Test fun internetIdentitiesRemainValidInReceiveMonitorsAndMetadata():Unit=runBlocking {
  val line="TEST-135>APRS,TCPIP*:!4912.00N/12254.00W>Internet position"
  val views=StationViews();views.receive("Internet feed",line,rf=false)
  assertTrue("TEST-135" in views.stations.value)
  val parent=CoroutineScope(SupervisorJob()+Dispatchers.Default)
  try {PacketMonitor(Files.createTempDirectory("internet-monitor"),parent).use {monitor->
   monitor.record("Internet feed","RX",line)
   assertFalse(monitor.entries.value.single().invalid)
  }}finally{parent.cancel()}
 }
 @Test fun namedSourcesRoundTripAndSelectionPreservesConnectionsAndOtherSources() {
  val home=Files.createTempDirectory("named-map-source")
  val store=SettingsStore(home)
  val source=NamedMapSource.parse("Local map | https://tiles.example/%z/%x/%y.png?x=a%2Fb&amp;v=2 | Local credit")
  val other=NamedMapSource.parse("Imagery | https://imagery.example/{z}/{x}/{y}.jpg | Imagery credit")
  store.values.setProperty("display.custom_map_sources",encodedNames(listOf(source.encoded(),other.encoded())))
  val endpoint=store.values.getProperty("endpoint")
  store.values.putAll(selectedMapSource(store.values,source));store.save()
  val p=SettingsStore(home).values
  assertEquals(listOf(source,other),namedMapSources(p));assertEquals(endpoint,p.getProperty("endpoint"))
  assertEquals(source.url,p.getProperty("map.tile_url"));assertEquals(source.attribution,p.getProperty("map.attribution"))
  assertContains(source.url,"{z}/{x}/{y}.png?x=a%2Fb&v=2")
  assertFails {NamedMapSource.parse("No slots | https://tiles.example/x.png")}
  assertFails {NamedMapSource.parse("File | file:///tmp/{z}/{x}/{y}.png")}
 }
 @Test fun builtInPresetsRestoreTileGeometryAndCreditsWithoutLosingEditedPresets() {
  val p=SettingsStore(Files.createTempDirectory("map-preset-credit")).values
  p.setProperty("map.project_preset_url","https://project.example/{z}/{x}/{y}.png")
  p.setProperty("map.osm_preset_url","https://osm.example/{z}/{x}/{y}.png")
  p.setProperty("map.tile_size","512");p.setProperty("map.maximum_zoom","24")
  p.setProperty("map.attribution","Other credit");p.setProperty("map.attribution_url","https://other.example/")
  p.setProperty("map.overlay_enabled","true");p.setProperty("map.underlay_enabled","true")
  val endpoint=p.getProperty("endpoint")
  for((label,key,maximum) in listOf(Triple("pdeffenb","project_preset_url","18"),Triple("OpenStreetMap","osm_preset_url","19"))) {
   val selected=selectedBuiltinMapSource(p,label,key)
   assertEquals(p.getProperty("map.$key"),selected.getProperty("map.tile_url"))
   assertEquals(ServicePreferences.defaultText("map.attribution"),selected.getProperty("map.attribution"))
   assertEquals(ServicePreferences.defaultText("map.attribution_url"),selected.getProperty("map.attribution_url"))
   assertEquals("256",selected.getProperty("map.tile_size"));assertEquals(maximum,selected.getProperty("map.maximum_zoom"))
   assertEquals("false",selected.getProperty("map.overlay_enabled"));assertEquals("false",selected.getProperty("map.underlay_enabled"))
   assertEquals(endpoint,selected.getProperty("endpoint"))
   assertEquals(p.getProperty("map.project_preset_url"),selected.getProperty("map.project_preset_url"))
  }
 }
 @Test fun standardXyzCacheExchangePreservesExistingTilesAndIgnoresBadPaths() {
  val home=Files.createTempDirectory("xyz-cache");val input=home.resolve("input");val cache=home.resolve("cache");val output=home.resolve("output")
  Files.createDirectories(input.resolve("2/1"))
  ImageIO.write(BufferedImage(2,2,BufferedImage.TYPE_INT_RGB),"png",input.resolve("2/1/3.png").toFile())
  Files.writeString(input.resolve("2/1/not-a-tile.png"),"invalid")
  assertEquals(1,exchangeXyz(cache,input,false,10))
  val bytes=Files.readAllBytes(cache.resolve("2/1/3.tile"))
  assertEquals(0,exchangeXyz(cache,input,false,10));assertContentEquals(bytes,Files.readAllBytes(cache.resolve("2/1/3.tile")))
  assertEquals(1,exchangeXyz(cache,output,true,10));assertContentEquals(bytes,Files.readAllBytes(output.resolve("2/1/3.png")))
  assertFails {exchangeXyz(cache,cache.resolve("nested"),true,10)}
 }
 @Test fun stationRowsAndMapReadoutsAreConfigurableWithoutChangingReceivedCoordinates() {
  val station=AprsStation("N0CALL",49.2,-122.9,'/','>',"Test comment",0)
  assertEquals("00:00:00 UTC",stationSubtitle(station,"time"))
  assertEquals("WIDE2-1",stationSubtitle(station,"path","WIDE2-1"))
  assertEquals("Test comment",stationSubtitle(station,"comment"));assertEquals("",stationSubtitle(station,"none"))
  assertContains(locationReadout(49.2,-122.9),"CN89")
  assertEquals(2.0 to 1.0,gridSpacing(10.0));assertEquals(49.2,station.latitude)
  val p=SettingsStore(Files.createTempDirectory("map-readout-position")).values
  p.setProperty("position.source","fixed");p.setProperty("position.latitude","49.2");p.setProperty("position.longitude","-122.9")
  assertEquals(49.2,readoutPosition(p,null,0)?.latitude)
  p.setProperty("position.source","gpsd");assertNull(readoutPosition(p,null,0))
 }
 @Test fun snapshotPreviewFollowsPanAndZoomWhileTheNextFrameIsRendering() {
  val frame=CameraPosition(center=Position(-122.9,49.2),zoom=8.0)
  val same=snapshotPreview(frame,frame,800.0,600.0)
  assertEquals(SnapshotPreview(1f,0f,0f),same)
  val moved=snapshotPreview(frame,frame.copy(center=offsetPosition(frame.center,8.0,80.0,-30.0)),800.0,600.0)
  assertEquals(-80f,moved.dx,.01f);assertEquals(30f,moved.dy,.01f)
  assertEquals(2f,snapshotPreview(frame,frame.copy(zoom=9.0),800.0,600.0).scale)
 }
 @Test fun overlayDigipeaterAndOrdinaryPositionsReachTheMapAcrossAllRadioProtocols():Unit=runBlocking {
  // Anonymized forms of the two reported aprx packets, retaining all wire-format distinctions.
  val lines=listOf("N0HOME>APRS,N0DIGI-12*,WIDE2-1:!3358.61N/07908.05Wy/A=000050Home",
   "N0DIGI-12>APN391,WIDE2-2:!3357.19NS07906.52W#PHG75302 W2, SCn-N, Wide n-N Digi")
  for(protocol in listOf("Simply(KISS)","AGW","TEXT")) ServerSocket(0).use {server->
   val settings=SettingsStore(Files.createTempDirectory("receive-all-radio")).values
   val p=PortPreferences.defaults(protocol).apply {
    setProperty("name","Test receiver");setProperty("transport","tcp");setProperty("endpoint","127.0.0.1:${server.localPort}")
    listOf("transmit","rf_to_is","is_to_rf","digipeater","beacon","messages","objects").forEach {setProperty(it,"false")}
    setProperty("monitor_raw","true")
   }
   val traffic=java.util.concurrent.CopyOnWriteArrayList<String>()
   RadioPorts("N0CALL-1",settings,listOf(p),this,{_,direction,text->traffic.add("$direction $text")}).use {radio->
    withContext(Dispatchers.IO){server.accept()}.use {socket->
     withTimeout(5000){radio.statuses.first {it.any {it.connected}}}
     for(line in lines) {
      val packet=assertNotNull(RadioPacket.parse(line))
      val data=when(protocol){"AGW"->Agw.packet(0,packet);"TEXT"->(line+"\r\n").toByteArray();else->Kiss.encode(packet,0)}
      socket.getOutputStream().write(data);socket.getOutputStream().flush()
     }
     val stations=withTimeout(7000){radio.stations.first {it.size==2}}
     assertEquals(setOf("N0HOME","N0DIGI-12"),stations.map {it.callsign}.toSet(),protocol)
     val digi=stations.single {it.callsign=="N0DIGI-12"};assertEquals('S',digi.symbolTable);assertEquals('#',digi.symbol)
     assertEquals(33+57.19/60,digi.latitude,1e-8)
     assertTrue(traffic.any {it.startsWith("RAW ")},protocol);assertFalse(traffic.any {it.startsWith("TX ")})
    }
   }
  }
 }
 @Test fun rawStreamsIncludeUndecodableInputWithoutClassifyingItAsAnInvalidAprsPacket():Unit=runBlocking {
  val parent=CoroutineScope(SupervisorJob()+Dispatchers.Default)
  try {PacketMonitor(Files.createTempDirectory("raw-monitor"),parent).use {monitor->
   val text=rawInputText(byteArrayOf(0,13,10,65,(-1).toByte()));assertEquals("<00><0d><0a>A<ff>",text)
   monitor.record("Receiver","RAW",text)
   assertFalse(monitor.entries.value.single().invalid)
   assertTrue(PacketStream("Receiver","ALL").matches(monitor.entries.value.single()))
   assertTrue(Files.readString(monitor.export(monitor.entries.value)).startsWith("# "))
  }}finally{parent.cancel()}
 }
}
