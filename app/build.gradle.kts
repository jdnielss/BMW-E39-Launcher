import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
}

// Stable signing key so every build (local or CI) installs over the previous one. Read from
// ~/.e39-launcher/keystore.properties locally or E39_KEYSTORE_* env vars in CI; without either, the default debug key is used.
val keyProps = Properties().apply {
    val f = File(System.getProperty("user.home"), ".e39-launcher/keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
fun keyValue(prop: String, env: String): String? = keyProps.getProperty(prop) ?: System.getenv(env)

android {
    namespace = "com.ordelan.e39launcher"
    compileSdk = 36 // newer than targetSdk because current AndroidX requires it
    defaultConfig {
        applicationId = "com.ordelan.e39launcher"
        minSdk = 26
        targetSdk = 35
        versionCode = 21
        versionName = "0.10.1"
    }
    val stableKey = keyValue("storeFile", "E39_KEYSTORE_FILE")
    if (stableKey != null) {
        signingConfigs.create("stable") {
            storeFile = file(stableKey)
            storePassword = keyValue("storePassword", "E39_KEYSTORE_PASSWORD")
            keyAlias = keyValue("keyAlias", "E39_KEY_ALIAS")
            keyPassword = keyValue("keyPassword", "E39_KEY_PASSWORD")
        }
        buildTypes.getByName("debug").signingConfig = signingConfigs.getByName("stable")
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
