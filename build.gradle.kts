// Gemeinsame Konfiguration aller Module. Die Module selbst:
//   core             - Azure-Service-Bus-Zugriff, Modell, Hilfsklassen (ohne UI)
//   desktop          - eigenständige JavaFX-Anwendung inkl. Fat-JARs
//   intellij-plugin  - IntelliJ-Plugin (Tool Window)

plugins {
    id("org.openjfx.javafxplugin") version "0.1.0" apply false
    id("com.gradleup.shadow") version "9.6.1" apply false
    id("org.jetbrains.intellij.platform") version "2.20.1" apply false
}

allprojects {
    group = "com.github.hirtenfelder"
    version = "0.3.0"
}

subprojects {
    apply(plugin = "java")

    repositories {
        mavenCentral()
    }

    extensions.configure<JavaPluginExtension> {
        toolchain {
            languageVersion = JavaLanguageVersion.of(25)
        }
    }

    tasks.withType<JavaCompile>().configureEach {
        options.encoding = "UTF-8"
    }

    tasks.withType<Test>().configureEach {
        useJUnitPlatform()
    }

    dependencies {
        "testImplementation"(platform("org.junit:junit-bom:6.1.3"))
        "testImplementation"("org.junit.jupiter:junit-jupiter")
        "testRuntimeOnly"("org.junit.platform:junit-platform-launcher")
    }
}
