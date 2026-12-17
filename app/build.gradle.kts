import org.jetbrains.kotlin.commonizer.OptimisticNumberCommonizationEnabledKey.alias
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.hilt.android)
    alias(libs.plugins.ksp)
    alias(libs.plugins.androidx.baselineprofile)
}

val localProperties = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) load(f.inputStream())
}

// ./gradlew assembleRelease -PcomposeReports  ->  app/build/compose-reports (stability / skippability)
if (project.hasProperty("composeReports")) {
    composeCompiler {
        reportsDestination = layout.buildDirectory.dir("compose-reports")
        metricsDestination = layout.buildDirectory.dir("compose-reports")
    }
}

android {
    namespace = "com.tobiso.tobisoappnative"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "com.tobiso.tobisoapp"
        minSdk = 24
        targetSdk = 37
        versionCode = 40
        versionName = "4.2.1"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    signingConfigs {
        create("release") {
            val keystorePropertiesFile = rootProject.file("app/keystore.properties")
            if (keystorePropertiesFile.exists()) {
                val keystoreProperties = Properties()
                keystoreProperties.load(keystorePropertiesFile.inputStream())
                
                keyAlias = keystoreProperties["keyAlias"] as String
                keyPassword = keystoreProperties["keyPassword"] as String
                storeFile = file(keystoreProperties["storeFile"] as String)
                storePassword = keystoreProperties["storePassword"] as String
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            // Produkční bezpečnostní nastavení
            isDebuggable = false
            isJniDebuggable = false
            signingConfig = signingConfigs.getByName("release")
            
            // Přidání build config fields pro rozlišení prostředí
            buildConfigField("boolean", "IS_PRODUCTION", "true")
            buildConfigField("String", "API_BASE_URL", "\"https://www.tobiso.com/api/\"")
            // Do NOT embed production secrets into BuildConfig. Load credentials from
            // a secure store (Android Keystore / EncryptedSharedPreferences) at runtime
            // or inject them via CI secrets into the secure store on device provisioning.
            buildConfigField("String", "API_USERNAME", "\"\"")
            buildConfigField("String", "API_PASSWORD", "\"\"")
            buildConfigField("String", "CERT_FINGERPRINT", "\"${localProperties["CERT_FINGERPRINT"] ?: ""}\"")
            // SECURITY_TOKEN_SECRET is sensitive; keep empty in BuildConfig for release builds.
            buildConfigField("String", "SECURITY_TOKEN_SECRET", "\"\"")
            buildConfigField("String", "CERT_PINS", "\"\"")
            buildConfigField("String", "CERT_PINS_BACKUP", "\"\"")
            // Public OAuth *web* client ID (the audience the server validates); empty hides the Google button.
            buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"${localProperties["GOOGLE_WEB_CLIENT_ID"] ?: ""}\"")
        }
        debug {
            isDebuggable = true
            isMinifyEnabled = false
            
            // Debug build config fields
            buildConfigField("boolean", "IS_PRODUCTION", "false")
            buildConfigField("String", "API_BASE_URL", "\"https://www.tobiso.com/api/\"")
            buildConfigField("String", "API_USERNAME", "\"${localProperties["API_USERNAME"] ?: ""}\"")
            buildConfigField("String", "API_PASSWORD", "\"${localProperties["API_PASSWORD"] ?: ""}\"")
            buildConfigField("String", "CERT_FINGERPRINT", "\"\"")
            buildConfigField("String", "SECURITY_TOKEN_SECRET", "\"${localProperties["SECURITY_TOKEN_SECRET"] ?: ""}\"")
            // Debug builds do not pin by default to ease local development.
            buildConfigField("String", "CERT_PINS", "\"\"")
            // Debug: no backup pins by default
            buildConfigField("String", "CERT_PINS_BACKUP", "\"\"")
            buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"${localProperties["GOOGLE_WEB_CLIENT_ID"] ?: ""}\"")
        }
    }
    testOptions {
        unitTests {
            isReturnDefaultValues = true
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
        isCoreLibraryDesugaringEnabled = true
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    ksp {
        arg("room.schemaLocation", "$projectDir/schemas")
    }
    // MigrationTestHelper reads the exported schemas straight from app/schemas.
    sourceSets["androidTest"].assets.srcDir("$projectDir/schemas")
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
    lint {
        disable += listOf("AutoboxingStateCreation", "MutableCollectionMutableState")
        abortOnError = false
    }
}

dependencies {

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.compose.foundation)
    
    // API dependencies
    implementation(libs.retrofit)
    implementation("com.jakewharton.retrofit:retrofit2-kotlinx-serialization-converter:0.8.0")
    implementation(libs.retrofit.coroutines.adapter)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.coil.compose)
    implementation(libs.androidx.splashscreen)
    implementation(libs.play.services.oss.licenses)
    implementation(libs.androidx.ui.text.google.fonts)
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.ui)
    implementation(libs.youtube.player)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.kotlinx.serialization.json)
    // Needed for kotlinx.serialization runtime lookups used by retrofit serializer

    
    testImplementation(libs.junit)
    testImplementation(libs.mockk)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.turbine)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)
    androidTestImplementation(libs.androidx.room.testing)
    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)

    // Hilt
    implementation(libs.hilt.android)
    implementation(libs.hilt.navigation.compose)
    ksp(libs.hilt.android.compiler)
    ksp(libs.androidx.room.compiler)
    ksp(libs.kotlin.metadata.jvm) // přidat

    // Room
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)

    // Baseline profile
    implementation(libs.androidx.profileinstaller)
    "baselineProfile"(project(":baselineprofile"))

    // Google sign-in (Credential Manager)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services.auth)
    implementation(libs.googleid)

    // Logging
    implementation(libs.timber)
    coreLibraryDesugaring(libs.desugar.jdk.libs)
}

// Baseline-profile variants (nonMinifiedRelease / benchmarkRelease) are only ever installed locally
// by the profile generator, so sign them with the debug key instead of the release keystore.
androidComponents {
    onVariants(selector().all()) { variant ->
        val name = variant.buildType.orEmpty()
        if (name.startsWith("nonMinified") || name.startsWith("benchmark")) {
            variant.signingConfig.setConfig(android.signingConfigs.getByName("debug"))
        }
    }
}
