import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// Datos privados de los equipos: se leen de local.properties, que no se sube a GitHub.
val propiedadesLocales = Properties().apply {
    val archivo = rootProject.file("local.properties")
    if (archivo.exists()) archivo.reader(Charsets.UTF_8).use { load(it) }
}

fun propiedadLocal(nombre: String): String {
    val valor = propiedadesLocales.getProperty(nombre, "").trim()
    return "\"" + valor.replace("\\", "\\\\").replace("\"", "\\\"") + "\""
}

android {
    namespace = "cl.yiyo0o.appmicasa"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "cl.yiyo0o.appmicasa"
        minSdk = 29
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField("String", "CONNECTLIFE_CORREO", propiedadLocal("connectlife.correo"))
        buildConfigField("String", "CONNECTLIFE_CLAVE", propiedadLocal("connectlife.clave"))
        buildConfigField("String", "XIAOMI_IP", propiedadLocal("xiaomi.ip"))
        buildConfigField("String", "XIAOMI_TOKEN", propiedadLocal("xiaomi.token"))
        // IA: clave gratis de Google AI Studio. Sin clave, la app usa solo el intérprete por reglas.
        buildConfigField("String", "GEMINI_CLAVE", propiedadLocal("gemini.clave"))
        buildConfigField("String", "GEMINI_MODELO", propiedadLocal("gemini.modelo"))
    }

    buildTypes {
        release {
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    // Vosk: palabra de activación sin internet. JNA va como aar para traer sus librerías nativas.
    implementation(libs.vosk.android) { artifact { type = "aar" } }
    implementation(libs.jna) { artifact { type = "aar" } }
    testImplementation(libs.junit)
    // org.json real para las pruebas en la JVM (el de Android no funciona fuera del teléfono).
    testImplementation(libs.json)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}