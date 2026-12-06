import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.hilt.android)
    alias(libs.plugins.ksp)
}

val localProperties = Properties().apply {
    val localPropertiesFile = rootProject.file("local.properties")
    if (localPropertiesFile.isFile) {
        localPropertiesFile.inputStream().use { load(it) }
    }
}

android {
    namespace = "com.mert.paticat"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }
    buildToolsVersion = libs.versions.androidBuildTools.get()

    defaultConfig {
        applicationId = "com.mert.paticat"
        minSdk = 26
        targetSdk = 37
        versionCode = 14
        versionName = "1.1.4"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        val admobAppId = localProperties.getProperty("ADMOB_APP_ID") ?: ""
        val nativeAdId = localProperties.getProperty("NATIVE_AD_ID") ?: ""
        val foodAdId = localProperties.getProperty("FOOD_AD_ID") ?: ""

        manifestPlaceholders["ADMOB_APP_ID"] = admobAppId

        buildConfigField("String", "NATIVE_AD_ID", "\"$nativeAdId\"")
        buildConfigField("String", "FOOD_AD_ID", "\"$foodAdId\"")
    }

    buildTypes {
        debug {
            localProperties.getProperty("DEBUG_ADMOB_APP_ID")?.let {
                manifestPlaceholders["ADMOB_APP_ID"] = it
            }
            localProperties.getProperty("DEBUG_FOOD_AD_ID")?.let {
                buildConfigField("String", "FOOD_AD_ID", "\"$it\"")
            }
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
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
        buildConfig = true
    }
}

dependencies {
    // Core Android
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.material)

    // Compose BOM
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.datastore.preferences)
    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)

    // Room
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    // Hilt
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.hilt.viewmodel.compose)

    // Coroutines
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.core)

    // WorkManager for reminders
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.hilt.work)
    ksp(libs.androidx.hilt.compiler)

    // Testing
    testImplementation(libs.junit)
    testImplementation(libs.mockito.kotlin)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)

    // AdMob & UMP (GDPR)
    implementation(libs.play.services.ads)
    implementation(libs.user.messaging.platform)

    // In-App Update
    implementation(libs.play.app.update)
    implementation(libs.play.app.update.ktx)

    // Glance App Widget
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.glance.material3)
}
