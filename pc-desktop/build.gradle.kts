import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    kotlin("jvm") version "2.4.21"
    id("org.jetbrains.compose") version "1.13.0"
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.21"
}

group = "com.example.nexisplayground"
version = "1.0.0"

val sharedAndroidMain = layout.projectDirectory.dir("../app/src/main/java")
val sharedAndroidDrawables = layout.projectDirectory.dir("../app/src/main/res/drawable")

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
        resources {
            srcDir(sharedAndroidDrawables)
            exclude("*.xml")
        }
    }
    create("capture") {
        kotlin.srcDir("src/capture/kotlin")
        compileClasspath += main.get().output + main.get().compileClasspath
        runtimeClasspath += output + main.get().output + main.get().runtimeClasspath
    }
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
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
