// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.google.services) apply false
}

// En Windows + OneDrive, la sincronizacion bloquea archivos .dex y supera el limite de 260 caracteres.
// Si el proyecto esta dentro de OneDrive, redirigimos build/ a una carpeta local corta fuera de OneDrive.
val isInsideOneDrive = rootDir.absolutePath.contains("OneDrive", ignoreCase = true)
if (isInsideOneDrive) {
    val externalBuildRoot = file("${System.getProperty("user.home")}/.android-builds/${rootProject.name}")
    layout.buildDirectory.set(externalBuildRoot.resolve("root"))
    subprojects {
        layout.buildDirectory.set(externalBuildRoot.resolve(project.name))
    }
}
