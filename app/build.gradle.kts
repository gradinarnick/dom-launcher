plugins { id("com.android.application") }

val buildNumber = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1
// Постоянный ключ подписи приходит из секрета SIGNING_KEYSTORE_BASE64.
val keystore = System.getenv("SIGNING_KEYSTORE_FILE")?.let { file(it) }?.takeIf { it.exists() }

android {
    namespace = "com.kolya.dom"
    compileSdk = 37
    defaultConfig {
        applicationId = "com.kolya.dom"
        minSdk = 31
        targetSdk = 37
        versionCode = buildNumber
        versionName = "1.0.$buildNumber"
    }
    signingConfigs {
        if (keystore != null) create("release") {
            storeFile = keystore
            storeType = "pkcs12"
            // Пароль открытый: секрет — сам файл ключа.
            storePassword = "domlauncher"
            keyAlias = "dom"
            keyPassword = "domlauncher"
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = if (keystore != null) signingConfigs.getByName("release")
                            else signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    lint { abortOnError = false; checkReleaseBuilds = false }
}
