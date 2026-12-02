import com.android.build.gradle.internal.cxx.configure.gradleLocalProperties
import com.android.build.gradle.internal.tasks.AarMetadataReader.Companion.load
import java.util.Properties
import java.io.FileInputStream


plugins {
    alias(libs.plugins.android.application)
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
}
