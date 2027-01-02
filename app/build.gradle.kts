import java.util.Properties

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.compose.compiler)
  alias(libs.plugins.kotlin.serialization)
}

val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply {
  if (keystorePropertiesFile.exists()) {
    keystorePropertiesFile.inputStream().use { load(it) }
  }
}

fun signingProp(propName: String, envName: String): String? =
  keystoreProperties.getProperty(propName)?.takeIf { it.isNotBlank() }
    ?: System.getenv(envName)?.takeIf { it.isNotBlank() }

android {
  namespace = "com.phoneconnect.batterymonitor"
  compileSdk = 36
  defaultConfig {
    applicationId = "com.batterypanda.app"
    minSdk = 26
    targetSdk = 36
    versionCode = (project.findProperty("VERSION_CODE") as String?)?.toInt() ?: 1
    versionName = (project.findProperty("VERSION_NAME") as String?) ?: "1.0.0"
  }

  signingConfigs {
    create("release") {
      val storeFilePath = signingProp("storeFile", "KEYSTORE_FILE")
      if (storeFilePath != null) {
        storeFile = rootProject.file(storeFilePath)
        storePassword = signingProp("storePassword", "KEYSTORE_PASSWORD")
        keyAlias = signingProp("keyAlias", "KEY_ALIAS")
        keyPassword = signingProp("keyPassword", "KEY_PASSWORD")
      }
    }
  }

  buildTypes {
    debug {
      buildConfigField("boolean", "DEV_DIAGNOSTICS", "false")
    }
    release {
      isMinifyEnabled = true
      isShrinkResources = true
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      buildConfigField("boolean", "DEV_DIAGNOSTICS", "false")
      val releaseSigning = signingConfigs.getByName("release")
      if (releaseSigning.storeFile != null) {
        signingConfig = releaseSigning
      }
    }
    create("debugD") {
      initWith(getByName("debug"))
      applicationIdSuffix = ".dev"
      versionNameSuffix = "-D"
      buildConfigField("boolean", "DEV_DIAGNOSTICS", "true")
      matchingFallbacks += listOf("debug")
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

  packaging {
    resources {
      excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
  }
}

kotlin {
  jvmToolchain(17)
}

dependencies {
  val composeBom = platform(libs.androidx.compose.bom)
  implementation(composeBom)
  androidTestImplementation(composeBom)

  // Core Android dependencies
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.activity.compose)

  // Arch Components
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.viewmodel.compose)

  // Compose
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.material.icons.extended)
  // Tooling
  debugImplementation(libs.androidx.compose.ui.tooling)
  // Instrumented tests
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  debugImplementation(libs.androidx.compose.ui.test.manifest)

  // Local tests: jUnit, coroutines, Android runner
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)

  // Instrumented tests: jUnit rules and runners
  androidTestImplementation(libs.androidx.test.core)
  androidTestImplementation(libs.androidx.test.ext.junit)
  androidTestImplementation(libs.androidx.test.runner)
  androidTestImplementation(libs.androidx.test.espresso.core)

  // Navigation
  implementation(libs.androidx.navigation3.ui)
  implementation(libs.androidx.navigation3.runtime)
  implementation(libs.androidx.lifecycle.viewmodel.navigation3)
}
