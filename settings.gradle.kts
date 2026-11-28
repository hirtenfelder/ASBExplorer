rootProject.name = "JServiceBusExplorer"

include("core", "desktop")

// Das IntelliJ-Plugin benötigt die IntelliJ-Plattform (lokal oder >1 GB Download). Für Builds, die es nicht
// brauchen (z.B. die Installer in GitHub Actions), lässt es sich mit -PwithoutPlugin ausschließen.
if (providers.gradleProperty("withoutPlugin").orNull == null) {
    include("intellij-plugin")
}
