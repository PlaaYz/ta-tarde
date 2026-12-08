pluginManagement {
    repositories {
        google()
        // Google's mirror of Maven Central; central itself rate-limits shared IPs
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        // Google's mirror of Maven Central; central itself rate-limits shared IPs
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        mavenCentral()
    }
}
rootProject.name = "Sono"
include(":app", ":common", ":faxina", ":habitos", ":bateria")
