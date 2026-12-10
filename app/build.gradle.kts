import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.compose.compiler)
  alias(libs.plugins.kotlin.serialization)
}

android {
  namespace = "org.trecho.app"
  compileSdk = 36

  defaultConfig {
    applicationId = "org.trecho.app"
    minSdk = 29
    targetSdk = 36
    versionCode = 22
    versionName = "0.9.13"
    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
  }

  // Release signing lives OUTSIDE the repo. Point TRECHO_KEYSTORE_PROPS (or the default path)
  // at a properties file with storeFile/storePassword/keyAlias/keyPassword.
  // Losing that key means existing installs can never be updated — keep it backed up.
  val keystoreProps = Properties().apply {
    val path = System.getenv("TRECHO_KEYSTORE_PROPS")
      ?: "${System.getProperty("user.home")}/Documents/secrets/trecho/keystore.properties"
    val f = file(path)
    if (f.exists()) f.inputStream().use { load(it) }
  }

  signingConfigs {
    if (keystoreProps.getProperty("storeFile") != null) {
      create("release") {
        storeFile = file(keystoreProps.getProperty("storeFile"))
        storePassword = keystoreProps.getProperty("storePassword")
        keyAlias = keystoreProps.getProperty("keyAlias")
        keyPassword = keystoreProps.getProperty("keyPassword")
      }
    }
  }

  buildTypes {
    release {
      isMinifyEnabled = true
      isShrinkResources = true
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      signingConfigs.findByName("release")?.let { signingConfig = it }
    }
  }

  // How Trecho notices that a resting app opened. "usage" (UsageStats + overlay) installs from the
  // web without Play Protect's sideload block; "accessibility" reacts instantly but sideloaded
  // installs get blocked. Same applicationId and key, so testers can switch by installing over.
  flavorDimensions += "detector"
  productFlavors {
    create("usage") {
      dimension = "detector"
      isDefault = true
    }
    create("accessibility") {
      dimension = "detector"
    }
  }

  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }

  buildFeatures {
    compose = true
    aidl = false
    buildConfig = true
    shaders = false
  }

  // No Google-encrypted dependency blob in the APK: F-Droid rejects it and it is unreadable to anyone else.
  dependenciesInfo {
    includeInApk = false
    includeInBundle = false
  }

  packaging {
    resources {
      excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
  }

  // Ship only the languages Trecho is actually translated into (libraries bring ~80 more).
  androidResources {
    localeFilters += listOf("en", "es", "ja", "ko", "zh-rCN", "zh-rTW", "hi", "ar", "in", "fil", "pt-rBR", "fr", "de")
  }
}

kotlin {
  compilerOptions {
    jvmTarget.set(JvmTarget.JVM_17)
  }
}

dependencies {
  val composeBom = platform(libs.androidx.compose.bom)
  implementation(composeBom)
  androidTestImplementation(composeBom)

  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.viewmodel.compose)

  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.compose.material3)

  debugImplementation(libs.androidx.compose.ui.tooling)
  debugImplementation(libs.androidx.compose.ui.test.manifest)

  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)

  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  androidTestImplementation(libs.androidx.test.core)
  androidTestImplementation(libs.androidx.test.ext.junit)
  androidTestImplementation(libs.androidx.test.runner)
  androidTestImplementation(libs.androidx.test.espresso.core)
}
