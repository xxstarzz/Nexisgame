import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    kotlin("jvm")
    id("org.jetbrains.compose")
    id("org.jetbrains.kotlin.plugin.compose")
}

group = "com.example.nexisplayground"
version = "1.0.0"

val sharedAndroidMain = layout.projectDirectory.dir("../app/src/main/java")

sourceSets {
    main {
        kotlin {
            srcDir("src/main/kotlin")
            srcDir(sharedAndroidMain)
            // Exclude Android-only implementations; desktop replacements live in src/main/kotlin.
            exclude("com/example/MainActivity.kt")
            exclude("com/example/data/GamePrefs.kt")
            exclude("com/example/game/GameViewModel.kt")
        }
    }
    create("capture") {
        kotlin.srcDir("src/capture/kotlin")
        compileClasspath += main.get().output + main.get().compileClasspath
        runtimeClasspath += output + main.get().output + main.get().runtimeClasspath
    }
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(25))
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_25)
    }
}

dependencies {
    implementation(compose.desktop.currentOs)
    implementation("org.jetbrains.compose.foundation:foundation:1.13.0")
    implementation("org.jetbrains.compose.material3:material3:1.13.0")
    implementation("org.jetbrains.compose.ui:ui:1.13.0")
    implementation("org.jetbrains.compose.ui:ui-graphics:1.13.0")
    implementation("org.jetbrains.compose.material:material-icons-extended:1.7.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.10.2")
}

compose.desktop {
    application {
        mainClass = "com.example.desktop.DesktopMainKt"
        jvmArgs += listOf("-Dsun.java2d.dpiaware=true")

        nativeDistributions {
            targetFormats(TargetFormat.Exe, TargetFormat.Msi, TargetFormat.Dmg, TargetFormat.Deb)
            packageName = "NexisPlayground"
            packageVersion = "1.0.0"
            description = "Nexi's Playground - Action Roguelite Arena Survival"
        }
    }
}

tasks.register<JavaExec>("captureScreenshots") {
    group = "verification"
    description = "Renders 1280x720 desktop UI screenshots offscreen via ImageComposeScene."
    dependsOn("captureClasses")
    classpath = sourceSets["capture"].runtimeClasspath
    mainClass.set("com.example.desktop.CaptureScreenshotsKt")
    jvmArgs("-Djava.awt.headless=true")
}
