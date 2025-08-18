plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.google.gms.google-services")
}

android {
    namespace = "com.example.childsafetyapp"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.example.childsafetyapp"
        minSdk = 30
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }

    kotlinOptions {
        jvmTarget = "1.8"
    }
}

dependencies {
    // AndroidX libraries
    implementation("androidx.appcompat:appcompat:1.7.0-alpha02")
    implementation("com.google.android.material:material:1.9.0")
    implementation("androidx.constraintlayout:constraintlayout:2.1.4")

    // Google Play Services Location library for accessing device location
    implementation("com.google.android.gms:play-services-location:21.0.1")

    // Firebase Authentication library
    implementation("com.google.firebase:firebase-auth:23.0.0")

    // Firebase Realtime Database library
    implementation("com.google.firebase:firebase-database:21.0.0")

    // Kotlin standard library (force consistent version)
    implementation("org.jetbrains.kotlin:kotlin-stdlib:1.8.0")

    // WorkManager for background tasks
    implementation("androidx.work:work-runtime-ktx:2.8.1")

    // Testing dependencies
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.1.5")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.5.1")
}
