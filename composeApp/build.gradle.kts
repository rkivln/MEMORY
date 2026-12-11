import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    jvm("desktop")
    sourceSets {
        val desktopMain by getting {
            dependencies {
                implementation(compose.desktop.currentOs)
                implementation(compose.material3)
                implementation(compose.materialIconsExtended)
                implementation(libs.coroutines.core)
                implementation(libs.serialization.json)
                implementation(libs.koin.core)
                implementation(libs.sqlite.jdbc)
                implementation(libs.sqldelight.sqlite)
                implementation(kotlin("test"))
            }
        }
        val desktopTest by getting {
            dependencies { implementation(kotlin("test")) }
        }
    }
}

compose.desktop {
    application {
        mainClass = "com.mindvault.desktop.MainKt"
        nativeDistributions {
            targetFormats(TargetFormat.Exe)
            packageName = "MindVault"
            packageVersion = "0.1.0"
            description = "A private, local-first knowledge environment"
            vendor = "MindVault"
            windows {
                menuGroup = "MindVault"
                shortcut = true
                perUserInstall = true
                upgradeUuid = "b119f0b5-54a7-4151-b9db-01497f6cc8d8"
            }
        }
    }
}
