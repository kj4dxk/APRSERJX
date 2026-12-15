// SPDX-License-Identifier: AGPL-3.0-only
package org.aprserj64

import java.nio.file.Files
import java.security.MessageDigest
import java.util.HexFormat
import kotlin.test.*

class LinuxUpdatesTest {
    @Test fun verifiedPackageCanRestartBesideExistingSettings() {
        if (!System.getProperty("os.name").startsWith("Linux")) return
        val home=Files.createTempDirectory("aprs update with spaces ")
        try {
            val updates=Files.createDirectory(home.resolve(".updates"))
            val tmp=Files.createTempDirectory(updates,"staging-")
            val pkg=tmp.resolve("package")
            Files.createDirectories(pkg.resolve("DEBIAN"))
            Files.writeString(pkg.resolve("DEBIAN/control"),"Package: aprserjx\nVersion: 99.1\nMaintainer: Test <test@example.org>\nArchitecture: amd64\nDescription: update fixture\n")
            val bin=Files.createDirectories(pkg.resolve("opt/aprserjx/bin")).resolve("aprserjx")
            Files.writeString(bin,"#!/bin/sh\nprintf '%s' \"\$1\" > \"\$APRSERJX_HOME/launched\"\n")
            assertTrue(bin.toFile().setExecutable(true))
            val deb=tmp.resolve("test.deb")
            assertEquals(0, ProcessBuilder("dpkg-deb","--build",pkg.toString(),deb.toString()).start().waitFor())
            val version="2099.01.01.0001"
            val settings=Files.writeString(home.resolve("settings.toml"),"test = true\n")
            assertFailsWith<IllegalStateException> { LinuxUpdates.installVerifiedPackage(deb,tmp,updates,version,"incorrect") }
            assertFalse(Files.exists(updates.resolve(version)))
            val sha=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(deb)))
            LinuxUpdates.installVerifiedPackage(deb,tmp,updates,version,"sha256:"+sha)
            // Repair an incomplete prior staging attempt rather than activating it.
            val installed=updates.resolve(version).resolve("opt/aprserjx/bin/aprserjx")
            Files.writeString(installed,"broken staging")
            LinuxUpdates.installVerifiedPackage(deb,tmp,updates,version,"sha256:"+sha)
            assertTrue(Files.readString(installed).startsWith("#!/bin/sh"))
            Files.writeString(updates.resolve("active"),version)
            assertTrue(LinuxUpdates.launchInstalled(home,arrayOf("demo argument")))
            val result=home.resolve("launched")
            for (attempt in 1..100) { if (Files.exists(result) && Files.size(result)>0) break; Thread.sleep(20) }
            assertEquals("demo argument",Files.readString(result))
            assertEquals("test = true\n",Files.readString(settings))
        } finally { home.toFile().deleteRecursively() }
    }
}
