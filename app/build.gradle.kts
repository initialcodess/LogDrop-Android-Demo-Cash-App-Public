plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.google.services)

    id("io.logdrop.gradle.plugin")
}

android {
    namespace = "io.initialcode.logdropandroiddemoapp"
    compileSdk = 36

    defaultConfig {
        applicationId = "io.initialcode.logdropandroiddemoapp"
        minSdk = 24
        targetSdk = 36
        // Good release (baseline) by default. Build the bad release with
        // -PdemoVersionName=2.2.0 -PdemoVersionCode=5 -PdemoProblemsDefault=true (see docs/logdrop-setup.md).
        versionCode = (project.findProperty("demoVersionCode") as String?)?.toInt() ?: 4
        versionName = (project.findProperty("demoVersionName") as String?) ?: "2.1.0"

        // Problems mode default this build ships with (DemoControls re-applies it when it changes).
        val problemsDefault = (project.findProperty("demoProblemsDefault") as String?)?.toBoolean() ?: false
        buildConfigField("boolean", "LD_DEMO_PROBLEMS_DEFAULT", problemsDefault.toString())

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
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    kotlinOptions {
        jvmTarget = "11"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

// The LogDrop app ID lives only in the gitignored app/logdrop-services.json (read by the LogDrop Gradle plugin
// for mapping uploads) and app/src/main/assets/logdrop-services.json (read by the app at runtime).
// Never commit it; see docs/logdrop-setup.md.
if (!file("logdrop-services.json").exists()) {
    logger.warn(
        "LogDrop: app/logdrop-services.json is missing, so the mapping upload is skipped. " +
            "Copy docs/logdrop-services.example.json there and set your app ID (the file is gitignored)."
    )
    tasks.configureEach {
        if (javaClass.name.startsWith("io.logdrop.gradle.plugin.MappingFileUploadTask")) enabled = false
    }
}

dependencies {

    implementation (libs.logdropsdk)
    implementation(libs.okhttp)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.messaging)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)
    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)
}