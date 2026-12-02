plugins { id("com.android.application") }
android {
    namespace = "com.jbatomic.phone"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.jbatomic.phone"
        minSdk = 29
        targetSdk = 35
        // Retry unpublished 0.9.1 after correcting AndroidX notification lint.
        versionCode = 26
        versionName = "0.9.1-alpha"
    }
    val releaseStore = System.getenv("ANDROID_KEYSTORE_PATH")
    if (!releaseStore.isNullOrBlank()) {
        signingConfigs {
            create("production") {
                storeFile = file(releaseStore)
                storeType = "JKS"
                storePassword = requireNotNull(System.getenv("ANDROID_KEYSTORE_PASSWORD"))
                keyAlias = requireNotNull(System.getenv("ANDROID_KEY_ALIAS"))
                keyPassword = requireNotNull(System.getenv("ANDROID_KEY_PASSWORD"))
            }
        }
        buildTypes {
            getByName("release") {
                signingConfig = signingConfigs.getByName("production")
            }
        }
    }
    buildFeatures { aidl = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation("androidx.core:core:1.15.0")
    implementation("dev.rikka.shizuku:api:13.1.5")
    implementation("dev.rikka.shizuku:provider:13.1.5")
}
