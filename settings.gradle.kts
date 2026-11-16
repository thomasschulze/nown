import org.apache.tools.ant.DirectoryScanner

// Gradle drops .gitignore and .gitattributes from every file tree by default, so
// the Spotless text check in build.gradle.kts never saw them although it lists
// them. Gradle only honours changes to its default excludes made here.
DirectoryScanner.removeDefaultExclude("**/.gitignore")
DirectoryScanner.removeDefaultExclude("**/.gitattributes")

pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "Nown"
include(":app")
