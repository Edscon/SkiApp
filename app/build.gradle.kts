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
if ((admobAppId == null || admobRewardedId == null) &&
    gradle.startParameter.taskNames.any { it.contains("release", ignoreCase = true) }
) {
    logger.warn("AdMob: faltan admob.appId o admob.rewardedId en local.properties; la versión release lleva los anuncios de prueba.")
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

tasks.withType<Test>().configureEach {
    if (!pacing) exclude("**/PacingFullGameTest*")
    // Si un test se cuelga (p. ej. un bucle de coroutines que no se para), Gradle lo corta a los 10 min.
    timeout = Duration.ofMinutes(10)
    systemProperty("skiapp.screenshotDir", layout.projectDirectory.dir("screenshots").asFile.absolutePath)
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
