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
