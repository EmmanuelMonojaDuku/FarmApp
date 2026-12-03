pluginManagement {
  repositories { google(); mavenCentral(); gradlePluginPortal() }
}
dependencyResolutionManagement {
  repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
  repositories {
    google()
    // Opt-in: ./gradlew test -PmavenCentralMirror=https://maven-central.storage-download.googleapis.com/maven2/
    // Use when repo.maven.apache.org rate-limits (HTTP 429). Off by default.
    val mirror = providers.gradleProperty("mavenCentralMirror").orNull
    if (mirror != null) maven { url = uri(mirror) }
    mavenCentral()
  }
}
rootProject.name = "ShambaHub"
include(":app")
