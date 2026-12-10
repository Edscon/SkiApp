import java.time.Duration
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// AdMob. En debug van siempre los IDs de prueba de Google: pulsar anuncios reales desde una versión
// de desarrollo puede costar la cuenta. En release, los reales salen de local.properties o de
// gradle.properties (admob.appId y admob.rewardedId), nunca del código; si faltan, los de prueba.
val admobTestAppId = "ca-app-pub-3940256099942544~3347511713"
val admobTestRewardedId = "ca-app-pub-3940256099942544/5224354917"
val localProperties = Properties().apply {
    rootProject.file("local.properties").takeIf { it.isFile }?.inputStream()?.use { load(it) }
}
fun admobId(key: String): String? =
    (localProperties.getProperty(key) ?: providers.gradleProperty(key).orNull)?.trim()?.takeIf { it.isNotEmpty() }
val admobAppId = admobId("admob.appId")
val admobRewardedId = admobId("admob.rewardedId")

// Sin los IDs reales, la versión de la tienda llevaría los anuncios de prueba de Google (que no
// pagan) sin que nadie lo notara: empaquetarla (bundleRelease, assembleRelease) falla. Para
// empaquetarla con los de prueba a propósito, `-PallowTestAds`. Los tests no empaquetan: no les afecta.
val allowTestAds = providers.gradleProperty("allowTestAds").isPresent
val missingAdMobIds = listOfNotNull(
    "admob.appId".takeIf { admobAppId == null },
    "admob.rewardedId".takeIf { admobRewardedId == null },
)
val checkReleaseAdMob = tasks.register("checkReleaseAdMob") {
    description = "Comprueba que la versión release lleva los IDs reales de AdMob."
    val missing = missingAdMobIds
    val allowed = allowTestAds
    doLast {
        if (missing.isEmpty()) return@doLast
        val what = (if (missing.size > 1) "faltan " else "falta ") + missing.joinToString(" y ")
        if (!allowed) {
            throw GradleException(
                "AdMob: $what en local.properties (o pásalos con " + missing.joinToString(" ") { "-P$it=..." } +
                    "). Sin los IDs reales, la versión release llevaría los anuncios de prueba de Google. " +
                    "Para empaquetarla así a propósito, añade -PallowTestAds.",
            )
        }
        logger.warn("AdMob: -PallowTestAds: la versión release lleva los anuncios de prueba ($what).")
    }
}
// R8 en modo completo no guarda el constructor vacío de una clase solo porque una regla `-keep class X`
// la guarde: hace falta `{ <init>(); }`. WorkManager 2.7.0 y Room 2.2.5, que trae AdMob, crean estas
// clases por su nombre, con reflexión, y sus reglas no lo piden: sin el constructor de la base de datos,
// la versión release se cerraba nada más abrirse. app/proguard-rules.pro los guarda; esta tarea lo
// comprueba con seeds.txt, la lista de lo que R8 guarda por las reglas: si una clase está, su
// constructor vacío también. Una clase que no está no entra en la app y no se comprueba.
val createdByName = listOf(
    "androidx.work.impl.WorkDatabase_Impl",
    "androidx.work.OverwritingInputMerger",
    "androidx.work.ArrayCreatingInputMerger",
)
val checkReleaseR8 = tasks.register("checkReleaseR8") {
    description = "Comprueba que R8 guarda los constructores que se usan por reflexión."
    dependsOn("minifyReleaseWithR8")
    val seeds = layout.buildDirectory.file("outputs/mapping/release/seeds.txt")
    val classes = createdByName
    doLast {
        val file = seeds.get().asFile
        if (!file.isFile) throw GradleException("R8: falta ${file.path}; sin él no se pueden comprobar los constructores.")
        val kept = file.readLines().toSet()
        val missing = classes.filter { it in kept && "$it: ${it.substringAfterLast('.')}()" !in kept }
        if (missing.isNotEmpty()) {
            throw GradleException(
                "R8 ha quitado el constructor vacío de " + missing.joinToString() + ". Se crean por su nombre " +
                    "y, sin él, la app falla (la base de datos de WorkManager, nada más abrirse). Guárdalo con " +
                    "`-keep class ... { <init>(); }` en app/proguard-rules.pro.",
            )
        }
    }
}
tasks.matching { it.name == "packageRelease" || it.name == "packageReleaseBundle" }.configureEach {
    dependsOn(checkReleaseAdMob, checkReleaseR8)
}

android {
    namespace = "com.skiapp"
    compileSdk {
        // Última versión estable del SDK: Android 37.2 (API 37, versión menor 2).
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "com.skiapp"
        minSdk = 26
        targetSdk = 37
        versionCode = 2
        versionName = "0.2.0"
    }

    buildTypes {
        debug {
            manifestPlaceholders["admobAppId"] = admobTestAppId
            buildConfigField("String", "ADMOB_REWARDED_ID", "\"$admobTestRewardedId\"")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            manifestPlaceholders["admobAppId"] = admobAppId ?: admobTestAppId
            buildConfigField("String", "ADMOB_REWARDED_ID", "\"${admobRewardedId ?: admobTestRewardedId}\"")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        // Para enseñar la versión en Ajustes y para el ID del bloque de anuncios.
        buildConfig = true
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }
}

// Los tests de UI (Robolectric + capturas, en src/uiTest) son más lentos y descargan una imagen de
// Android: solo se compilan y ejecutan con `./gradlew test -PuiTests`. Las capturas van a app/screenshots/.
val uiTests = providers.gradleProperty("uiTests").isPresent
if (uiTests) {
    // Con el Kotlin integrado de AGP 9, los .kt de un directorio extra se registran en `kotlin`.
    android.sourceSets.getByName("test").kotlin.srcDir("src/uiTest/java")
}

// Las partidas enteras del test de ritmo (PacingFullGameTest) tardan más de dos minutos: solo se
// ejecutan con `./gradlew test -Ppacing`. Los hitos de la primera temporada (PacingTest) van siempre.
val pacing = providers.gradleProperty("pacing").isPresent

// Con `-Pscreen=w360dp-h640dp`, los tests de capturas que llevan ScreenSizeRule se dibujan a ese
// tamaño y guardan sus capturas en app/screenshots/w360dp-h640dp/.
val screen = providers.gradleProperty("screen").orNull

tasks.withType<Test>().configureEach {
    if (!pacing) exclude("**/PacingFullGameTest*")
    // Si un test se cuelga (p. ej. un bucle de coroutines que no se para), Gradle lo corta a los 10 min.
    timeout = Duration.ofMinutes(10)
    val shots = if (screen == null) "screenshots" else "screenshots/$screen"
    systemProperty("skiapp.screenshotDir", layout.projectDirectory.dir(shots).asFile.absolutePath)
    if (screen != null) systemProperty("skiapp.screen", screen)
    systemProperty("robolectric.graphicsMode", "NATIVE")
    systemProperty("roborazzi.test.record", "true")
    maxHeapSize = "3g"
    testLogging {
        events("failed")
        showStandardStreams = project.hasProperty("showTestOutput")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.play.services.ads)
    implementation(libs.user.messaging.platform)
    implementation(libs.billing.ktx)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    if (uiTests) {
        testImplementation(platform(libs.androidx.compose.bom))
        testImplementation(libs.androidx.compose.ui.test.junit4)
        testImplementation(libs.robolectric)
        testImplementation(libs.roborazzi)
        testImplementation(libs.roborazzi.compose)
    }
}
