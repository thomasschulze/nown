buildscript {
    dependencies {
        // AGP 9.x ships built-in Kotlin. This explicitly upgrades KGP to the
        // version used by the current Compose Compiler plugin.
        classpath(libs.kotlin.gradle.plugin)
    }
}

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
}
