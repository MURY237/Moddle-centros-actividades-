// En un script de Gradle, «java» es la extensión java { } del proyecto, no el paquete:
// java.util.Base64 no resuelve, así que se importa.
import java.util.Base64

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.roborazzi)
}

// Servidor de los grupos (Supabase). Se lee del entorno —los secretos de GitHub en CI— o de
// gradle.properties. Sin él la app compila igual y la pestaña de grupos explica qué falta.
fun ajusteSupabase(entorno: String, propiedad: String): String =
    System.getenv(entorno)?.takeIf { it.isNotBlank() }
        ?: (project.findProperty(propiedad) as String?).orEmpty()

val supabaseUrl = ajusteSupabase("SUPABASE_URL", "supabase.url").trim().trimEnd('/')
val supabaseClave = ajusteSupabase("SUPABASE_CLAVE", "supabase.clave").trim()

// Van a parar a código Java generado: solo se aceptan si tienen la forma esperada.
if (supabaseUrl.isNotEmpty() && !Regex("""^https://[A-Za-z0-9.-]+(:\d+)?$""").matches(supabaseUrl)) {
    throw GradleException("supabase.url no parece la URL de un proyecto de Supabase: $supabaseUrl")
}
if (supabaseClave.isNotEmpty() && !Regex("""^[A-Za-z0-9._-]+$""").matches(supabaseClave)) {
    throw GradleException("supabase.clave tiene caracteres que no son de una clave de Supabase")
}

// La clave secreta se salta todas las reglas de la base de datos. Dentro de un APK, que
// cualquiera puede abrir, dejaría leer y borrar todos los grupos: con ella no se compila.
val claveSupabaseSecreta = supabaseClave.startsWith("sb_secret_") ||
    supabaseClave.split('.').let { partes ->
        partes.size == 3 && runCatching {
            String(Base64.getUrlDecoder().decode(partes[1]), Charsets.UTF_8)
        }.getOrDefault("").contains(Regex(""""role"\s*:\s*"service_role""""))
    }
if (claveSupabaseSecreta) {
    throw GradleException(
        "Esa es la clave SECRETA de Supabase (service_role). En la app va la pública: " +
            "«anon» o «publishable»."
    )
}

// Avisos al instante (Firebase Cloud Messaging). Se saca de google-services.json: del secreto
// FIREBASE_JSON en CI o del fichero app/google-services.json, que no se sube al repositorio.
// Sin él la app compila igual y los grupos avisan con la comprobación de cada 15 minutos.
// No se usa el plugin de Google: solo hacen falta cuatro datos, y así no es obligatorio.
@Suppress("UNCHECKED_CAST")
val firebase: Map<String, String> = run {
    val texto = System.getenv("FIREBASE_JSON")?.takeIf { it.isNotBlank() }
        ?: file("google-services.json").takeIf { it.exists() }?.readText()
        ?: return@run emptyMap()
    val raiz = groovy.json.JsonSlurper().parseText(texto) as Map<String, Any?>
    // La clave privada de la cuenta de servicio dentro de un APK dejaría a cualquiera mandar
    // avisos en nombre del proyecto: con ella no se compila.
    if (raiz["type"] == "service_account" || raiz.containsKey("private_key")) {
        throw GradleException(
            "FIREBASE_JSON tiene la CLAVE PRIVADA de la cuenta de servicio. Esa va solo en Supabase " +
                "(secreto FIREBASE_CUENTA). En FIREBASE_JSON va google-services.json."
        )
    }
    val proyecto = raiz["project_info"] as? Map<String, Any?>
    val clientes = raiz["client"] as? List<Map<String, Any?>>
    if (proyecto == null || clientes == null) {
        throw GradleException(
            "FIREBASE_JSON no es un google-services.json (le faltan project_info y client). " +
                "Descárgalo en Firebase: Configuración del proyecto > Tus apps > Android."
        )
    }
    val cliente = clientes.firstOrNull { c ->
        ((c["client_info"] as Map<String, Any?>)["android_client_info"] as Map<String, Any?>)["package_name"] ==
            "com.asir.moodleactividades"
    } ?: throw GradleException(
        "google-services.json no tiene ninguna app Android con el paquete com.asir.moodleactividades"
    )
    mapOf(
        "APP_ID" to (cliente["client_info"] as Map<String, Any?>)["mobilesdk_app_id"].toString(),
        "API_KEY" to ((cliente["api_key"] as List<Map<String, Any?>>).first()["current_key"]).toString(),
        "PROJECT_ID" to proyecto["project_id"].toString(),
        "SENDER_ID" to proyecto["project_number"].toString()
    )
}
println(
    if (firebase.isEmpty()) "Firebase: sin configurar (los grupos avisan cada 15 minutos)"
    else "Firebase: proyecto ${firebase["PROJECT_ID"]}"
)
// Van a los recursos de la app: solo con la forma esperada.
firebase.forEach { (clave, valor) ->
    if (!Regex("^[A-Za-z0-9:._-]+$").matches(valor)) {
        throw GradleException("google-services.json: $clave tiene una forma inesperada")
    }
}

android {
    namespace = "com.asir.moodleactividades"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.asir.moodleactividades"
        // Android 10 o superior. Por debajo no llegan parches de seguridad, y Android 8 ni
        // siquiera aplica la cadena de rotación de firma (ver «Cambiar de clave» en el README).
        minSdk = 29
        targetSdk = 35
        versionCode = 70
        versionName = "2.11.1"

        // Configuración pública (la clave publicable de Supabase y la de Firebase lo son por
        // diseño) como recursos, igual que hace el plugin de google-services, y no como
        // constantes de código: así no se confunde con un secreto metido en el programa.
        resValue("string", "config_supabase_url", supabaseUrl)
        resValue("string", "config_supabase_clave", supabaseClave)
        listOf("APP_ID", "API_KEY", "PROJECT_ID", "SENDER_ID").forEach { clave ->
            resValue("string", "config_firebase_" + clave.lowercase(), firebase[clave].orEmpty())
        }
    }

    // Firma fija: sin ella cada compilación firmaría distinto y Android rechazaría instalar
    // la actualización sobre la versión anterior.
    //
    // Por defecto, la clave de depuración del repositorio. Es pública, así que cualquiera
    // podría firmar un APK que Android aceptara como actualización de esta app. Con los
    // secretos FIRMA_* en CI se firma con una clave propia y privada (ver README); cambiar de
    // una a otra obliga a desinstalar una vez, porque Android no acepta el cambio de firma.
    signingConfigs {
        getByName("debug") {
            val almacenPropio = System.getenv("FIRMA_ALMACEN")
                ?.takeIf { it.isNotBlank() }
                ?.let { file(it) }
                ?.takeIf { it.exists() }
            if (almacenPropio != null) {
                storeFile = almacenPropio
                storePassword = System.getenv("FIRMA_CLAVE_ALMACEN")
                keyAlias = System.getenv("FIRMA_ALIAS")
                keyPassword = System.getenv("FIRMA_CLAVE")
            } else {
                storeFile = rootProject.file("debug.keystore")
                storePassword = "android"
                keyAlias = "androiddebugkey"
                keyPassword = "android"
            }
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("debug")
        }
        // Lo que se publica. Hasta la 2.5 se publicaba la compilación de depuración, que es
        // «debuggable»: con el móvil conectado por USB cualquiera podía entrar en los datos
        // de la app (run-as) o engancharle un depurador y leer el token y las contraseñas ya
        // descifradas. Esta no lo es. Misma firma, así que se instala encima sin perder nada.
        release {
            isDebuggable = false
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("debug")
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
        // Con minSdk 28 o más, el plugin guarda el código (.dex) sin comprimir: el APK de la
        // 2.9 pasó de 13 a 48 MB. La app se descarga del repositorio, muchas veces con datos
        // móviles: mejor comprimido, como hasta la 2.8.1.
        dex.useLegacyPackaging = true
    }

    // Las capturas se pintan con Robolectric, que necesita los recursos de la app.
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }
}

tasks.withType<Test>().configureEach {
    // Las pruebas de capturas solo se ejecutan cuando se piden: son lentas y no comprueban
    // nada, solo dejan las imágenes para revisarlas.
    val capturas = (project.findProperty("capturas") as String?) ?: "false"
    systemProperty("capturas", capturas)
    // Fuera de la batería normal: Robolectric arranca un Android entero aunque luego se salten.
    if (capturas != "true") exclude("**/capturas/**", "**/integracion/**")
    testLogging {
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
        events("failed")
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)

    implementation(libs.retrofit)
    implementation(libs.retrofit.scalars)
    implementation(libs.okhttp)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.work)
    implementation(libs.firebase.messaging)
    implementation(libs.androidx.security.crypto)

    debugImplementation(libs.androidx.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.ui.test.junit4)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    debugImplementation(libs.androidx.ui.test.manifest)
}
