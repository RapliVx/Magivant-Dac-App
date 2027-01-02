import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.compose.multiplatform)
}

dependencies {
    implementation(project(":shared"))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3.desktop)
    implementation(libs.compose.material.icons.extended.desktop)
    implementation(libs.material.kolor)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.swing)
    implementation(libs.jna)
    implementation(libs.jna.platform)
    implementation(libs.usb4java) {
        exclude(group = "org.usb4java", module = "libusb4java")
    }
    val currentOs = System.getProperty("os.name").lowercase()
    if ("linux" in currentOs) {
        val linuxNativeClassifier = when (System.getProperty("os.arch").lowercase()) {
            "amd64", "x86_64" -> "linux-x86-64"
            "aarch64", "arm64" -> "linux-aarch64"
            else -> error("Linux desktop builds support x86_64 and AArch64, found ${System.getProperty("os.arch")}")
        }
        runtimeOnly("org.usb4java:libusb4java:${libs.versions.usb4java.get()}:$linuxNativeClassifier")
    }
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}

kotlin {
    jvmToolchain(21)
}

tasks.named<Copy>("processResources") {
    from(rootProject.file("app/src/main/res")) {
        include("values/strings.xml", "values-*/strings.xml")
        into("i18n")
    }
}

compose.desktop {
    application {
        mainClass = "com.rapli.magivant.desktop.MainKt"
        val isLinuxHost = System.getProperty("os.name").lowercase().contains("linux")
        if (isLinuxHost) {
            jvmArgs += listOf("--add-opens=java.desktop/sun.awt.X11=ALL-UNNAMED")
        }

        nativeDistributions {
            if (isLinuxHost) {
                targetFormats(TargetFormat.Deb, TargetFormat.Rpm)
            }
            packageName = "magivant-dac"
            packageVersion = "4.5.0"
            description = "Magivant DAC 4.5-Desktop-Expressive"
            vendor = "RapliVx"
            linux {
                appCategory = "AudioVideo"
                menuGroup = "AudioVideo;Audio;"
                shortcut = true
                debMaintainer = "RapliVx <https://github.com/RapliVx/Magivant-Dac-App>"
                iconFile.set(project.file("src/main/resources/magivant-dac.png"))
            }
            windows {
                shortcut = true
                menuGroup = "Magivant DAC"
                iconFile.set(project.file("src/main/resources/magivant-dac.ico"))
            }
        }
    }
}
