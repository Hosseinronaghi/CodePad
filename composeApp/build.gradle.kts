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
        for (target in listOf("androidMain", "desktopMain")) {
            getByName(target).kotlin.srcDir("src/jvmShared/kotlin")
        }
        commonMain.dependencies {
            implementation(compose.runtime)
            implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.8.1")
            implementation("org.jetbrains.compose.material:material-icons-core:1.7.3")
            implementation(compose.foundation)
            implementation(compose.material3)
            implementation(compose.ui)
            implementation(compose.components.resources)
        }
        commonTest.dependencies { implementation(kotlin("test")) }
        androidMain.dependencies {
            implementation(libs.activity.compose)
            implementation("androidx.javascriptengine:javascriptengine:1.0.0")
            implementation(libs.core.ktx)
        }
        getByName("desktopMain").dependencies { implementation(compose.desktop.currentOs) }
        getByName("desktopTest").dependencies { implementation("org.jetbrains.compose.ui:ui-test-junit4-desktop:1.8.2") }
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
        resValue("string","app_name","CodePad")
    }
    buildTypes {
        getByName("debug") {
            applicationIdSuffix = ".preview"
            versionNameSuffix = "-dev"
            resValue("string","app_name","CodePad Preview")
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

compose.resources { packageOfResClass = "com.codepad.assets" }
