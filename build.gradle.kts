import java.util.zip.ZipFile
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
plugins {
    kotlin("jvm") version "2.4.20"
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.20"
    id("org.jetbrains.compose") version "1.12.1"
}
group = "org.aprsfoundation.community"
val releaseVersion = file("version.txt").readText().trim()
val releaseTime = LocalDateTime.parse(releaseVersion, DateTimeFormatter.ofPattern("uuuu.MM.dd.HHmm"))
val distributionVersion = "${releaseTime.year - 2000}.${releaseTime.monthValue}.${releaseTime.dayOfMonth * 1440 + releaseTime.hour * 60 + releaseTime.minute}"
version = releaseVersion
repositories { google(); mavenCentral() }
kotlin { jvmToolchain(25) }

dependencies {
    implementation(project(":core"))
    implementation(project(":aprserjui"))
    implementation("com.github.davidmoten:predict4java:1.3.1")
    implementation("com.google.openlocationcode:openlocationcode:1.0.4")
    implementation(compose.desktop.currentOs)
    implementation("org.jetbrains.compose.material:material:1.12.1")
    implementation("org.maplibre.compose:maplibre-compose:0.20.0")
    runtimeOnly("org.maplibre.compose:maplibre-compose-runtime-vulkan-linux-x64:0.20.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.11.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.11.0")
    implementation("org.xerial:sqlite-jdbc:3.50.3.0")
    implementation("org.tomlj:tomlj:1.1.1")
    compileOnly("org.checkerframework:checker-qual:3.43.0")
    implementation("com.fazecast:jSerialComm:2.11.0")
    implementation("org.jmdns:jmdns:3.6.2")
    testImplementation(kotlin("test-junit"))
}
tasks.processResources {
    from("version.txt")
    from("assets/aprs-symbols") {
        include("primary/*.svg", "alternate/*.svg")
        into("aprs-symbols")
    }
}

compose.desktop {
    application {
        mainClass = "org.aprserj64.MainKt"
        jvmArgs += listOf("--enable-native-access=ALL-UNNAMED", "-Xmx768m")
        nativeDistributions {
            targetFormats(org.jetbrains.compose.desktop.application.dsl.TargetFormat.Deb, org.jetbrains.compose.desktop.application.dsl.TargetFormat.Rpm)
            linux { menuGroup = "Network"; appCategory = "hamradio" }
            packageName = "aprserjx"
            // jpackage requires three numeric components, with major/minor <= 255.
            packageVersion = distributionVersion
            description = "Portable APRS mapping, messaging and radio gateway"
            vendor = "APRSERJ64 contributors"
            appResourcesRootDir.set(layout.buildDirectory.dir("portableResources"))
            modules("java.sql", "java.net.http", "jdk.unsupported", "jdk.crypto.ec", "jdk.httpserver")
        }
    }
}

val collectNotices = tasks.register("collectNotices") {
    val output = layout.buildDirectory.dir("portableResources/common")
    inputs.files(configurations.runtimeClasspath)
    inputs.files("LICENSE", "LICENSING.md", "LICENSE-ORIGINAL-CC-BY-SA-3.0.txt", "THIRD-PARTY.txt")
    outputs.dir(output)
    doLast {
        val target = output.get().asFile.apply { mkdirs() }
        listOf("LICENSE", "LICENSING.md", "LICENSE-ORIGINAL-CC-BY-SA-3.0.txt", "THIRD-PARTY.txt").forEach { file(it).copyTo(target.resolve(it), overwrite=true) }
        val noticeIndex = StringBuilder()
        configurations.runtimeClasspath.get().files.filter { it.extension == "jar" }.sortedBy { it.name }.forEachIndexed { jarIndex, jar ->
            ZipFile(jar).use { zip ->
                zip.entries().asSequence().filter { entry ->
                    !entry.isDirectory && entry.size in 1..1_000_000 &&
                        entry.name.substringAfterLast('/').matches(Regex("(?i)(license|notice|copying|copyright)([.\\-_].*)?"))
                }.forEachIndexed { entryIndex, entry ->
                    val relative="notices/$jarIndex/$entryIndex.txt"
                    noticeIndex.append("$relative: ${jar.name} / ${entry.name}\n")
                    val dest=target.resolve(relative)
                    dest.parentFile.mkdirs()
                    zip.getInputStream(entry).use { input -> dest.outputStream().use { input.copyTo(it) } }
                }
            }
        }
        target.resolve("notice-index.txt").writeText(noticeIndex.toString())
    }
}
tasks.matching { it.name == "prepareAppResources" }.configureEach { dependsOn(collectNotices) }
tasks.matching { it.name == "createDistributable" }.configureEach {
    // Compose's app-image up-to-date check otherwise misses notice-only edits.
    inputs.files("LICENSE", "LICENSING.md", "LICENSE-ORIGINAL-CC-BY-SA-3.0.txt", "THIRD-PARTY.txt")
    inputs.dir(layout.buildDirectory.dir("portableResources/common"))
    dependsOn(collectNotices)
}
tasks.withType<Test>().configureEach { jvmArgs("--enable-native-access=ALL-UNNAMED") }

// Re-run the desktop suite against installed package libraries on a tester VM.
tasks.register<Zip>("linuxTestKit") {
    dependsOn("testClasses")
    archiveFileName.set("linux-test-kit.zip")
    destinationDirectory.set(layout.buildDirectory.dir("verification"))
    from(sourceSets["test"].output) { into("classes") }
    from(configurations.testRuntimeClasspath.map { test -> test.files - configurations.runtimeClasspath.get().files }) {
        into("lib")
    }
}

val prepareLinuxLauncher=tasks.register("prepareLinuxLauncher") {
    dependsOn("createDistributable")
    doLast {
        val root=layout.buildDirectory.dir("compose/binaries/main/app/aprserjx").get().asFile
        val launcher=root.resolve("bin/aprserjx")
        val native=root.resolve("bin/aprserjx-native")
        native.parentFile.mkdirs()
        val elf=launcher.inputStream().use {it.readNBytes(4)}.contentEquals(byteArrayOf(0x7f,0x45,0x4c,0x46))
        if(elf) launcher.copyTo(native,overwrite=true)
        check(native.isFile) {"Native Linux launcher missing"}
        check(native.setExecutable(true,false))
        root.resolve("lib/app/aprserjx.cfg").copyTo(root.resolve("lib/app/aprserjx-native.cfg"),overwrite=true)
        // Older installed updaters also inherit the flag. Sanitize before the
        // native entry point so those versions can update directly to this one.
        launcher.writeText("#!/bin/sh\nunset _JPACKAGE_LAUNCHER\nexec \"\$(dirname -- \"\$(readlink -f -- \"\$0\")\")/aprserjx-native\" \"\$@\"\n")
        check(launcher.setExecutable(true,false))
    }
}

tasks.register<Exec>("packageDebWithDependencies") {
    dependsOn(prepareLinuxLauncher)
    val launcher=javaToolchains.launcherFor { languageVersion.set(JavaLanguageVersion.of(25)) }
    doFirst {
        commandLine(launcher.get().executablePath.asFile.parentFile.resolve("jpackage"),"--type","deb",
            "--app-image",layout.buildDirectory.dir("compose/binaries/main/app/aprserjx").get().asFile,
            "--dest",layout.buildDirectory.dir("compose/binaries/main/deb").get().asFile,
            "--name","aprserjx","--app-version",distributionVersion,"--vendor","APRSERJX contributors",
            "--linux-shortcut","--linux-menu-group","Network","--linux-app-category","hamradio",
            "--linux-package-deps","libvulkan1,mesa-vulkan-drivers,libegl1,python3,python3-dbus,python3-gi,bluez")
    }
}

// A Debian build host has no RPM database from which jpackage can infer these.
// Use ELF capabilities so both OpenSUSE and Fedora resolve their native names.
tasks.register<Exec>("packageRpmWithDependencies") {
    dependsOn(prepareLinuxLauncher)
    val launcher=javaToolchains.launcherFor { languageVersion.set(JavaLanguageVersion.of(25)) }
    doFirst {
        val dependencies=listOf("libX11.so.6","libXext.so.6","libXi.so.6","libXrender.so.1","libXtst.so.6","libfontconfig.so.1","libasound.so.2","libGL.so.1","libEGL.so.1","libvulkan.so.1")
            .joinToString(",") {"$it()(64bit)"}+",cpio,python3,(python3dist(dbus-python) or python3-dbus-python),python3dist(pygobject),bluez"
        commandLine(launcher.get().executablePath.asFile.parentFile.resolve("jpackage"),"--type","rpm",
            "--app-image",layout.buildDirectory.dir("compose/binaries/main/app/aprserjx").get().asFile,
            "--dest",layout.buildDirectory.dir("compose/binaries/main/rpm").get().asFile,
            "--name","aprserjx","--app-version",distributionVersion,"--vendor","APRSERJX contributors",
            "--linux-shortcut","--linux-menu-group","Network","--linux-app-category","hamradio",
            "--linux-rpm-license-type","AGPL-3.0-only","--linux-package-deps",dependencies)
    }
}
