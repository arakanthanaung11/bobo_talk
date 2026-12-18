plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.mgta.bobotalk"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.mgta.bobotalk"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17
    }
}

// Lifecycle 2.11+ requires compileSdk 37; this project targets compileSdk 36
// (matching the original bobo_talk scaffold), so pin lifecycle to 2.10.0.
configurations.configureEach {
    resolutionStrategy {
        listOf(
            "lifecycle-common", "lifecycle-common-jvm", "lifecycle-common-java8",
            "lifecycle-runtime", "lifecycle-runtime-android",
            "lifecycle-runtime-ktx", "lifecycle-runtime-ktx-android",
            "lifecycle-runtime-compose", "lifecycle-runtime-compose-android",
            "lifecycle-viewmodel", "lifecycle-viewmodel-android",
            "lifecycle-viewmodel-ktx", "lifecycle-viewmodel-compose",
            "lifecycle-viewmodel-compose-android", "lifecycle-viewmodel-savedstate",
            "lifecycle-viewmodel-savedstate-android", "lifecycle-livedata",
            "lifecycle-livedata-core", "lifecycle-process"
        ).forEach { force("androidx.lifecycle:$it:2.10.0") }
    }
}

tasks.withType<Test>().configureEach {
    systemProperty("java.net.preferIPv4Stack", "true")
}

dependencies {
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.compose.ui:ui:1.11.2")
    implementation("androidx.compose.foundation:foundation:1.11.2")
    implementation("androidx.compose.material3:material3:1.4.0")
    implementation("androidx.compose.ui:ui-tooling-preview:1.11.2")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.10.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.10.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.10.0")
    implementation("androidx.datastore:datastore-preferences:1.2.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.9.0")

    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4:1.11.2")
    debugImplementation("androidx.compose.ui:ui-test-manifest:1.11.2")
    debugImplementation("androidx.compose.ui:ui-tooling:1.11.2")
}
