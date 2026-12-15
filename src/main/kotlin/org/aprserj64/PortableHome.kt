// SPDX-License-Identifier: AGPL-3.0-only
package org.aprserj64

import java.nio.file.Files
import java.nio.file.Path

/** Everything belongs to the EXE's folder, even when a shortcut has another working directory. */
object PortableHome {
    fun resolve(): Path {
        val legacy = Path.of(System.getenv("XDG_DATA_HOME") ?: Path.of(System.getProperty("user.home"), ".local", "share").toString(), "aprserjx")
        val data = Path.of(System.getProperty("user.home"), "APRSERJX")
        val override = System.getenv("APRSERJX_HOME") ?: System.getProperty("aprserj64.home")
        if (override != null) return resolveOverride(Path.of(override).toAbsolutePath().normalize(),legacy,data)
        val binary = System.getProperty("jpackage.app-path")?.let(Path::of)
        if(binary==null) return data
        if (!binary.startsWith("/opt") && !binary.startsWith("/usr") && Files.isWritable(binary.parent)) return binary.parent
        migrate(legacy,data)
        Files.createDirectories(data)
        val launcher = data.resolve("aprserjx")
        if (!Files.exists(launcher, java.nio.file.LinkOption.NOFOLLOW_LINKS)) {
            try { Files.createSymbolicLink(launcher, binary) } catch (_: java.nio.file.FileAlreadyExistsException) {}
        }
        return data
    }
    internal fun resolveOverride(override:Path,legacy:Path,target:Path):Path {
        // Older in-app updaters pass the old default as an override. Migrate it
        // too; the compatibility link keeps the running update's resources valid.
        if(override==legacy && !Files.exists(target) && Files.isDirectory(legacy)) migrate(legacy,target)
        return if(Files.isSymbolicLink(override))override.toRealPath() else override
    }
    internal fun migrate(legacy:Path,target:Path) {
        if(Files.exists(target) || !Files.isDirectory(legacy)) return
        // Keep settings, logs, databases, caches and installed updates together.
        // A failed move leaves the original directory intact and startup reports it.
        Files.move(legacy,target)
        // Retain old shortcuts and absolute paths inside existing configurations.
        Files.createSymbolicLink(legacy,target.toAbsolutePath())
    }
    fun prepare(root: Path) {
        listOf("data", "cache", "cache/tmp", "logs").forEach { Files.createDirectories(root.resolve(it)) }
    }
}
