// SPDX-License-Identifier: AGPL-3.0-only
package org.aprserj64

import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption.*
import java.security.MessageDigest
import java.time.Duration
import java.util.HexFormat
import kotlinx.serialization.json.*

internal object LinuxUpdates {
    private val versionFormat = Regex("""\d{4}\.\d{2}\.\d{2}\.\d{4}""")
    private val client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(20))
        .followRedirects(HttpClient.Redirect.NORMAL).build()

    private fun engine(home: Path, version: String) =
        home.resolve(".updates").resolve(version).resolve("opt/aprserjx/bin/aprserjx")

    fun launchInstalled(home: Path, args: Array<String>, waitForExit: Boolean = false): Boolean {
        val marker = home.resolve(".updates/active")
        if (!Files.isRegularFile(marker)) return false
        val version = Files.readString(marker).trim()
        if (!versionFormat.matches(version) || version <= AppVersion.value) return false
        val binary = engine(home, version)
        if (!Files.isExecutable(binary) || System.getProperty("jpackage.app-path") == binary.toString()) return false
        ProcessBuilder(listOf(binary.toString()) + args).apply {
            environment()["APRSERJX_HOME"] = home.toString()
            // jpackage marks its own JVM invocation. Inheriting this bypasses
            // the child launcher's configuration and prints Java usage instead.
            environment().remove("_JPACKAGE_LAUNCHER")
            if (waitForExit) environment()["APRSERJX_WAIT_PID"] = ProcessHandle.current().pid().toString()
            else environment().remove("APRSERJX_WAIT_PID")
            inheritIO()
        }.start()
        return true
    }

    fun installLatest(home: Path, args: Array<String>, apiUrl: String, restart: Boolean = true): Boolean {
        val api = URI(apiUrl)
        val request = HttpRequest.newBuilder(api).timeout(Duration.ofSeconds(30)).GET().build()
        val response = client.send(request, HttpResponse.BodyHandlers.ofString())
        check(response.statusCode() == 200) { "GitHub returned HTTP ${response.statusCode()}." }
        val release = Json.parseToJsonElement(response.body()).jsonObject
        val version = release.getValue("tag_name").jsonPrimitive.content.removePrefix("v")
        require(versionFormat.matches(version)) { "Unrecognized release tag." }
        if (version <= AppVersion.value) return false
        val rpm=Files.isExecutable(Path.of("/usr/bin/rpm")) && !Files.isExecutable(Path.of("/usr/bin/dpkg-deb"))
        val pattern=if(rpm) Regex("""aprserjx[-_][0-9.]+.*\.x86_64\.rpm""") else Regex("""aprserjx_[0-9.]+_amd64\.deb""")
        val asset = release.getValue("assets").jsonArray.map { it.jsonObject }.single {
            pattern.matches(it.getValue("name").jsonPrimitive.content)
        }
        val url = asset.getValue("browser_download_url").jsonPrimitive.content
        require(url.startsWith("https://github.com/kj4dxk/APRSERJX/releases/download/", ignoreCase=true))
        val digest = asset.getValue("digest").jsonPrimitive.content
        require(Regex("sha256:[0-9a-f]{64}").matches(digest)) { "Release checksum unavailable." }
        val updates = Files.createDirectories(home.resolve(".updates"))
        val staging = Files.createTempDirectory(updates, "download-")
        try {
            val deb = staging.resolve(if(rpm) "update.rpm" else "update.deb")
            val download = client.send(HttpRequest.newBuilder(URI(url)).timeout(Duration.ofMinutes(10)).GET().build(),
                HttpResponse.BodyHandlers.ofFile(deb))
            check(download.statusCode() == 200) { "Download returned HTTP ${download.statusCode()}." }
            installVerifiedPackage(deb, staging, updates, version, digest)
            val active = updates.resolve("active")
            val previous = if (Files.isRegularFile(active)) Files.readString(active) else null
            val marker = Files.writeString(staging.resolve("active"), version)
            Files.move(marker, updates.resolve("active"), ATOMIC_MOVE, REPLACE_EXISTING)
            try {
                if(restart) check(launchInstalled(home,args,waitForExit=true)) { "Unable to start updated application." }
            } catch (failure: Exception) {
                if (previous == null) Files.deleteIfExists(active)
                else Files.move(Files.writeString(marker, previous), active, ATOMIC_MOVE, REPLACE_EXISTING)
                throw failure
            }
            return true
        } finally {
            staging.toFile().deleteRecursively()
        }
    }

    internal fun installVerifiedPackage(deb: Path, staging: Path, updates: Path, version: String, digest: String) {
        require(versionFormat.matches(version))
        val hash = MessageDigest.getInstance("SHA-256")
        Files.newInputStream(deb).use { stream ->
            java.security.DigestInputStream(stream, hash).transferTo(java.io.OutputStream.nullOutputStream())
        }
        check("sha256:" + HexFormat.of().formatHex(hash.digest()) == digest) { "Download checksum mismatch." }
        val unpacked = staging.resolve("unpacked")
        if(deb.fileName.toString().endsWith(".rpm")) {
            Files.createDirectories(unpacked)
            val processes=ProcessBuilder.startPipeline(listOf(
                ProcessBuilder("rpm2cpio",deb.toString()).redirectError(ProcessBuilder.Redirect.INHERIT),
                ProcessBuilder("cpio","-id","--quiet","--no-absolute-filenames").directory(unpacked.toFile()).redirectError(ProcessBuilder.Redirect.INHERIT)))
            check(processes.map {it.waitFor()}.all {it==0}) {"RPM extraction failed; install rpm2cpio and cpio."}
        } else check(ProcessBuilder("dpkg-deb", "-x", deb.toString(), unpacked.toString()).inheritIO().start().waitFor() == 0) { "Package extraction failed." }
        require(Files.isExecutable(unpacked.resolve("opt/aprserjx/bin/aprserjx")))
        if (!Files.exists(updates.resolve(version))) Files.move(unpacked, updates.resolve(version), ATOMIC_MOVE)
    }
}
