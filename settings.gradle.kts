pluginManagement {
    repositories {
<<<<<<< HEAD
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
=======
        google()
>>>>>>> 1234b5a6 (Kotlin dosyaları eklendi)
        mavenCentral()
        gradlePluginPortal()
    }
}
<<<<<<< HEAD

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version("1.0.0")
}

=======
>>>>>>> 1234b5a6 (Kotlin dosyaları eklendi)
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
<<<<<<< HEAD
        maven("https://jitpack.io")
    }
}

rootProject.name = "ZalithLauncher"

include(":ZalithLauncher")
include(":LWJGL")
include(":LWJGL:patches")
project(":LWJGL:patches").projectDir = file("LWJGL/patches")
include(":LWJGL:lwjgl-3.3.3")
project(":LWJGL:lwjgl-3.3.3").projectDir = file("LWJGL/3.3.3")
include(":LWJGL:lwjgl-3.4.1")
project(":LWJGL:lwjgl-3.4.1").projectDir = file("LWJGL/3.4.1")
include(":LayerController")
include(":ColorPicker")
include(":CardGrid")
include(":Terracotta")
include(":InputMap")
include(":Guide")
include(":PetLib")
=======
    }
}
rootProject.name = "Nexora"
include(":app")
>>>>>>> 1234b5a6 (Kotlin dosyaları eklendi)
