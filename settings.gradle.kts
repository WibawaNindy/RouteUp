pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        maven("https://maven.maxhenkel.de/repository/public")
    }
}
rootProject.name = "Intercom"
include(":app")