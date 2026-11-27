import com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar

plugins {
    application
    id("org.openjfx.javafxplugin") version "0.1.0"
    id("com.gradleup.shadow") version "9.6.1"
}

group = "com.github.hirtenfelder"
version = "0.2.0"

repositories {
    mavenCentral()
}

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
}

val javafxVersion = "27.0.1"

javafx {
    version = javafxVersion
    modules = listOf("javafx.controls")
}

dependencies {
    implementation("com.azure:azure-messaging-servicebus:7.19.1")
    runtimeOnly("org.slf4j:slf4j-simple:2.0.17")

    testImplementation(platform("org.junit:junit-bom:6.1.3"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

application {
    mainClass = "com.github.hirtenfelder.jsbe.Launcher"
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
}

tasks.test {
    useJUnitPlatform()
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
        from(rootDir) {
            include("LICENSE", "THIRD-PARTY-NOTICES.md")
            into("META-INF")
            rename { "JServiceBusExplorer-$it" }
        }
        configurations = listOf(fatJarBase, fx)
        mergeServiceFiles()
        exclude("module-info.class", "META-INF/*.SF", "META-INF/*.DSA", "META-INF/*.RSA")
        manifest {
            attributes(
                "Main-Class" to "com.github.hirtenfelder.jsbe.Launcher",
                "Implementation-Title" to "JServiceBus Explorer",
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
