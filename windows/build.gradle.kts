import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.gradle.internal.os.OperatingSystem
import java.net.URI

plugins {
    kotlin("jvm") version "2.2.20"
    id("org.jetbrains.compose") version "1.9.3"
    id("org.jetbrains.kotlin.plugin.compose") version "2.2.20"
}

group = "com.tokimusic"
version = "0.1.0"

dependencies {
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation(compose.materialIconsExtended)
    // Data layer: same HTTP/JSON stack as the Android client (OkHttp + org.json),
    // ZXing for the QR login code (same library the Android client uses).
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.json:json:20240303")
    implementation("com.google.zxing:core:3.5.3")
    // Playback: pure-JVM MP3 decode (JLayer) -> javax.sound output. See NOTES (0138) for the evaluation.
    implementation("javazoom:jlayer:1.0.1")
    // Playback, non-MP3 (0139): VLCJ binds libVLC (loaded dynamically, unmodified)
    // for FLAC and anything else JLayer cannot decode. libVLC is LGPL-2.1+;
    // see src/main/resources/licenses/THIRD_PARTY_NOTICES.md.
    implementation("uk.co.caprica:vlcj:4.8.2")
    // Platform effects layer only (Windows Mica/Acrylic via DWM): kept out of the TokiUI design code.
    implementation("net.java.dev.jna:jna:5.17.0")
    implementation("net.java.dev.jna:jna-platform:5.17.0")
    testImplementation(kotlin("test"))
    testImplementation("org.junit.jupiter:junit-jupiter:5.11.4")
}

tasks.test { useJUnitPlatform() }

compose.desktop {
    application {
        mainClass = "com.tokimusic.desktop.MainKt"
        nativeDistributions {
            targetFormats(TargetFormat.Exe, TargetFormat.Msi)
            packageName = "TokiMusic"
            packageVersion = "0.1.0"
            description = "TokiMusic for Windows"
            vendor = "Toki"
            // App icon (0139): the Android launcher icon, flattened from its
            // adaptive form (white background + black music glyph). The .ico
            // carries 16..256 px sizes for the exe/msi and window chrome.
            windows {
                iconFile.set(project.file("src/main/resources/icon.ico"))
            }
        }
    }
}

// ---------------------------------------------------------------------------
// libVLC natives for the Windows installers (0139).
//
// VLCJ is only a Java binding: the packaged app must carry libVLC itself.
// On Windows CI we download the official VLC win64 zip (unmodified binaries,
// LGPL-2.1+), and copy libvlc.dll + libvlccore.dll + the plugins folder into
// the app image at app/vlc/ BEFORE the Exe/Msi are built from that image.
// At runtime Main.kt adds that folder to jna.library.path; libVLC finds its
// plugins next to libvlc.dll, which is the stock VLC layout. Everything here
// is Windows-only: local Linux/macOS builds skip it (a dev machine instead
// uses a system-installed VLC via VLCJ's own discovery).
// ---------------------------------------------------------------------------
val vlcVersion = "3.0.21"
val vlcWorkDir = layout.buildDirectory.dir("vlc-natives")
val vlcZipFile = layout.buildDirectory.file("vlc-natives/vlc-$vlcVersion-win64.zip")
val vlcExtractDir = layout.buildDirectory.dir("vlc-natives/extracted")

val downloadVlcNatives by tasks.registering {
    onlyIf { OperatingSystem.current().isWindows }
    outputs.file(vlcZipFile)
    doLast {
        val zip = vlcZipFile.get().asFile
        zip.parentFile.mkdirs()
        if (!zip.exists()) {
            val url = "https://download.videolan.org/pub/videolan/vlc/$vlcVersion/win64/vlc-$vlcVersion-win64.zip"
            logger.lifecycle("Downloading libVLC natives from $url")
            URI(url).toURL().openStream().use { input ->
                zip.outputStream().use { output -> input.copyTo(output) }
            }
        }
    }
}

val extractVlcNatives = tasks.register<Copy>("extractVlcNatives") {
    onlyIf { OperatingSystem.current().isWindows }
    dependsOn(downloadVlcNatives)
    from(zipTree(vlcZipFile)) {
        include("vlc-$vlcVersion/libvlc.dll", "vlc-$vlcVersion/libvlccore.dll", "vlc-$vlcVersion/plugins/**")
        eachFile { path = path.removePrefix("vlc-$vlcVersion/") }
    }
    into(vlcExtractDir)
}

val installVlcNatives = tasks.register<Copy>("installVlcNatives") {
    onlyIf { OperatingSystem.current().isWindows }
    dependsOn("createReleaseDistributable", extractVlcNatives)
    from(vlcExtractDir)
    into(layout.buildDirectory.dir("compose/binaries/main-release/app/TokiMusic/app/vlc"))
}

tasks.configureEach {
    if (name == "packageReleaseExe" || name == "packageReleaseMsi") {
        dependsOn(installVlcNatives)
    }
}
