plugins {
    id("org.jetbrains.intellij.platform")
}

repositories {
    intellijPlatform {
        defaultRepositories()
    }
}

// Gebaut wird gegen eine lokale IntelliJ-Installation, falls vorhanden (spart den Download der Plattform).
// Pfad überschreibbar mit: ./gradlew buildPlugin -PideaPath=/pfad/zur/idea
val localIde = file(providers.gradleProperty("ideaPath").getOrElse("/opt/ideaIU"))
val platformVersion = "2026.3"

dependencies {
    implementation(project(":core"))
    intellijPlatform {
        if (localIde.resolve("product-info.json").exists()) {
            local(localIde.path)
        } else {
            intellijIdea(platformVersion)
        }
    }
}

intellijPlatform {
    pluginConfiguration {
        version = project.version.toString()
        ideaVersion {
            sinceBuild = "263"
            untilBuild = provider { null }
        }
    }
    // Plugin Verifier (./gradlew :intellij-plugin:verifyPlugin) prüft die API-Kompatibilität
    pluginVerification {
        ides {
            if (localIde.resolve("product-info.json").exists()) {
                local(localIde)
            } else {
                create(org.jetbrains.intellij.platform.gradle.IntelliJPlatformType.IntellijIdea, platformVersion)
            }
        }
    }
    // Würde eine headless IDE starten - nicht nötig
    buildSearchableOptions = false
    instrumentCode = false
}

tasks.buildPlugin {
    archiveBaseName = "JServiceBusExplorer-IntelliJ"
}

// Lizenz und Third-Party-Notices ins Plugin-JAR (wie bei den Fat-JARs)
tasks.processResources {
    from(rootProject.rootDir) {
        include("LICENSE", "THIRD-PARTY-NOTICES.md")
        into("META-INF")
        rename { "JServiceBusExplorer-$it" }
    }
}
