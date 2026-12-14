import java.util.Properties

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

rootProject.name = "TimeGate"

include(":engine", ":data-jvm-test")

val localSdkDir = file("local.properties").takeIf { it.exists() }
    ?.let { file -> Properties().apply { file.inputStream().use(::load) }.getProperty("sdk.dir") }
val sdkDir = localSdkDir ?: System.getenv("ANDROID_HOME")

// Android modules need an SDK; the folder is checked because ANDROID_HOME can point nowhere.
if (sdkDir != null && File(sdkDir, "platforms").isDirectory) {
    include(":app", ":data", ":platform")
} else {
    logger.lifecycle("No Android SDK found: only :engine is included.")
}
