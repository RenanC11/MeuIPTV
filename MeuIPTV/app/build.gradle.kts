plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// No GitHub Actions, cada build ganha um número novo (1, 2, 3…). Esse número vira a
// versão do app e a tag do release (v1, v2…), e é assim que o botão de atualização compara.
val buildNumber = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1

// Repositório onde o app procura atualizações (ex.: "seuusuario/MeuIPTV").
// No GitHub Actions é preenchido sozinho; no Android Studio use updateRepo em gradle.properties.
val updateRepo = System.getenv("GITHUB_REPOSITORY")
    ?: (project.findProperty("updateRepo") as String?).orEmpty()

android {
    namespace = "com.exemplo.meuiptv"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.exemplo.meuiptv"
        minSdk = 22          // Fire OS 5 (Fire Stick mais antigo) em diante
        targetSdk = 34
        versionCode = buildNumber
        versionName = "1.$buildNumber"
        buildConfigField("String", "UPDATE_REPO", "\"$updateRepo\"")
    }

    buildFeatures {
        buildConfig = true
    }

    // Chave fixa: todas as versões saem com a mesma assinatura, então a atualização
    // instala por cima da anterior sem precisar desinstalar.
    signingConfigs {
        create("app") {
            storeFile = file("meuiptv.keystore")
            storePassword = "meuiptv"
            keyAlias = "meuiptv"
            keyPassword = "meuiptv"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("app")
        }
        debug {
            signingConfig = signingConfigs.getByName("app")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    val media3 = "1.4.1"
    implementation("androidx.media3:media3-exoplayer:$media3")
    implementation("androidx.media3:media3-exoplayer-hls:$media3")
    implementation("androidx.media3:media3-ui:$media3")

    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.recyclerview:recyclerview:1.3.2")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.4")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("io.coil-kt:coil:2.7.0")
}
