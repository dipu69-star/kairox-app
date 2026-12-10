import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    kotlin("jvm") version "2.0.21"
    id("org.jetbrains.kotlin.plugin.compose") version "2.0.21"
    id("org.jetbrains.compose") version "1.7.3"
}

group = "io.github.dipu69_star.kairox"
version = "1.0.0"

dependencies {
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation(compose.materialIconsExtended)
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.8.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.8.1")
    // VLC playback engine (Media3/ExoPlayer is Android-only). vlcj needs the
    // VLC native libraries at runtime — VLC must be installed on the PC
    // (see README). vlcj-natives + JNA come in transitively.
    implementation("uk.co.caprica:vlcj:4.12.1")
}

kotlin {
    jvmToolchain(17)
}

compose.desktop {
    application {
        mainClass = "io.github.dipu69_star.kairox.desktop.MainKt"

        nativeDistributions {
            // resources/vlc holds the bundled VLC engine (staged by CI);
            // it ships inside the installer so playback needs no
            // separate VLC install.
            appResourcesRootDir = project.file("resources")
            targetFormats(TargetFormat.Exe, TargetFormat.Msi)
            packageName = "KaiRox"
            packageVersion = "1.0.0"
            description = "KaiRox — watch anime (Windows desktop app)"
            vendor = "KaiRox"
            // java.net.http is used for the Firestore/Auth REST calls; make
            // sure jlink keeps it even if static analysis misses it.
            modules("java.net.http")

            windows {
                menuGroup = "KaiRox"
                // Stable upgrade UUID so future MSIs upgrade in place.
                upgradeUuid = "8cf9282f-2fec-4b38-bce8-bdb4f5e8a3c8"
                iconFile = project.file("src/main/resources/icon.ico")
                shortcut = true
                perUserInstall = true
                dirChooser = true
            }
        }
    }
}
