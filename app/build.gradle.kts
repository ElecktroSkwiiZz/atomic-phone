plugins { id("com.android.application") }
android {
    namespace = "com.jbatomic.phone"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.jbatomic.phone"
        minSdk = 29
        targetSdk = 35
        versionCode = 2
        versionName = "0.2.0-alpha"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
