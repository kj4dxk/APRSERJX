// SPDX-License-Identifier: AGPL-3.0-only
package org.aprserj64

import java.nio.file.Files
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assume.assumeTrue
import kotlin.test.*

class LinuxGpsTest {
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
