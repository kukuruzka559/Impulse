import com.android.build.gradle.internal.cxx.configure.gradleLocalProperties
import com.android.build.gradle.internal.tasks.AarMetadataReader.Companion.load
import java.util.Properties
import java.io.FileInputStream


plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
}

val localProperties = Properties()
val localPropertiesFile = rootProject.file("local.properties")
if (localPropertiesFile.exists()) {
    localProperties.load(FileInputStream(localPropertiesFile))
}

//val localProperties = java.util.Properties().apply {
//    val file = rootProject.file("local.properties")
//
//    if (file.exists()) {
//        file.inputStream().use { load(it) }
//    }
//}

val mapkitApiKey = localProperties.getProperty(
    "MAPKIT_API_KEY",
    ""
)
val geocoderApiKey = localProperties.getProperty("Geocoder_API_KEY", "")
val apiBaseUrl = localProperties.getProperty(
    "API_BASE_URL",""
//    "http://192.168.100.3:8080/"
//    "https://qtvxp-45-149-174-7.run.pinggy-free.link/"
//    "http://10.251.99.129:8080"
)



android {
    namespace = "com.example.impulse"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.example.impulse"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        buildConfigField( "String", "MAPKIT_API_KEY", "\"$mapkitApiKey\"" )
        buildConfigField("String", "GEOCODER_API_KEY", "\"$geocoderApiKey\"")
        buildConfigField("String", "API_BASE_URL", "\"$apiBaseUrl\"")
    }

    buildFeatures {
        viewBinding = true
        buildConfig = true
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }
}

room {
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    implementation("androidx.core:core-ktx:1.19.1")
    implementation("androidx.appcompat:appcompat:1.8.0")
    implementation("androidx.fragment:fragment-ktx:1.9.1")

    // Navigation Component
    implementation("androidx.navigation:navigation-fragment-ktx:2.10.2")
    implementation("androidx.navigation:navigation-ui-ktx:2.10.2")

    // Material Design 3
    implementation("com.google.android.material:material:1.14.0")

    // ConstraintLayout
    implementation("androidx.constraintlayout:constraintlayout:2.2.1")

    // RecyclerView
    implementation("androidx.recyclerview:recyclerview:1.4.0")

    // Glide
    implementation("com.github.bumptech.glide:glide:5.0.5")

    // Yandex Maps
    implementation("com.yandex.android:maps.mobile:4.45.0-lite")

    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.gson)
    implementation(libs.okhttp)
    implementation(libs.gson)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    implementation(libs.datastore.preferences)
    implementation(libs.security.crypto)
    implementation(libs.lifecycle.viewmodel.ktx)
    ksp(libs.room.compiler)

    testImplementation("junit:junit:4.13.2")
}
