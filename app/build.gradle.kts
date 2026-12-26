plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.abhidbz.widgets"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.abhidbz.widgets"
        minSdk = 26
        targetSdk = 35
        // The number of the GitHub build, so that each release updates the one before
        versionCode = System.getenv("GITHUB_RUN_NUMBER")?.toInt() ?: 1
        versionName = "2.0"
    }
    // Android only installs an update that is signed with the same key. This one is public,
    // so it proves nothing about who built an APK: use a private key for a store release.
    signingConfigs.getByName("debug") {
        storeFile = file("update-key.p12")
        storeType = "pkcs12"
        storePassword = "widgets"
        keyAlias = "widgets"
        keyPassword = "widgets"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    testOptions { unitTests.isIncludeAndroidResources = true }
}

// Android itself for the tests. Gradle retries and caches it; Robolectric's own download doesn't.
val robolectricSdk: Configuration by configurations.creating { isTransitive = false }
val robolectricNewestSdk: Configuration by configurations.creating { isTransitive = false }
val copyRobolectricSdk by tasks.registering(Copy::class) {
    from(robolectricSdk, robolectricNewestSdk)
    into(layout.buildDirectory.dir("robolectric"))
}
tasks.withType<Test>().configureEach {
    dependsOn(copyRobolectricSdk)
    testLogging.exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    systemProperty("robolectric.offline", "true")
    systemProperty("robolectric.dependency.dir", layout.buildDirectory.dir("robolectric").get().asFile.path)
}

dependencies {
    // Must match the Robolectric version: the sdk in the tests' @Config, and its newest one
    robolectricSdk("org.robolectric:android-all-instrumented:14-robolectric-10818077-i7")
    robolectricNewestSdk("org.robolectric:android-all-instrumented:15-robolectric-12650502-i7")
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.work:work-runtime:2.9.1")
    testImplementation("junit:junit:4.13.2")
    testImplementation("androidx.work:work-testing:2.9.1")
    testImplementation("org.robolectric:robolectric:4.14.1")
}
