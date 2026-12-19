plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

val hfOAuthClientId = System.getenv("HUGGINGFACE_OAUTH_CLIENT_ID").orEmpty()
    .replace("\\", "\\\\").replace("\"", "\\\"")
val githubOAuthClientId = System.getenv("GITHUB_OAUTH_CLIENT_ID").orEmpty()
    .replace("\\", "\\\\").replace("\"", "\\\"")

android {
    namespace = "com.aidevteam"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }
    buildToolsVersion = "37.0.0"

    defaultConfig {
        applicationId = "com.aidevteam"
        minSdk = 26
        targetSdk = 36
        versionCode = (System.getenv("APP_VERSION_CODE") ?: "1").toInt()
        versionName = System.getenv("APP_VERSION_NAME") ?: "0.1.0"
        buildConfigField("String", "HUGGINGFACE_OAUTH_CLIENT_ID", "\"$hfOAuthClientId\"")
        buildConfigField("String", "GITHUB_OAUTH_CLIENT_ID", "\"$githubOAuthClientId\"")
    }

    signingConfigs {
        create("release") {
            storeFile = file(System.getenv("AI_DEVTEAM_KEYSTORE_PATH") ?: "missing-release-key.jks")
            storePassword = System.getenv("AI_DEVTEAM_KEYSTORE_PASSWORD") ?: ""
            keyAlias = System.getenv("AI_DEVTEAM_KEY_ALIAS") ?: ""
            keyPassword = System.getenv("AI_DEVTEAM_KEY_PASSWORD") ?: ""
        }
    }

    buildTypes {
        getByName("release") {
            signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = false
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }


    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2026.12.00")
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation("androidx.core:core-ktx:1.17.0")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.11.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.1")
    implementation("androidx.work:work-runtime-ktx:2.10.1")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    debugImplementation("androidx.compose.ui:ui-tooling")

    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.google.ai.edge.litertlm:litertlm-android:0.19.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")

}
