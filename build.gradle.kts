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
    alias(libs.plugins.spotless)
}

// Formatting is checked in CI (spotlessCheck) and fixed with spotlessApply.
// Rules come from .editorconfig, so IDEs and ktlint agree.
spotless {
    kotlin {
        target("app/src/**/*.kt")
        // Compose Rules check the Composable conventions from CLAUDE.md
        // (parameter order, modifier usage, state hoisting, naming).
        ktlint(libs.versions.ktlint.get())
            .customRuleSets(listOf("io.nlopez.compose.rules:ktlint:${libs.versions.composeRules.get()}"))
    }
    kotlinGradle {
        target("*.gradle.kts", "app/*.gradle.kts")
        ktlint(libs.versions.ktlint.get())
    }
    // Everything else that is text: no trailing whitespace, newline at the end.
    format("misc") {
        target(
            "**/*.md",
            "**/*.xml",
            "**/*.yml",
            "**/*.json",
            "**/*.py",
            "scripts/*.sh",
            "*.properties",
            "gradle/*.toml",
            ".editorconfig",
            ".gitattributes",
            ".gitignore",
            ".git-blame-ignore-revs",
        )
        targetExclude("**/build/**", ".gradle/**", "local.properties")
        trimTrailingWhitespace()
        endWithNewline()
    }
}
