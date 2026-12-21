rootProject.name = "automodpack-1.12.2-forge"

pluginManagement {
    repositories {
        gradlePluginPortal()
        maven { url = uri("https://maven.minecraftforge.net") }
        maven { url = uri("https://maven.fabricmc.net/") }
        maven { url = uri("https://files.minecraftforge.net/maven/") }
    }
}

// Stonecutter n'est plus nécessaire car nous avons intégré la tâche genVSCodeRuns directement dans le build.gradle

sourceControl {
    gitRepository(uri("../../")) {
        rootDir = file("../../")
        producesModule("pl.skidam:automodpack-core")
    }
}
