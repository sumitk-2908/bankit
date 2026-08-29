import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

val keystorePropertiesFile =
    rootProject.file("keystore.properties").takeIf { it.exists() }
        ?: project.file("keystore.properties").takeIf { it.exists() }
val keystoreProperties =
    Properties().apply {
        if (keystorePropertiesFile != null && keystorePropertiesFile.exists()) {
            load(keystorePropertiesFile.inputStream())
        }
    }

val releaseKeystorePath =
    System.getenv("BANKIT_RELEASE_KEYSTORE_PATH")
        ?: project.findProperty("BANKIT_RELEASE_KEYSTORE_PATH")?.toString()
        ?: keystoreProperties.getProperty("storeFile")

val releaseKeystorePassword =
    System.getenv("BANKIT_RELEASE_KEYSTORE_PASSWORD")
        ?: project.findProperty("BANKIT_RELEASE_KEYSTORE_PASSWORD")?.toString()
        ?: keystoreProperties.getProperty("storePassword")

val releaseKeyAlias =
    System.getenv("BANKIT_RELEASE_KEY_ALIAS")
        ?: project.findProperty("BANKIT_RELEASE_KEY_ALIAS")?.toString()
        ?: keystoreProperties.getProperty("keyAlias")

val releaseKeyPassword =
    System.getenv("BANKIT_RELEASE_KEY_PASSWORD")
        ?: project.findProperty("BANKIT_RELEASE_KEY_PASSWORD")?.toString()
        ?: keystoreProperties.getProperty("keyPassword")

android {
    namespace = "in.bankit.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "in.bankit.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0-alpha01"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables.useSupportLibrary = true
    }

    signingConfigs {
        if (!releaseKeystorePath.isNullOrBlank() && file(releaseKeystorePath).exists()) {
            create("release") {
                storeFile = file(releaseKeystorePath)
                storePassword = releaseKeystorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
                enableV1Signing = true
                enableV2Signing = true
                enableV3Signing = true
                enableV4Signing = true
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            signingConfigs.findByName("release")?.let {
                signingConfig = it
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions.jvmTarget = "17"

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging.resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"

    lint {
        abortOnError = true
        checkReleaseBuilds = true
        warningsAsErrors = true
        disable +=
            setOf(
                "AndroidGradlePluginVersion",
                "GradleDependency",
                "ObsoleteSdkInt",
                "OldTargetApi",
            )
    }
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:money"))
    implementation(project(":core:crypto"))
    implementation(project(":core:database"))
    implementation(project(":core:designsystem"))
    implementation(project(":domain:vault"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime)
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.biometric)
    implementation(libs.kotlinx.coroutines.android)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui.tooling.preview)

    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
}

abstract class PrintVersionTask : DefaultTask() {
    @get:Input
    abstract val appVersion: Property<String>

    @TaskAction
    fun printVersion() {
        print(appVersion.get())
    }
}

tasks.register<PrintVersionTask>("printVersion") {
    appVersion.set(android.defaultConfig.versionName ?: "0.1.0-alpha01")
}
