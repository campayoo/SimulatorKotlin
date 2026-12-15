// Fichero raíz: solo declara los plugins; cada módulo los aplica.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.dokka) apply false
}

// La carpeta del proyecto en OneDrive ("Conselleria d'Educació") tiene tilde y apóstrofo, y en Windows
// el ejecutor de tests de Gradle no encuentra las clases compiladas en esa ruta (ClassNotFoundException).
// Solo si la ruta no es ASCII, las salidas de compilación van a ~/.infiltrado-build. En CI no cambia nada.
if (rootDir.absolutePath.any { it.code > 127 }) {
    allprojects {
        layout.buildDirectory.set(File(System.getProperty("user.home"), ".infiltrado-build/${project.name}"))
    }
}
