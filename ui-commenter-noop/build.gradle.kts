plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    `maven-publish`
}

android {
    namespace = "io.github.royhcj.uicommenter"
    compileSdk = 35

    publishing {
        singleVariant("release") {
            withSourcesJar()
        }
    }

    defaultConfig {
        minSdk = 24
    }

    buildFeatures {
        compose = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    sourceSets["main"].java.srcDir("src/main/kotlin")
}

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.material3)
    // No ui-tooling-data: release builds link nothing from the capture surface.
}

publishing {
    publications {
        register<MavenPublication>("release") {
            groupId = "io.github.royhcj"
            artifactId = "ui-commenter-noop"
            version = "0.1.0"
            afterEvaluate { from(components["release"]) }
            pom {
                name.set("UI Commenter (Compose) — no-op")
                description.set("Release no-op with the same UiCommenter API; body is content().")
                licenses {
                    license {
                        name.set("MIT License")
                        url.set("https://opensource.org/licenses/MIT")
                    }
                }
            }
        }
    }
}
