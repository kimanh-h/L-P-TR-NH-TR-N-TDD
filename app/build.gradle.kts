
plugins {
    alias(libs.plugins.android.application)
    id("com.google.gms.google-services")
}

android {
    // Isolated emulator-only APK. Normal Debug and Release use the original network policy.
    if (providers.gradleProperty("sparkLocalDemo").orNull == "true") {
        sourceSets.getByName("debug") {
            manifest.srcFile("src/sparkLocalDemo/AndroidManifest.xml")
            res.srcDir("src/sparkLocalDemo/res")
        }
    }
    namespace = "com.example.cookbookai"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.cookbookai"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner =
            "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            optimization {
                enable = false
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

androidComponents {
    beforeVariants(selector().withBuildType("release")) { variant ->
        variant.hostTests["UnitTest"]?.enable = true
    }
}

dependencies {
    // Android
    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.core.ktx)
    implementation(libs.material)

    // Firebase
    implementation(
        platform("com.google.firebase:firebase-bom:34.19.0")
    )

    // Firebase Authentication
    implementation("com.google.firebase:firebase-auth")

    // Firestore
    implementation("com.google.firebase:firebase-firestore")

    // Firebase AI Logic - Gemini
    implementation("com.google.firebase:firebase-ai")

    // Firebase App Check
    implementation("com.google.firebase:firebase-appcheck")
    debugImplementation("com.google.firebase:firebase-appcheck-debug")
    implementation("com.google.firebase:firebase-appcheck-playintegrity")

    // Kotlin Coroutines
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")

    // Tests
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
}
