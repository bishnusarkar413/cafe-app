import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val localProps = Properties().apply {
    val localFile = rootProject.file("local.properties")
    if (localFile.exists()) localFile.inputStream().use { load(it) }
}

fun quotedBuildConfig(value: String): String = "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\""

android {
    buildFeatures {
        buildConfig = true
    }
    namespace = "com.mummysredcafe.delivery"
    kotlinOptions {
        jvmTarget = "1.8"
    }
    compileSdk = (project.findProperty("termuxSdk") as String?)?.toInt() ?: 36
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }

    defaultConfig {
        applicationId = "com.mummysredcafe.delivery"
        minSdk = 24
        targetSdk = (project.findProperty("termuxSdk") as String?)?.toInt() ?: 36
        versionCode = 21
        versionName = "0.2.8"
        buildConfigField("String", "SUPABASE_URL", quotedBuildConfig(localProps.getProperty("SUPABASE_URL", "")))
        buildConfigField("String", "SUPABASE_PUBLISHABLE_KEY", quotedBuildConfig(localProps.getProperty("SUPABASE_PUBLISHABLE_KEY", "")))
        // Separate read-only image source project; core orders/auth stay on SUPABASE_URL.
        buildConfigField("String", "SUPABASE_IMAGE_URL", quotedBuildConfig(localProps.getProperty("SUPABASE_IMAGE_URL", localProps.getProperty("SUPABASE_URL", ""))))
        buildConfigField("String", "SUPABASE_IMAGE_PUBLISHABLE_KEY", quotedBuildConfig(localProps.getProperty("SUPABASE_IMAGE_PUBLISHABLE_KEY", "")))
        buildConfigField("String", "PRIVACY_POLICY_URL", quotedBuildConfig(localProps.getProperty("PRIVACY_POLICY_URL", "")))
        buildConfigField("String", "SUPABASE_IMAGE_BUCKET", quotedBuildConfig(localProps.getProperty("SUPABASE_IMAGE_BUCKET", "menu-images")))
    }
    signingConfigs {
        create("release") {
            val ks = localProps.getProperty("RELEASE_STORE_FILE", "")
            if (ks.isNotBlank()) {
                storeFile = rootProject.file(ks)
                storePassword = localProps.getProperty("RELEASE_STORE_PASSWORD", "")
                keyAlias = localProps.getProperty("RELEASE_KEY_ALIAS", "")
                keyPassword = localProps.getProperty("RELEASE_KEY_PASSWORD", "")
            }
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            if (localProps.getProperty("RELEASE_STORE_FILE", "").isNotBlank()) signingConfig = signingConfigs.getByName("release")
        }
    }
}
dependencies {
    implementation("com.google.zxing:core:3.5.3")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-ktx:1.10.0")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
}
