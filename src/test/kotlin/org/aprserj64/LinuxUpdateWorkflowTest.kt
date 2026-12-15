package org.aprserj64

import java.nio.file.Files
import java.io.*
import java.util.concurrent.*
import kotlin.test.*
import kotlinx.serialization.json.*
import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress

class LinuxUpdateWorkflowTest {
 private val version="2099.01.01.0001"
 private val digest="sha256:"+"a".repeat(64)
 private fun metadata(tag:String=version,badUrl:Boolean=false,prerelease:Boolean=false)=buildJsonObject {
  put("tag_name",tag);put("prerelease",prerelease);put("draft",false)
  putJsonArray("assets") {for(name in listOf("aprserjx_99.1.1_amd64.deb","aprserjx-99.1.1-1.x86_64.rpm"))addJsonObject {
   put("name",name);put("digest",digest);put("browser_download_url","https://github.com/kj4dxk/APRSERJX/releases/download/${if(badUrl)"2099.01.02.0001" else tag}/$name")
  }}
 }.toString()
 @Test fun checksMetadataWithoutDownloadingOrCreatingAnUpdate() {
  val server=HttpServer.create(InetSocketAddress("127.0.0.1",0),0);val requests=java.util.concurrent.atomic.AtomicInteger()
  server.createContext("/latest"){exchange->requests.incrementAndGet();val bytes=metadata().toByteArray();exchange.sendResponseHeaders(200,bytes.size.toLong());exchange.responseBody.use {it.write(bytes)}}
  server.start()
  try {val release=LinuxUpdates.checkLatest("http://127.0.0.1:${server.address.port}/latest");assertEquals(version,release.version);assertEquals(1,requests.get())} finally {server.stop(0)}
 }
 @Test fun packageSelectionBindsVersionAssetAndChecksumToTheOfficialRelease() {
  assertFalse(LinuxUpdates.parseRelease(metadata(),false).rpm)
  assertTrue(LinuxUpdates.parseRelease(metadata(),true).url.endsWith(".rpm"))
  assertFailsWith<IllegalArgumentException>{LinuxUpdates.parseRelease(metadata(badUrl=true),false)}
  assertFailsWith<IllegalArgumentException>{LinuxUpdates.parseRelease(metadata(prerelease=true),false)}
  assertFailsWith<IllegalArgumentException>{LinuxUpdates.parseRelease(metadata().replace(digest,"unknown"),false)}
 }
 @Test fun streamingReportsProgressAndRejectsIncompleteDownloads() {
  val data=ByteArray(500000){(it%251).toByte()};val output=ByteArrayOutputStream();val progress=mutableListOf<Long>()
  LinuxUpdates.copyDownload(ByteArrayInputStream(data),output,data.size.toLong(),{n,_->progress.add(n)})
  assertContentEquals(data,output.toByteArray());assertEquals(data.size.toLong(),progress.last())
  assertFailsWith<IllegalStateException>{LinuxUpdates.copyDownload(ByteArrayInputStream(data),ByteArrayOutputStream(),data.size+1L,{_,_->})}
 }
 @Test fun cancellingInterruptsAStalledReadPromptly() {
  val reading=CountDownLatch(1);val finished=CountDownLatch(1)
  val input=object:InputStream(){override fun read():Int {reading.countDown();CountDownLatch(1).await();return -1}}
  val worker=Executors.newSingleThreadExecutor()
  try {
   val pending=worker.submit {try {LinuxUpdates.copyDownload(input,ByteArrayOutputStream(),-1,{_,_->})}finally {finished.countDown()}}
   assertTrue(reading.await(3,TimeUnit.SECONDS));pending.cancel(true)
   assertTrue(finished.await(3,TimeUnit.SECONDS),"Cancellation must not wait for a network timeout")
  } finally {worker.shutdownNow()}
 }
 @Test fun stalledDownloadsHaveABoundedRetryableFailure() {
  val input=object:InputStream(){override fun read():Int {CountDownLatch(1).await();return -1}}
  val error=assertFailsWith<IOException>{LinuxUpdates.copyDownload(input,ByteArrayOutputStream(),-1,{_,_->},stallSeconds=1)}
  assertContains(error.message.orEmpty(),"stalled")
 }
 @Test fun activationRequiresVerifiedStagingAndPreservesPriorMarkerOnFailure() {
  val home=Files.createTempDirectory("linux update staging with spaces ")
  val updates=Files.createDirectories(home.resolve(".updates"));val active=Files.writeString(updates.resolve("active"),"2026.01.01.0001")
  val release=LinuxUpdateRelease(version,"unused",digest,false)
  assertFailsWith<IllegalStateException>{LinuxUpdates.activate(home,release)}
  assertEquals("2026.01.01.0001",Files.readString(active))
  val root=updates.resolve(version);val bin=Files.createDirectories(root.resolve("opt/aprserjx/bin")).resolve("aprserjx")
  Files.writeString(bin,"#!/bin/sh\n");assertTrue(bin.toFile().setExecutable(true));Files.writeString(root.resolve(".verified-sha256"),digest)
  LinuxUpdates.activate(home,release);assertEquals(version,Files.readString(active))
  Files.writeString(root.resolve(".verified-sha256"),"invalid")
  assertFalse(LinuxUpdates.isStaged(home,release));assertFailsWith<IllegalStateException>{LinuxUpdates.activate(home,release)}
  assertEquals(version,Files.readString(active))
 }
}
