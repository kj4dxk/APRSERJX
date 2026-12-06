// SPDX-License-Identifier: AGPL-3.0-only
package org.aprserj64

import java.nio.file.Files
import java.net.ServerSocket
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assume.assumeTrue
import kotlin.test.*

class LinuxGpsTest {
    @Test fun readsFixThroughRealGpsdDaemon(): Unit = runBlocking {
        assumeTrue(System.getProperty("os.name")=="Linux" && Files.isExecutable(java.nio.file.Path.of("/usr/sbin/gpsd")))
        ServerSocket(0).use {source->
            val gpsPort=ServerSocket(0).use {it.localPort}
            val sender=launch(Dispatchers.IO) {
                source.accept().use {socket->
                    try {while(isActive) {
                        socket.getOutputStream().write(rmc().toByteArray())
                        delay(300)
                    }} catch(_:java.io.IOException) { }
                }
            }
            val gpsd=ProcessBuilder("/usr/sbin/gpsd","-N","-n","-b","-S",gpsPort.toString(),"tcp://127.0.0.1:${source.localPort}")
                .redirectError(ProcessBuilder.Redirect.INHERIT).start()
            try {
                val settings=SettingsStore(Files.createTempDirectory("real-gpsd")).values.apply {
                    setProperty("position.source","gpsd")
                    setProperty("position.gpsd_endpoint","127.0.0.1:$gpsPort")
                }
                GpsReceiver(BeaconConfiguration(settings,emptyList()),this).use {receiver->
                    val fix=withTimeout(20000){receiver.reading.first {it.valid}}.position!!.fix
                    assertEquals(48.1173,fix.latitude,.0001)
                    assertEquals(11.5166667,fix.longitude,.0001)
                }
                val draft=PortWorkspaceDraft(settings,emptyList(),emptyList())
                val id=draft.importLegacyGps()
                val port=draft.devices.single {it.id==id}
                RadioPorts("N0CALL-1",settings,listOf(port.values.properties()),this).use {ports->
                    val reading=withTimeout(20000) {
                        while(!ports.gps(port.name).valid) delay(100)
                        ports.gps(port.name)
                    }
                    assertEquals(48.1173,reading.position!!.fix.latitude,.0001)
                    assertEquals("GPSD",port.protocol)
                    assertFalse(port.canTransmit)
                }
            } finally {
                gpsd.destroyForcibly();gpsd.waitFor();sender.cancel();source.close();sender.join()
            }
        }
    }

    private fun rmc(valid: Boolean=true): String {
        val now=ZonedDateTime.now(ZoneOffset.UTC)
        val body="GPRMC,${now.format(DateTimeFormatter.ofPattern("HHmmss"))},${if(valid) "A" else "V"},4807.038,N,01131.000,E,0.0,0.0,${now.format(DateTimeFormatter.ofPattern("ddMMyy"))},,,A"
        return "$"+body+"*"+body.fold(0){sum,c->sum xor c.code}.toString(16).padStart(2,'0').uppercase()+"\r\n"
    }

    @Test fun gpsdWatchNoiseLostFixAndReconnect(): Unit = runBlocking {
        ServerSocket(0).use {server->
            val settings=SettingsStore(Files.createTempDirectory("gpsd-reconnect")).values.apply {
                setProperty("position.source","gpsd")
                setProperty("position.gpsd_endpoint","127.0.0.1:${server.localPort}")
            }
            val watch=CompletableDeferred<String>()
            val send=java.util.concurrent.LinkedBlockingQueue<String>()
            val peer=launch(Dispatchers.IO) {
                repeat(2) {
                    server.accept().use {socket->
                        val request=socket.getInputStream().bufferedReader().readLine()
                        watch.complete(request)
                        while(isActive) {
                            val text=send.poll(1,java.util.concurrent.TimeUnit.SECONDS) ?: continue
                            if(text=="CLOSE") break
                            socket.getOutputStream().write(text.toByteArray())
                            socket.getOutputStream().flush()
                        }
                    }
                }
            }
            try {
                GpsReceiver(BeaconConfiguration(settings,emptyList()),this).use {receiver->
                    assertTrue(withTimeout(8000){watch.await()}.contains("\"nmea\":true"))
                    send.put("garbled wrong-baud bytes\r\n"+"x".repeat(300)+"\r\n"+rmc().replace(Regex("\\*[0-9A-F]{2}"),"*00"))
                    delay(300)
                    assertFalse(receiver.reading.value.valid)
                    send.put("receiver-prefix:"+rmc())
                    val first=withTimeout(8000){receiver.reading.first {it.valid}}.position!!
                    assertEquals(48.1173,first.fix.latitude,.0001)
                    send.put(rmc(false))
                    withTimeout(8000){receiver.reading.first {!it.valid && it.detail=="No GPS fix"}}
                    send.put("CLOSE")
                    withTimeout(8000){receiver.reading.first {it.detail=="GPS disconnected" || "reconnecting" in it.detail}}
                    send.put(rmc())
                    withTimeout(12000){receiver.reading.first {it.valid}}
                }
            } finally {peer.cancel();server.close();peer.join()}
        }
    }

    @Test fun serialReceiverReadsLinuxDevicePath() = runBlocking {
        assumeTrue(System.getProperty("os.name")=="Linux")
        val program="""
            import os, pty, time, datetime
            master, slave = pty.openpty()
            print(os.ttyname(slave), flush=True)
            while True:
                now=datetime.datetime.utcnow()
                body=now.strftime('GPRMC,%H%M%S,A,4807.038,N,01131.000,E,0.0,0.0,%d%m%y,,,A')
                check=0
                for b in body.encode(): check ^= b
                os.write(master, ('$'+body+'*%02X\r\n'%check).encode())
                time.sleep(.3)
        """.trimIndent()
        val tty=ProcessBuilder("python3","-u","-c",program).start()
        try {
            val settings=SettingsStore(Files.createTempDirectory("gps-path")).values
            settings.setProperty("position.source","gps_serial")
            settings.setProperty("position.serial_port",tty.inputStream.bufferedReader().readLine())
            GpsReceiver(BeaconConfiguration(settings,emptyList()),this).use { receiver ->
                val fix=withTimeout(12000){receiver.reading.first {it.valid}}.position!!.fix
                assertEquals(48.1173,fix.latitude,0.0001)
            }
        } finally { tty.destroyForcibly();tty.waitFor() }
        Unit
    }
}
