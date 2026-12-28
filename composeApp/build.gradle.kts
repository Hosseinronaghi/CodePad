import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.android.application)
}
val buildNumber = providers.gradleProperty("codepad.build").get().toInt()
val releaseName = providers.gradleProperty("codepad.version").get()
kotlin {
    androidTarget {
        @OptIn(ExperimentalKotlinGradlePluginApi::class)
        compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
    }
    jvm("desktop")
    listOf(iosX64(), iosArm64(), iosSimulatorArm64()).forEach { target ->
        target.binaries.framework {
            baseName = "ComposeApp"
            isStatic = true
        }
    }
    sourceSets {
        commonMain.dependencies {
            implementation(compose.runtime)
            implementation(compose.foundation)
            implementation(compose.material3)
            implementation(compose.ui)
            implementation(compose.components.resources)
        }
        commonTest.dependencies { implementation(kotlin("test")) }
        androidMain.dependencies {
            implementation(libs.activity.compose)
            implementation(libs.core.ktx)
        }
        getByName("desktopMain").dependencies { implementation(compose.desktop.currentOs) }
    }
}
android {
    namespace = "com.codepad"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.codepad.editor"
        minSdk = 26
        targetSdk = 35
        versionCode = buildNumber
        versionName = releaseName
    }
    buildTypes {
        getByName("debug") {
            applicationIdSuffix = ".preview"
            versionNameSuffix = "-dev"
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
compose.desktop {
    application {
        mainClass = "com.codepad.DesktopMainKt"
        nativeDistributions {
            targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Deb)
            packageName = "CodePad"
            packageVersion = "1.0.$buildNumber"
            windows { upgradeUuid = "7A669EAD-6A23-3CCF-9F92-CBBCA39D3175" }
            macOS { bundleID = "com.codepad.editor" }
            modules("java.prefs", "java.net.http", "jdk.crypto.ec", "jdk.charsets")
            description = "Cross-platform text and code editor"
        }
    }
}
