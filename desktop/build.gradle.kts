import com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar

plugins {
    application
    id("org.openjfx.javafxplugin")
    id("com.gradleup.shadow")
}

// Dateinamen der JARs: ASBExplorer-<version>[-<plattform>].jar
base {
    archivesName = "ASBExplorer"
}

val javafxVersion = "27.0.1"

javafx {
    version = javafxVersion
    modules = listOf("javafx.controls")
}

dependencies {
    implementation(project(":core"))
    runtimeOnly("org.slf4j:slf4j-simple:2.0.17")
}

application {
    mainClass = "com.github.hirtenfelder.asbexplorer.Launcher"
}

// ---------------------------------------------------------------------------------------------------------
// Ausführbare Fat-JARs (java -jar ...) je Zielplattform. JavaFX enthält plattformspezifische native
// Bibliotheken, daher gibt es pro Plattform ein eigenes JAR. Bauen mit: ./gradlew fatJars

/** Laufzeit-Abhängigkeiten ohne JavaFX (das JavaFX-Plugin liefert sonst die Variante des Build-Rechners). */
val fatJarBase: Configuration by configurations.creating {
    extendsFrom(configurations.runtimeClasspath.get())
    exclude(group = "org.openjfx")
    isCanBeConsumed = false
    isCanBeResolved = true
}

/** Name -> (Archiv-Classifier, Betriebssystem, Architektur) gemäß den Gradle-Variant-Attributen von JavaFX. */
val fatJarPlatforms = mapOf(
    "macAarch64" to Triple("mac-aarch64", OperatingSystemFamily.MACOS, MachineArchitecture.ARM64), // Apple Silicon
    "macX64" to Triple("mac-x64", OperatingSystemFamily.MACOS, MachineArchitecture.X86_64),        // Intel-Mac
    "win" to Triple("win-x64", OperatingSystemFamily.WINDOWS, MachineArchitecture.X86_64),
    "linux" to Triple("linux-x64", OperatingSystemFamily.LINUX, MachineArchitecture.X86_64),
    "linuxAarch64" to Triple("linux-aarch64", OperatingSystemFamily.LINUX, MachineArchitecture.ARM64), // z.B. Raspberry Pi
)

val fatJarTasks = fatJarPlatforms.map { (name, platform) ->
    val (classifier, os, arch) = platform
    val fx = configurations.create("javafx${name.replaceFirstChar { it.uppercase() }}") {
        isCanBeConsumed = false
        isCanBeResolved = true
        attributes {
            attribute(Usage.USAGE_ATTRIBUTE, objects.named(Usage.JAVA_RUNTIME))
            attribute(Category.CATEGORY_ATTRIBUTE, objects.named(Category.LIBRARY))
            attribute(LibraryElements.LIBRARY_ELEMENTS_ATTRIBUTE, objects.named(LibraryElements.JAR))
            attribute(OperatingSystemFamily.OPERATING_SYSTEM_ATTRIBUTE, objects.named(os))
            attribute(MachineArchitecture.ARCHITECTURE_ATTRIBUTE, objects.named(arch))
        }
    }
    listOf("base", "graphics", "controls").forEach { module ->
        dependencies.add(fx.name, "org.openjfx:javafx-$module:$javafxVersion")
    }
    tasks.register<ShadowJar>("fatJar${name.replaceFirstChar { it.uppercase() }}") {
        group = "distribution"
        description = "Ausführbares JAR inkl. aller Abhängigkeiten für $classifier"
        archiveClassifier = classifier
        from(sourceSets.main.get().output)
        // Eigene Lizenz und Third-Party-Notices mit eindeutigen Namen, damit sie nicht mit den
        // META-INF/LICENSE-Dateien der Abhängigkeiten kollidieren
        from(rootProject.rootDir) {
            include("LICENSE", "THIRD-PARTY-NOTICES.md")
            into("META-INF")
            rename { "ASBExplorer-$it" }
        }
        configurations = listOf(fatJarBase, fx)
        mergeServiceFiles()
        exclude("module-info.class", "META-INF/*.SF", "META-INF/*.DSA", "META-INF/*.RSA")
        manifest {
            attributes(
                "Main-Class" to "com.github.hirtenfelder.asbexplorer.Launcher",
                "Implementation-Title" to "ASB Explorer – The Azure Service Bus Explorer",
                "Implementation-Version" to project.version,
                "Enable-Native-Access" to "ALL-UNNAMED",
            )
        }
    }
}

tasks.register("fatJars") {
    group = "distribution"
    description = "Baut die ausführbaren JARs für alle Plattformen"
    dependsOn(fatJarTasks)
}

// Das Standard-shadowJar (Variante des Build-Rechners) wird nicht benötigt
tasks.named("shadowJar") { enabled = false }

// ---------------------------------------------------------------------------------------------------------
// Installer mit eingebauter Java-Laufzeit (jpackage): DMG (macOS), MSI (Windows), DEB/RPM (Linux).
// jpackage baut nur für das Betriebssystem, auf dem es läuft - daher werden die Installer in GitHub Actions
// auf macOS- und Windows-Runnern gebaut (.github/workflows/installers.yml).
//   ./gradlew :desktop:jpackage                          -> Installer für den Build-Rechner
//   ./gradlew :desktop:jpackage -PinstallerType=rpm      -> RPM statt DEB (Linux)
//   ./gradlew :desktop:jpackage -PinstallerType=app-image -> nur das App-Verzeichnis (zum Testen)

val hostOs = System.getProperty("os.name").lowercase()
val hostArch = System.getProperty("os.arch").lowercase()
val hostPlatform = when {
    hostOs.contains("mac") -> if (hostArch == "aarch64" || hostArch == "arm64") "macAarch64" else "macX64"
    hostOs.contains("win") -> "win"
    hostArch == "aarch64" || hostArch == "arm64" -> "linuxAarch64"
    else -> "linux"
}
val hostClassifier = fatJarPlatforms.getValue(hostPlatform).first
val hostFatJar = tasks.named<ShadowJar>("fatJar${hostPlatform.replaceFirstChar { it.uppercase() }}")
val installerType = providers.gradleProperty("installerType").getOrElse(
    when {
        hostOs.contains("mac") -> "dmg"
        hostOs.contains("win") -> "msi"
        else -> "deb"
    }
)
val jpackageInput = layout.buildDirectory.dir("jpackage/input")
val jpackageDest = layout.buildDirectory.dir("jpackage/dist")
val packagingDir = layout.projectDirectory.dir("src/packaging")
val jpackageTool = javaToolchains.launcherFor { languageVersion = JavaLanguageVersion.of(25) }.map {
    it.metadata.installationPath.file("bin/jpackage" + if (hostOs.contains("win")) ".exe" else "").asFile.path
}

val jpackagePrepare = tasks.register<Sync>("jpackagePrepare") {
    description = "Kopiert das Fat-JAR des Build-Rechners als Eingabe für jpackage"
    from(hostFatJar)
    into(jpackageInput)
}

tasks.register<Exec>("jpackage") {
    group = "distribution"
    description = "Baut einen Installer ($installerType) mit eingebauter Java-Laufzeit für den Build-Rechner"
    dependsOn(jpackagePrepare)

    // jpackage erlaubt nur Zahlen; unter macOS darf die erste Zahl nicht 0 sein
    val appVersion = project.version.toString().substringBefore('-')
    val jarName = hostFatJar.flatMap { it.archiveFileName }
    val mac = hostOs.contains("mac")
    val windows = hostOs.contains("win")

    doFirst {
        if (mac && installerType != "app-image" && appVersion.substringBefore('.').toInt() < 1) {
            throw GradleException(
                "Version $appVersion ist für macOS-Pakete nicht erlaubt: jpackage verlangt, dass die erste Zahl " +
                    "mindestens 1 ist (z.B. 1.0.0). Bitte 'version' im Haupt-build.gradle.kts anpassen."
            )
        }
        jpackageDest.get().asFile.deleteRecursively()
    }

    executable = jpackageTool.get()
    argumentProviders.add(CommandLineArgumentProvider {
        val args = mutableListOf(
            "--type", installerType,
            "--name", "ASB Explorer",
            "--app-version", appVersion,
            "--vendor", "Raphael Hirtenfelder",
            "--description", "The Azure Service Bus Explorer",
            "--copyright", "Copyright (c) 2026 Raphael Hirtenfelder",
            "--input", jpackageInput.get().asFile.path,
            "--main-jar", jarName.get(),
            "--main-class", "com.github.hirtenfelder.asbexplorer.Launcher",
            "--java-options", "--enable-native-access=ALL-UNNAMED",
            "--dest", jpackageDest.get().asFile.path,
        )
        val installer = installerType != "app-image"
        when {
            mac -> args += listOf(
                "--icon", packagingDir.file("app.icns").asFile.path,
                "--mac-package-identifier", "com.github.hirtenfelder.jsbe", // Bundle-ID von vor der Umbenennung - nicht ändern
                "--mac-package-name", "ASB Explorer", // Menüleiste, max. 16 Zeichen
            )
            windows -> {
                args += listOf("--icon", packagingDir.file("app.ico").asFile.path)
                if (installer) {
                    args += listOf(
                        "--win-menu",
                        "--win-menu-group", "ASB Explorer",
                        "--win-shortcut",
                        "--win-dir-chooser",
                        "--win-per-user-install", // Installation ohne Administratorrechte
                        // Feste ID, damit eine neue Version die alte beim Installieren ersetzt - nie ändern!
                        "--win-upgrade-uuid", "94c9f297-4e59-476d-954f-08ceda05b04b",
                        "--license-file", rootProject.file("LICENSE").path,
                    )
                }
            }
            else -> {
                args += listOf("--icon", file("src/main/resources/com/github/hirtenfelder/asbexplorer/icons/app-256.png").path)
                if (installer) {
                    args += listOf(
                        "--linux-package-name", "asbexplorer",
                        "--linux-shortcut",
                        "--linux-menu-group", "Development",
                        "--linux-app-category", "devel",
                    )
                    // JavaFX benötigt GTK 3; jpackage erkennt das nicht selbst, da die nativen JavaFX-Bibliotheken
                    // im Fat-JAR liegen. Ubuntu 24.04+ benennt das Paket in libgtk-3-0t64 um.
                    when (installerType) {
                        "deb" -> args += listOf("--linux-package-deps", "libgtk-3-0 | libgtk-3-0t64")
                        "rpm" -> args += listOf("--linux-package-deps", "gtk3", "--linux-rpm-license-type", "MIT")
                    }
                }
            }
        }
        args
    })

    doLast {
        // Einheitliche Dateinamen wie bei den Fat-JARs, z.B. ASBExplorer-1.0.0-mac-aarch64.dmg
        jpackageDest.get().asFile.listFiles { f -> f.isFile && f.extension in setOf("dmg", "pkg", "msi", "exe", "deb", "rpm") }
            ?.forEach { f ->
                val target = File(f.parentFile, "ASBExplorer-${project.version}-$hostClassifier.${f.extension}")
                f.renameTo(target)
                logger.lifecycle("Installer: ${target.path}")
            }
    }
}
