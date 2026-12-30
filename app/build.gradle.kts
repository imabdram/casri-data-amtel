import java.net.URI

plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.kotlinAndroid)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.baselineprofile)
}

val approvedOnlineApiBaseUrl = "https://admin-web-two-flax.vercel.app"
val onlineApiBaseUrl = providers.gradleProperty("ONLINE_API_BASE_URL")
    .orElse(providers.environmentVariable("ONLINE_API_BASE_URL"))
    .getOrElse("")
val onlineApiUri = onlineApiBaseUrl.takeIf { it.isNotBlank() }
    ?.let { runCatching { URI(it) }.getOrNull() }
if (onlineApiBaseUrl.isNotBlank()) {
    require(
        onlineApiUri != null &&
            onlineApiUri.scheme == "https" &&
            !onlineApiUri.host.isNullOrBlank() &&
            onlineApiUri.userInfo == null &&
            onlineApiUri.rawQuery == null &&
            onlineApiUri.rawFragment == null
    ) {
        "ONLINE_API_BASE_URL must be a public HTTPS base URL without embedded credentials, query parameters, or fragments."
    }
}
val requestedGradleTasks = gradle.startParameter.taskNames.map { it.lowercase() }
val isReleaseBuildRequested = requestedGradleTasks.any { "release" in it }
if (isReleaseBuildRequested) {
    require(onlineApiBaseUrl == approvedOnlineApiBaseUrl) {
        "Release builds require ONLINE_API_BASE_URL=$approvedOnlineApiBaseUrl (blank or wrong URLs are not allowed)."
    }
}

android {
    namespace = "com.amtel.autorecharge"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.casridata.amtel"
        minSdk = 26
        targetSdk = 35
        versionCode = rootProject.extra["versionCode"] as Int
        versionName = rootProject.extra["versionName"] as String
        buildConfigField("String", "ONLINE_API_BASE_URL", "\"$onlineApiBaseUrl\"")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    signingConfigs {
        create("release") {
            val keystorePath = providers.gradleProperty("RELEASE_KEYSTORE_PATH").orNull
                ?: System.getenv("RELEASE_KEYSTORE_PATH")
            if (keystorePath != null) {
                storeFile = file(keystorePath)
                storePassword = providers.gradleProperty("RELEASE_KEYSTORE_PASSWORD").orNull
                    ?: System.getenv("RELEASE_KEYSTORE_PASSWORD")
                keyAlias = providers.gradleProperty("RELEASE_KEY_ALIAS").orNull
                    ?: System.getenv("RELEASE_KEY_ALIAS")
                keyPassword = providers.gradleProperty("RELEASE_KEY_PASSWORD").orNull
                    ?: System.getenv("RELEASE_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            // Fall back to debug signing when no release keystore is configured,
            // so `assembleRelease` still verifies the R8 pipeline.
            val releaseSigning = signingConfigs.getByName("release")
            signingConfig = if (releaseSigning.storeFile != null) releaseSigning
                else signingConfigs.getByName("debug")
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
    ksp {
        arg("room.schemaLocation", "$projectDir/schemas")
    }
    sourceSets {
        getByName("androidTest").assets.srcDir("$projectDir/schemas")
        // Share test-only fakes so instrumented UI tests can drive real ViewModels.
        getByName("androidTest").java.srcDir("src/test/java/com/amtel/autorecharge/testing")
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    baselineProfile(project(":benchmark"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.paging.runtime)
    implementation(libs.androidx.paging.compose)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.biometric)

    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    implementation(libs.room.paging)
    ksp(libs.room.compiler)

    implementation(libs.androidx.datastore.preferences)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.hilt.navigation.compose)

    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.room.testing)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
