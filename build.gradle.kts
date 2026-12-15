plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.android) apply false // pins the Kotlin version for AGP built-in Kotlin
    alias(libs.plugins.compose.compiler) apply false
}
