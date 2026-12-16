plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.cineframe.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.cineframe.app"
        minSdk = 24
        targetSdk = 34
        versionCode = 4
        versionName = "1.3.0"

        // Optional build-time key: put TMDB_API_KEY=... in local.properties or
        // pass -PTMDB_API_KEY=... The app also lets you paste a key at runtime.
        val localProps = rootProject.file("local.properties").takeIf { it.exists() }
            ?.readLines()
            ?.filter { it.contains('=') && !it.trimStart().startsWith("#") }
            ?.associate { line ->
                val (k, v) = line.split('=', limit = 2)
                k.trim() to v.trim()
            } ?: emptyMap()
        val tmdbKey = (project.findProperty("TMDB_API_KEY") as String?)
            ?: localProps["TMDB_API_KEY"]
            ?: ""
        buildConfigField("String", "TMDB_API_KEY", "\"$tmdbKey\"")
    }

    buildTypes {
        release {
            // R8 removes unused code and resources. Compose debug builds are
            // deliberately unoptimized; this is the build type to judge speed by.
            isMinifyEnabled = true
            isShrinkResources = true
            // Sideloadable build signed with the same debug key as the installed
            // debug APK so it can update in place. Replace with a real keystore
            // before publishing.
            signingConfig = signingConfigs.getByName("debug")
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.14"
    }

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.core:core-splashscreen:1.0.1")
    implementation("androidx.activity:activity-compose:1.9.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.0")
    implementation("androidx.navigation:navigation-compose:2.7.7")

    implementation(platform("androidx.compose:compose-bom:2024.06.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    implementation("io.coil-kt:coil-compose:2.6.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    implementation("androidx.work:work-runtime-ktx:2.9.0")

    debugImplementation("androidx.compose.ui:ui-tooling")

    testImplementation("junit:junit:4.13.2")
}
