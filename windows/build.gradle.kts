import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.gradle.internal.os.OperatingSystem
import java.net.URI

plugins {
    kotlin("jvm") version "2.2.20"
    id("org.jetbrains.compose") version "1.9.3"
    id("org.jetbrains.kotlin.plugin.compose") version "2.2.20"
}

group = "com.tokimusic"
version = "0.1.30-beta1"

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
    // 0140: vlcj-natives drags in the JPMS variants of JNA 5.12.1
    // (jna-jpms / jna-platform-jpms), which are full duplicate copies of the
    // JNA classes next to the jna / jna-platform 5.17.0 below. The duplicates
    // collide in the release jars (e.g. 5.12.1's Cleaner$1 references the
    // access$000 synthetic accessor with its old signature, which 5.17.0's
    // Cleaner renumbered — ProGuard rightly flagged it as unresolved). This
    // app runs on the classpath, not the module path, so the JPMS variants
    // are pure duplication: exclude them and keep exactly one JNA (5.17.0,
    // which VLCJ uses through the plain com.sun.jna API).
    implementation("uk.co.caprica:vlcj:4.8.2") {
        exclude(group = "net.java.dev.jna", module = "jna-jpms")
        exclude(group = "net.java.dev.jna", module = "jna-platform-jpms")
    }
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
        buildTypes.release.proguard {
            // 0140: the plugin's default ProGuard (7.7.0) failed the Windows
            // CI packaging on unresolved-reference warnings; the rules file
            // covers the observed warning classes one by one. The version is
            // also raised from the 7.7.0 default for wider class-file
            // version tolerance on the runner's library set.
            version.set("7.9.1")
            configurationFiles.from(project.file("proguard-rules.pro"))
        }
        nativeDistributions {
            targetFormats(TargetFormat.Exe, TargetFormat.Msi)
            packageName = "TokiMusic"
            // jpackage/MSI packageVersion must stay numeric (x.y.z): the
            // -beta1 suffix lives in the project version above and in the
            // release-facing naming, not in the MSI product version.
            // 0143: bumped 0.1.30 -> 0.1.31 even though the app version is
            // still 0.1.30-beta1. 0142 confirmed the 0.1.30-beta1 exe failed
            // to start because its installer carried the SAME internal
            // ProductVersion (0.1.30) as the already-installed 0.1.30, and
            // the same-version overlay install corrupted the app image.
            // Every installer must carry an internal version higher than
            // anything already installed so MSI treats it as an upgrade.
            // 0148: bumped 0.1.31 -> 0.1.32 for the same reason (the 0143
            // test build with internal 0.1.31 is already installed).
            packageVersion = "0.1.32"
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
