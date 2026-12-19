plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.google.devtools.ksp")
    id("kotlin-parcelize")
}

android {
    namespace = "com.jajanane"
    compileSdk = 34

    buildFeatures {
        buildConfig = true
    }

    defaultConfig {
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "1.0.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables.useSupportLibrary = true

        // SQLCipher
        externalNativeBuild {
            cmake {
                arguments("-DSQLCIPHER_ENABLE=ON")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            isMinifyEnabled = false
            isDebuggable = true
        }
    }

    flavorDimensions += "version"
    productFlavors {
        create("lite") {
            dimension = "version"
            applicationIdSuffix = ".lite"
            buildConfigField("boolean", "IS_FULL_VERSION", "false")
            buildConfigField("String", "APP_VARIANT", "\"lite\"")
        }
        create("full") {
            dimension = "version"
            applicationIdSuffix = ".full"
            buildConfigField("boolean", "IS_FULL_VERSION", "true")
            buildConfigField("String", "APP_VARIANT", "\"full\"")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
        freeCompilerArgs += "-Xopt-in=kotlin.RequiresOptIn"
    }

    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.11"
    }

    packagingOptions {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
        jniLibs {
            pickFirsts += "libsqlcipher.so"
            pickFirsts += "libstlport_shared.so"
        }
    }

    externalNativeBuild {
        cmake {
            path("src/main/cpp/CMakeLists.txt")
        }
    }
}

dependencies {
    // Core Android
    val core_ktx_version = "1.12.0"
    val lifecycle_version = "2.7.0"
    val activity_compose_version = "1.8.2"
    val compose_bom_version = "2024.02.00"
    val material3_version = "1.1.2"
    implementation("androidx.core:core-ktx:$core_ktx_version")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:$lifecycle_version")
    implementation("androidx.activity:activity-compose:$activity_compose_version")
    implementation(platform("androidx.compose:compose-bom:$compose_bom_version"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    // Security - AndroidX Security Crypto (for EncryptedSharedPreferences & Keystore)
    val security_crypto_version = "1.1.0-alpha06"
    implementation("androidx.security:security-crypto:$security_crypto_version")
    implementation("androidx.security:security-identity-credential:1.0.0-alpha03")

    // Logging - Timber
    val timber_version = "5.0.1"
    implementation("com.jakewharton.timber:timber:$timber_version")

    // Database: Room + SQLCipher
    val room_version = "2.6.1"
    val sqlcipher_version = "4.5.7"
    implementation("androidx.room:room-runtime:$room_version")
    implementation("androidx.room:room-ktx:$room_version")
    ksp("androidx.room:room-compiler:$room_version")
    implementation("net.zetetic:android-database-sqlcipher:$sqlcipher_version")

    // DI - Koin
    val koin_version = "3.5.3"
    implementation("io.insert-koin:koin-android:$koin_version")
    implementation("io.insert-koin:koin-androidx-compose:$koin_version")

    // Coroutines & Flow
    val coroutines_version = "1.7.3"
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:$coroutines_version")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:$coroutines_version")

    // Serialization
    val serialization_version = "1.6.3"
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:$serialization_version")

    // Network (Full only)
    val ktor_version = "2.3.8"
    add("fullImplementation", "io.ktor:ktor-client-android:$ktor_version")
    add("fullImplementation", "io.ktor:ktor-client-tls:$ktor_version")
    add("fullImplementation", "io.ktor:ktor-serialization-kotlinx-json:$ktor_version")
    add("fullImplementation", "io.ktor:ktor-client-logging:$ktor_version")
    add("fullImplementation", "io.ktor:ktor-client-content-negotiation:$ktor_version")

    // mDNS/Bonjour (Full only)
    add("fullImplementation", "androidx.zeroconf:zeroconf:1.0.0")

    // Testing
    val junit_version = "5.10.2"
    val mockk_version = "1.13.12"
    val espresso_version = "3.5.1"
    val compose_test_version = "1.5.11"
    testImplementation("org.junit.jupiter:junit-jupiter:$junit_version")
    testImplementation("io.mockk:mockk:$mockk_version")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:$coroutines_version")
    androidTestImplementation("androidx.test.ext:junit:1.1.5")
    androidTestImplementation("androidx.test.espresso:espresso-core:$espresso_version")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4:$compose_test_version")
    debugImplementation("androidx.compose.ui:ui-tooling:$compose_test_version")
    debugImplementation("androidx.compose.ui:ui-test-manifest:$compose_test_version")
}