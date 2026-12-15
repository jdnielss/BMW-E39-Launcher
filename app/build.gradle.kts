plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
}

android {
    namespace = "com.ordelan.e39launcher"
    compileSdk = 36 // newer than targetSdk because current AndroidX requires it
    defaultConfig {
        applicationId = "com.ordelan.e39launcher"
        minSdk = 26
        targetSdk = 35
        versionCode = 17
        versionName = "0.9.3"
    }
    buildFeatures { compose = true }
}

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.material3)
    implementation(libs.compose.icons)
    implementation(libs.activity.compose)
    implementation(libs.datastore)
    testImplementation(libs.junit)
}
