// SPDX-License-Identifier: AGPL-3.0-only
package org.aprserj64

import java.io.InputStream
import java.io.OutputStream
import java.io.IOException
import java.net.URI
import java.net.http.*
import java.nio.file.*
import java.nio.file.StandardCopyOption.*
import java.security.MessageDigest
import java.time.Duration
import java.util.HexFormat
import java.util.concurrent.*
import kotlinx.serialization.json.*

internal data class LinuxUpdateRelease(val version:String,val url:String,val digest:String,val rpm:Boolean)

internal object LinuxUpdates {
    private val versionFormat=Regex("""\d{4}\.\d{2}\.\d{2}\.\d{4}""")
    private val client=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(20)).followRedirects(HttpClient.Redirect.NORMAL).build()
    private fun engine(home:Path,version:String)=home.resolve(".updates/$version/opt/aprserjx/bin/aprserjx")
    private fun interrupted() {if(Thread.currentThread().isInterrupted)throw InterruptedException("Update cancelled")}

    fun launchInstalled(home:Path,args:Array<String>,waitForExit:Boolean=false):Boolean {
        val marker=home.resolve(".updates/active")
        if(!Files.isRegularFile(marker))return false
        val version=Files.readString(marker).trim()
        if(!versionFormat.matches(version) || version<=AppVersion.value)return false
        val binary=engine(home,version)
        if(!Files.isExecutable(binary) || System.getProperty("jpackage.app-path")==binary.toString())return false
        val runtime=System.getenv("XDG_RUNTIME_DIR")?.let(Path::of)
        val managed=System.getenv("INVOCATION_ID")!=null && runtime!=null && Files.isDirectory(runtime.resolve("systemd")) && Files.isExecutable(Path.of("/usr/bin/systemd-run"))
        if(managed) {
            // A child in the old app's service is killed when that service ends.
            // Put the replacement in its own desktop-session service instead.
            val sessionKeys=listOf("DISPLAY","WAYLAND_DISPLAY","XAUTHORITY","DBUS_SESSION_BUS_ADDRESS","XDG_RUNTIME_DIR","XDG_SESSION_TYPE","XDG_CURRENT_DESKTOP","JAVA_TOOL_OPTIONS","APRSERJX_QA_METRICS")
            val environment=sessionKeys.mapNotNull {key->System.getenv(key)?.let {key to it}}.toMap().toMutableMap()
            environment["APRSERJX_HOME"]=home.toString()
            if(waitForExit)environment["APRSERJX_WAIT_PID"]=ProcessHandle.current().pid().toString()
            val unit="aprserjx-update-"+java.util.UUID.randomUUID()
            val command=listOf("/usr/bin/systemd-run","--user","--collect","--quiet","--no-block","--unit=$unit","--property=UnsetEnvironment=_JPACKAGE_LAUNCHER"+if(waitForExit)"" else " APRSERJX_WAIT_PID")+
                environment.map {(key,value)->"--setenv=$key=$value"}+listOf("--",binary.toString())+args
            Files.createDirectories(home.resolve("logs"))
            val starter=ProcessBuilder(command).apply {
                // Tests may use a separate session bus for an isolated display;
                // contact the real user service manager, preserving the app bus above.
                this.environment()["DBUS_SESSION_BUS_ADDRESS"]="unix:path=${runtime.resolve("bus")}"
                redirectErrorStream(true);redirectOutput(ProcessBuilder.Redirect.appendTo(home.resolve("logs/update-restart.log").toFile()))
            }.start()
            if(!starter.waitFor(5,TimeUnit.SECONDS)){starter.destroyForcibly();error("The desktop session did not accept the restart. Try Restart now again.")}
            check(starter.exitValue()==0){"Unable to start the updated application in the desktop session. Try Restart now or choose Later."}
            return true
        }
        ProcessBuilder(listOf(binary.toString())+args).apply {
            environment()["APRSERJX_HOME"]=home.toString()
            environment().remove("_JPACKAGE_LAUNCHER")
            if(waitForExit)environment()["APRSERJX_WAIT_PID"]=ProcessHandle.current().pid().toString()
            else environment().remove("APRSERJX_WAIT_PID")
            inheritIO()
        }.start()
        return true
    }

    fun checkLatest(apiUrl:String):LinuxUpdateRelease {
        val response=send(HttpRequest.newBuilder(URI(apiUrl)).timeout(Duration.ofSeconds(30)).GET().build(),HttpResponse.BodyHandlers.ofString())
        check(response.statusCode()==200){"GitHub returned HTTP ${response.statusCode()}."}
        return parseRelease(response.body(),Files.isExecutable(Path.of("/usr/bin/rpm")) && !Files.isExecutable(Path.of("/usr/bin/dpkg-deb")))
    }

    internal fun parseRelease(json:String,rpm:Boolean):LinuxUpdateRelease {
        val release=Json.parseToJsonElement(json).jsonObject
        require(release["draft"]?.jsonPrimitive?.booleanOrNull!=true && release["prerelease"]?.jsonPrimitive?.booleanOrNull!=true){"A stable release is not available."}
        val version=release.getValue("tag_name").jsonPrimitive.content.removePrefix("v")
        require(versionFormat.matches(version)){"Unrecognized release tag."}
        val pattern=if(rpm)Regex("""aprserjx[-_][0-9.]+.*\.x86_64\.rpm""") else Regex("""aprserjx_[0-9.]+_amd64\.deb""")
        val asset=release.getValue("assets").jsonArray.map {it.jsonObject}.singleOrNull {pattern.matches(it.getValue("name").jsonPrimitive.content)}
            ?: error("The release package for this Linux system is missing or ambiguous.")
        val name=asset.getValue("name").jsonPrimitive.content
        val url=asset.getValue("browser_download_url").jsonPrimitive.content
        require(url=="https://github.com/kj4dxk/APRSERJX/releases/download/${release.getValue("tag_name").jsonPrimitive.content}/$name"){"The package is not from the selected official release."}
        val digest=asset["digest"]?.jsonPrimitive?.content.orEmpty()
        require(Regex("sha256:[0-9a-f]{64}").matches(digest)){"Release checksum unavailable."}
        return LinuxUpdateRelease(version,url,digest,rpm)
    }

    private fun <T> send(request:HttpRequest,handler:HttpResponse.BodyHandler<T>):HttpResponse<T> {
        val pending=client.sendAsync(request,handler)
        try {return pending.get()} finally {if(!pending.isDone)pending.cancel(true)}
    }

    /** Download/extract only. Activation happens after the UI accepts successful completion. */
    fun downloadAndVerify(home:Path,release:LinuxUpdateRelease,progress:(String)->Unit={}) {
        val updates=Files.createDirectories(home.resolve(".updates"))
        val staging=Files.createTempDirectory(updates,"download-")
        try {
            interrupted()
            val pkg=staging.resolve(if(release.rpm)"update.rpm" else "update.deb")
            progress("Downloading ${release.version}…")
            val response=send(HttpRequest.newBuilder(URI(release.url)).timeout(Duration.ofMinutes(10)).GET().build(),HttpResponse.BodyHandlers.ofInputStream())
            response.body().use {input->
                check(response.statusCode()==200){"Download returned HTTP ${response.statusCode()}."}
                Files.newOutputStream(pkg).use {output->copyDownload(input,output,response.headers().firstValueAsLong("Content-Length").orElse(-1),progress={bytes,total->
                    val size="%.1f".format(java.util.Locale.ROOT,bytes/1048576.0)
                    progress("Downloading ${release.version}: $size MiB"+if(total>0)" (${(bytes*100/total).coerceIn(0,100)}%)" else "")
                })}
            }
            interrupted();progress("Verifying ${release.version}…")
            installVerifiedPackage(pkg,staging,updates,release.version,release.digest) {progress("Preparing ${release.version}…")}
            interrupted()
            Files.writeString(updates.resolve(release.version).resolve(".verified-sha256"),release.digest)
        } finally {staging.toFile().deleteRecursively()}
    }

    internal fun copyDownload(input:InputStream,output:OutputStream,total:Long,progress:(Long,Long)->Unit,stallSeconds:Long=30) {
        val reader=Executors.newSingleThreadExecutor {r->Thread(r,"aprserjx-update-download").apply {isDaemon=true}}
        val buffer=ByteArray(128*1024);var bytes=0L;var reported=0L
        val deadline=System.nanoTime()+TimeUnit.MINUTES.toNanos(10)
        try {
            while(true) {
                interrupted()
                check(System.nanoTime()<deadline){"Download timed out. Check your connection and try again."}
                val pending=reader.submit<Int> {input.read(buffer)}
                val count=try {pending.get(stallSeconds,TimeUnit.SECONDS)}
                    catch(e:TimeoutException){pending.cancel(true);throw IOException("Download stalled. Check your connection and try again.",e)}
                    catch(e:ExecutionException){throw IOException("Unable to download the update. Check your connection and try again.",e.cause)}
                    finally {if(!pending.isDone)pending.cancel(true)}
                if(count<0)break
                output.write(buffer,0,count);bytes+=count
                val now=System.nanoTime()
                if(now-reported>=TimeUnit.SECONDS.toNanos(1)){progress(bytes,total);reported=now}
            }
            check(total<0 || bytes==total){"The download was incomplete. Please try again."}
            interrupted();progress(bytes,total)
        } finally {reader.shutdownNow()}
    }

    fun isStaged(home:Path,release:LinuxUpdateRelease)=Files.isExecutable(engine(home,release.version)) &&
        runCatching {Files.readString(home.resolve(".updates/${release.version}/.verified-sha256"))==release.digest}.getOrDefault(false)

    fun activate(home:Path,release:LinuxUpdateRelease) {
        check(isStaged(home,release)){"The verified update is no longer available. Check for updates again."}
        val updates=home.resolve(".updates");val temp=Files.createTempFile(updates,".active-",".tmp")
        try {Files.writeString(temp,release.version);Files.move(temp,updates.resolve("active"),ATOMIC_MOVE,REPLACE_EXISTING)}
        finally {Files.deleteIfExists(temp)}
    }

    // Retain the former entry point for scripted callers; the UI uses separate steps.
    fun installLatest(home:Path,args:Array<String>,apiUrl:String,restart:Boolean=true):Boolean {
        val release=checkLatest(apiUrl)
        if(release.version<=AppVersion.value)return false
        downloadAndVerify(home,release);activate(home,release)
        if(restart)check(launchInstalled(home,args,waitForExit=true)){"Unable to start updated application."}
        return true
    }

    internal fun installVerifiedPackage(pkg:Path,staging:Path,updates:Path,version:String,digest:String,extracting:()->Unit={}) {
        require(versionFormat.matches(version))
        val hash=MessageDigest.getInstance("SHA-256")
        Files.newInputStream(pkg).use {stream->val buffer=ByteArray(128*1024);while(true){interrupted();val n=stream.read(buffer);if(n<0)break;hash.update(buffer,0,n)}}
        check("sha256:"+HexFormat.of().formatHex(hash.digest())==digest){"Download checksum mismatch. Please check for updates again."}
        interrupted();extracting()
        val unpacked=staging.resolve("unpacked")
        val processes=if(pkg.fileName.toString().endsWith(".rpm")) {
            Files.createDirectories(unpacked)
            ProcessBuilder.startPipeline(listOf(ProcessBuilder("rpm2cpio",pkg.toString()).redirectError(ProcessBuilder.Redirect.INHERIT),
                ProcessBuilder("cpio","-id","--quiet","--no-absolute-filenames").directory(unpacked.toFile()).redirectError(ProcessBuilder.Redirect.INHERIT)))
        } else listOf(ProcessBuilder("dpkg-deb","-x",pkg.toString(),unpacked.toString()).inheritIO().start())
        try {check(processes.map {it.waitFor()}.all {it==0}){"Package extraction failed. Check free disk space and the package tools."}}
        finally {val alive=processes.filter {it.isAlive};alive.forEach {it.destroyForcibly()};alive.forEach {runCatching {it.waitFor()}}}
        interrupted()
        check(Files.isExecutable(unpacked.resolve("opt/aprserjx/bin/aprserjx"))){"The downloaded package has no application launcher."}
        val target=updates.resolve(version)
        val backup=staging.resolve("previous-package")
        if(Files.exists(target))Files.move(target,backup,ATOMIC_MOVE)
        try {Files.move(unpacked,target,ATOMIC_MOVE)}
        catch(e:Exception){if(Files.exists(backup))Files.move(backup,target,ATOMIC_MOVE);throw e}
    }
}
