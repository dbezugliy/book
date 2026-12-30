import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Release signing comes from ~/.bookclub/signing.properties on this PC, or from
// environment variables in GitHub Actions. The key itself never lives in the repository.
val signing = Properties().apply {
    val f = File(System.getProperty("user.home"), ".bookclub/signing.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
fun secret(name: String): String? = System.getenv(name)?.takeIf { it.isNotBlank() } ?: signing.getProperty(name)

android {
    namespace = "com.bookclub.app"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.bookclub.app"
        minSdk = 29
        targetSdk = 36
        versionCode = System.getenv("VERSION_CODE")?.toIntOrNull() ?: 1
        versionName = System.getenv("VERSION_NAME")?.takeIf { it.isNotBlank() } ?: "1.0.0-local"
        manifestPlaceholders["label"] = "Book Club"
    }
    signingConfigs {
        if (secret("KEYSTORE_FILE") != null) create("release") {
            storeFile = file(secret("KEYSTORE_FILE")!!)
            storePassword = secret("KEYSTORE_PASSWORD")
            keyAlias = "bookclub"
            keyPassword = secret("KEYSTORE_PASSWORD")
        }
    }
    buildTypes {
        // Separate id, so a test build never collides with the installed release.
        debug { applicationIdSuffix = ".debug"; manifestPlaceholders["label"] = "Book Club (test)" }
        release {
            signingConfig = signingConfigs.findByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

// The app shows the website's own page and font, copied from the top of the repository on every build.
val copySite = tasks.register<Sync>("copySite") {
    from(rootProject.file("..")) { include("index.html", "Boldstrom.otf") }
    into(layout.projectDirectory.dir("src/main/assets/web"))
}
tasks.named("preBuild") { dependsOn(copySite) }

dependencies {
    implementation("androidx.activity:activity-ktx:1.8.2")
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.webkit:webkit:1.12.1")
}
