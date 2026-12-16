plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val generatedLogoResDir = layout.buildDirectory.dir("generated/mlbbLogoRes")
val prepareMlbbLogo by tasks.registering(Copy::class) {
    from(rootProject.file("MLBB_Manager_Logo.png"))
    into(generatedLogoResDir.map { it.dir("drawable-nodpi") })
    rename { "mlbb_manager_logo.png" }
}

android {
    namespace = "com.morepp461.mlbbmanager"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.morepp461.mlbbmanager"
        minSdk = 29
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildFeatures { compose = true }
    sourceSets.getByName("main").res.srcDir(generatedLogoResDir)

    buildTypes {
        getByName("release") {
            // Release candidate builds are minification-free until the full UI/FFI
            // smoke matrix is stable; this avoids shrinking JNI entry points.
            isMinifyEnabled = false
        }
    }

    packaging {
        jniLibs {
            useLegacyPackaging = false
        }
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.03.00"))
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3:1.3.2")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    debugImplementation("androidx.compose.ui:ui-tooling")
    testImplementation("junit:junit:4.13.2")
    testImplementation("androidx.test:core:1.6.1")
    testImplementation("org.robolectric:robolectric:4.14.1")
    androidTestImplementation(platform("androidx.compose:compose-bom:2025.03.00"))
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test:core:1.6.1")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.6.1")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
}

tasks.withType<Test>().configureEach {
    // Robolectric's default repo1.maven.org and Maven Central's primary endpoint
    // are intermittently unavailable or rate-limited on hosted CI. Use Google's
    // read-only Maven Central mirror for Robolectric's Android runtime artifacts.
    systemProperty(
        "robolectric.dependency.repo.url",
        "https://maven-central.storage-download.googleapis.com/maven2"
    )
    testLogging {
        events("failed")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
        showExceptions = true
        showCauses = true
        showStackTraces = true
    }
}


tasks.named("preBuild").configure {
    dependsOn(prepareMlbbLogo)
}
