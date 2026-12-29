plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.compose.compiler)
}

val financeVersionCode = rootProject.extra["financeVersionCode"] as Int
val financeVersionName = rootProject.extra["financeVersionName"] as String
val financePreReleaseSuffix = rootProject.extra["financePreReleaseSuffix"] as String
val financeBuildId = rootProject.extra["financeBuildId"] as String

android {
    namespace = "com.hectorzaga.financeapp"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.hectorzaga.financeapp"
        minSdk = 26
        targetSdk = 35
        versionCode = financeVersionCode
        versionName = financeVersionName

        buildConfigField("String", "BUILD_ID", "\"$financeBuildId\"")
        buildConfigField("String", "BASE_VERSION_NAME", "\"$financeVersionName\"")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    splits {
        abi {
            isEnable = true
            reset()
            include("arm64-v8a", "armeabi-v7a", "x86_64")
            isUniversalApk = true
        }
    }

    val hasReleaseSigning = rootProject.extra["financeHasReleaseSigning"] as Boolean
    val isCiProduction = System.getenv("CI") == "true" && financePreReleaseSuffix.isEmpty()
    if (hasReleaseSigning) {
        signingConfigs {
            create("release") {
                storeFile = rootProject.file(rootProject.extra["financeKeystoreFile"] as String)
                storePassword = rootProject.extra["financeKeystorePassword"] as String
                keyAlias = rootProject.extra["financeKeyAlias"] as String
                keyPassword = rootProject.extra["financeKeyPassword"] as String
                enableV1Signing = true
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }

    buildTypes {
        release {
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            } else if (!isCiProduction) {
                // Local/dev release builds sin keystore oficial usan debug.keystore para poder instalarlos
                signingConfig = signingConfigs.getByName("debug")
            }
            if (financePreReleaseSuffix.isNotEmpty()) versionNameSuffix = "-$financePreReleaseSuffix"
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = if (financePreReleaseSuffix.isNotEmpty()) {
                "-$financePreReleaseSuffix+$financeBuildId"
            } else {
                "+$financeBuildId"
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

// Configuración de versión única y nombre de APK (FinanceApp-<version>[-<abi>]) para cada split ABI
val abiCodes = mapOf("armeabi-v7a" to 1, "arm64-v8a" to 2, "x86_64" to 3)
@Suppress("UNCHECKED_CAST")
val formatFinanceApkFileName = rootProject.extra["formatFinanceApkFileName"] as (String, String, String?, String) -> String
android.applicationVariants.all {
    val variantBuildType = buildType.name
    outputs.map { it as com.android.build.gradle.internal.api.ApkVariantOutputImpl }.forEach { output ->
        val abi = output.getFilter(com.android.build.OutputFile.ABI)
        val abiMultiplier = abiCodes[abi] ?: 0
        output.versionCodeOverride = (android.defaultConfig.versionCode ?: 1) * 10 + abiMultiplier
        output.outputFileName = formatFinanceApkFileName("FinanceApp", financeVersionName, abi, variantBuildType)
    }
}

dependencies {
    implementation(project(":core-domain"))
    implementation(project(":core-ui"))
    implementation(project(":core-data"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.fragment.ktx)
    implementation(libs.androidx.work.runtime.ktx)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.play.services.code.scanner)
    implementation(libs.mlkit.text.recognition)
    implementation(libs.zxing.core)

    debugImplementation(libs.androidx.compose.ui.tooling)
}
