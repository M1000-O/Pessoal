import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

// Dados da chave de assinatura. O arquivo fica fora do repositório.
val assinatura = Properties().apply {
    rootProject.file("assinatura.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}

android {
    namespace = "com.inglesnatela.app"
    compileSdk { version = release(37) { minorApiLevel = 2 } }
    defaultConfig {
        applicationId = "com.inglesnatela.app"
        minSdk = 28
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
    }
    signingConfigs {
        if (assinatura.isNotEmpty()) create("dono") {
            storeFile = rootProject.file(assinatura.getProperty("arquivo"))
            storePassword = assinatura.getProperty("senha")
            keyAlias = assinatura.getProperty("apelido")
            keyPassword = assinatura.getProperty("senha")
        }
    }
    buildTypes {
        debug { applicationIdSuffix = ".teste" }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "regras-r8.pro")
            signingConfig = signingConfigs.findByName("dono")
            ndk { abiFilters += "arm64-v8a" }
        }
        // A versão final em um celular simulado, com o mesmo corte e a mesma otimização.
        create("prova") {
            initWith(getByName("release"))
            applicationIdSuffix = ".prova"
            signingConfig = signingConfigs.getByName("debug")
            ndk { abiFilters.clear(); abiFilters += "x86_64" }
            matchingFallbacks += "release"
        }
    }
    sourceSets.getByName("prova").jniLibs.directories.add("src/debug/jniLibs")
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { compose = true }
    // O dicionário é lido direto de dentro do app, por isso vai sem recompressão.
    androidResources { noCompress += "bin-direto" }
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all {
                it.maxHeapSize = "2g"
                // Cada processo carrega o tradutor inteiro; mais que isto não cabe na memória.
                it.maxParallelForks = (Runtime.getRuntime().availableProcessors() - 1).coerceIn(1, 3)
                it.systemProperty("robolectric.graphicsMode", "NATIVE")
                it.systemProperty("pasta.do.app", projectDir.absolutePath)
                if (project.hasProperty("imagens")) it.systemProperty("imagens", "sim")
            }
        }
    }
    lint { abortOnError = true; checkReleaseBuilds = false }
}

dependencies {
    val compose = platform("androidx.compose:compose-bom:2026.12.00")
    implementation(compose)
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.activity:activity-compose:1.13.1")
    implementation("androidx.core:core-ktx:1.20.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.1")
    implementation("androidx.savedstate:savedstate-ktx:1.5.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.13.0")
    implementation("com.google.mlkit:text-recognition:16.0.1")

    testImplementation(compose)
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.11.0")
    testImplementation("org.robolectric:robolectric:4.18.1")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
