// CI only: the Android workflows copy this file into Gradle's init.d. Local
// builds and settings.gradle.kts are unchanged.
//
// Maven Central rate-limits downloads per IP (HTTP 429). The self-hosted
// runner shares one home IP and feature branches start without a Gradle cache,
// so every run downloaded all dependencies and the large Robolectric runtime
// JAR failed repeatedly. Google's official Maven Central mirror serves the same
// artifacts; it is asked first, Maven Central stays as the fallback.
val mavenCentralMirror = "https://maven-central.storage-download.googleapis.com/maven2/"

fun RepositoryHandler.preferMavenCentralMirror() {
    maven(mavenCentralMirror) {
        name = "GoogleMavenCentralMirror"
        content {
            // These groups live only on Google's Maven repository; skip the
            // mirror for them instead of collecting a 404 per artifact.
            excludeGroupByRegex("androidx\\..*")
            excludeGroupByRegex("com\\.android(\\..*)?")
            excludeGroupByRegex("com\\.google\\.android\\..*")
        }
    }
}

beforeSettings {
    pluginManagement.repositories.preferMavenCentralMirror()
    dependencyResolutionManagement.repositories.preferMavenCentralMirror()
}

// Robolectric downloads the Android framework JARs (android-all-instrumented,
// about 200 MB per SDK) itself when the unit tests start, from
// repo1.maven.org and outside Gradle's repositories. CI started with an empty
// ~/.m2 every run, so that download is what hit the rate limit (11 Robolectric
// test classes failing in MavenArtifactFetcher on main, run 102). android-ci.yml
// now caches those JARs; a cache miss still downloads through the mirror.
gradle.allprojects {
    tasks.withType<Test>().configureEach {
        systemProperty("robolectric.dependency.repo.url", mavenCentralMirror.removeSuffix("/"))
        systemProperty("robolectric.dependency.repo.id", "google-maven-central-mirror")
    }
}
