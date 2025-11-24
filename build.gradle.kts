plugins {
    id("com.android.application") version "8.13.1" apply false
    id("org.jetbrains.kotlin.android") version "1.9.24" apply false

    // --- ¡¡ESTA ES LA LÍNEA QUE FALTABA!! ---
    // Declara el plugin de serialización para todo el proyecto
    id("org.jetbrains.kotlin.plugin.serialization") version "1.9.23" apply false
}