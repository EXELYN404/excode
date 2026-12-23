plugins {
    kotlin("multiplatform") version "2.0.21"
    id("org.jetbrains.compose") version "1.7.3"
    id("org.jetbrains.kotlin.plugin.compose") version "2.0.21"
}

/**
 * The preview compiles the same `com.exelyn.excode.ui` sources the Android app
 * ships, so what runs in the browser is the interface itself, not a redraw.
 */
kotlin {
    wasmJs {
        browser()
        binaries.executable()
    }

    sourceSets {
        val commonMain by getting {
            dependencies {
                implementation(compose.components.resources)
            }
        }

        val wasmJsMain by getting {
            kotlin {
                srcDir("../android/app/src/main/java")
                exclude(
                    "com/exelyn/excode/core/**",
                    "com/exelyn/excode/platform/**",
                    "com/exelyn/excode/MainActivity.kt",
                    "com/exelyn/excode/ExcodeApplication.kt",
                )
            }
            dependencies {
                implementation(compose.runtime)
                implementation(compose.foundation)
                implementation(compose.material3)
                implementation(compose.ui)
                implementation(compose.components.resources)
                implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.9.0")
                implementation("org.jetbrains.kotlinx:kotlinx-datetime:0.6.1")
            }
        }
    }
}

compose.resources {
    publicResClass = true
    packageOfResClass = "com.exelyn.excode.preview.resources"
    generateResClass = always
}
