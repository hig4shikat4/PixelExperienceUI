import java.net.URL


plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.pixelexperience.ui"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.pixelexperience.ui"
        minSdk = 31
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2025.10.00")

    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.animation:animation")

    // Material 3 gerenciado pelo Compose BOM
    implementation("androidx.compose.material3:material3")

    implementation("androidx.compose.material:material-icons-extended")
    debugImplementation("androidx.compose.ui:ui-tooling")

    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.9.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.0")
    implementation("androidx.datastore:datastore-preferences:1.1.4")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
}



// Download the OFL-licensed Google Sans Flex font and unpack the supplied Pixel weather vectors.
// Keeping these generated assets out of Git avoids committing large binary font files.
val downloadGoogleSansFlex by tasks.registering {
    val fontFile = layout.projectDirectory.file("src/main/res/font/google_sans_flex.ttf")
    val licenseFile = layout.projectDirectory.file("src/main/assets/OFL_Google_Sans_Flex.txt")
    outputs.files(fontFile, licenseFile)

    doLast {
        fun download(url: String, destination: java.io.File) {
            destination.parentFile.mkdirs()
            val connection = URL(url).openConnection().apply {
                connectTimeout = 15_000
                readTimeout = 30_000
            }
            connection.getInputStream().use { input ->
                destination.outputStream().use { output -> input.copyTo(output) }
            }
        }

        download(
            "https://raw.githubusercontent.com/google/fonts/main/ofl/googlesansflex/GoogleSansFlex%5BGRAD%2CROND%2Copsz%2Cslnt%2Cwdth%2Cwght%5D.ttf",
            fontFile.asFile
        )
        download(
            "https://raw.githubusercontent.com/google/fonts/main/ofl/googlesansflex/OFL.txt",
            licenseFile.asFile
        )
    }
}

val unpackPixelWeatherIcons by tasks.registering {
    val archive = layout.projectDirectory.file("weather-icons-res.zip")
    val drawableDir = layout.projectDirectory.dir("src/main/res/drawable")
    inputs.file(archive)
    outputs.dir(drawableDir)

    doLast {
        project.copy {
            from(zipTree(archive.asFile))
            include("*.xml")
            into(drawableDir.asFile)
        }
    }
}

tasks.named("preBuild").configure {
    dependsOn(downloadGoogleSansFlex, unpackPixelWeatherIcons)
}
