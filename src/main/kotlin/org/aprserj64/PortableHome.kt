// SPDX-License-Identifier: AGPL-3.0-only
package org.aprserj64

import java.nio.file.Files
import java.nio.file.Path

/** Everything belongs to the EXE's folder, even when a shortcut has another working directory. */
object PortableHome {
    fun resolve(): Path {
        val override = System.getenv("APRSERJX_HOME") ?: System.getProperty("aprserj64.home")
        if (override != null) return Path.of(override).toAbsolutePath().normalize()
        val data = Path.of(System.getenv("XDG_DATA_HOME") ?: Path.of(System.getProperty("user.home"), ".local", "share").toString(), "aprserjx")
        val binary = System.getProperty("jpackage.app-path")?.let(Path::of) ?: return data
        if (!binary.startsWith("/opt") && !binary.startsWith("/usr") && Files.isWritable(binary.parent)) return binary.parent
        Files.createDirectories(data)
        val launcher = data.resolve("aprserjx")
        if (!Files.exists(launcher, java.nio.file.LinkOption.NOFOLLOW_LINKS)) {
            try { Files.createSymbolicLink(launcher, binary) } catch (_: java.nio.file.FileAlreadyExistsException) {}
        }
        return data
    }
    fun prepare(root: Path) {
        listOf("data", "cache", "cache/tmp", "logs").forEach { Files.createDirectories(root.resolve(it)) }
    }
}

