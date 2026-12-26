import com.google.gms.googleservices.GoogleServicesPlugin.MissingGoogleServicesStrategy

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.google.devtools.ksp)
  alias(libs.plugins.secrets)
  alias(libs.plugins.google.services)
}

android {
  namespace = "com.example"
  compileSdk { version = release(37) { minorApiLevel = 0 } }

  defaultConfig {
    applicationId = "com.aistudio.rdfinance.krmdvp"
    minSdk = 24
    targetSdk = 37
    versionCode = 1
    versionName = "1.0.0"

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
  }

  // Do not remove or modify these signingConfigs. They are necessary for building, installing,
  // and updating Android apps in AI Studio.
  signingConfigs {
    create("release") {
      val keystorePath = System.getenv("KEYSTORE_PATH") ?: "${rootDir}/my-upload-key.jks"
      storeFile = file(keystorePath)
      storePassword = System.getenv("STORE_PASSWORD")
      keyAlias = System.getenv("KEY_ALIAS") ?: "upload"
      keyPassword = System.getenv("KEY_PASSWORD")
    }
    create("debugConfig") {
      storeFile = file("${rootDir}/debug.keystore")
      storePassword = "android"
      keyAlias = "androiddebugkey"
      keyPassword = "android"
    }
  }

  buildTypes {
    release {
      isCrunchPngs = false
      isMinifyEnabled = false
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("release")
    }
    debug {
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("debugConfig")
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
  buildFeatures {
    compose = true
    buildConfig = true
  }
  testOptions { unitTests { isIncludeAndroidResources = true } }
  dependenciesInfo {
    includeInApk = false
    includeInBundle = true
  }
}

// Configure the Secrets Gradle Plugin to use .env and .env.example files
// to match the convention used in Web projects.
secrets {
  propertiesFileName = ".env"
  defaultPropertiesFileName = ".env.example"
  ignoreList.add("FIREBASE_APPCHECK_DEBUG_TOKEN")
}

googleServices { missingGoogleServicesStrategy = MissingGoogleServicesStrategy.ERROR }

// Core local-first SQLCipher Room storage plus optional Firebase AI Logic (Gemini + App Check).
// Firestore, Auth, Camera, and Location dependencies remain commented out to keep the APK lean.
dependencies {
  implementation(platform(libs.androidx.compose.bom))
  implementation(platform(libs.firebase.bom))
  // implementation(libs.accompanist.permissions)
  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.biometric)
  implementation(libs.androidx.fragment)
  implementation(libs.androidx.camera.camera2)
  implementation(libs.androidx.camera.core)
  implementation(libs.androidx.camera.lifecycle)
  implementation(libs.androidx.camera.view)
  implementation(libs.androidx.compose.material.icons.core)
  implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.datastore.preferences)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  // implementation(libs.androidx.navigation.compose)
  implementation(libs.androidx.room.ktx)
  implementation(libs.androidx.room.runtime)
  implementation(libs.androidx.sqlite)
  implementation(libs.sqlcipher.android)
  // implementation(libs.coil.compose)
  // implementation(libs.converter.moshi)
  implementation(libs.firebase.ai)
  // implementation(libs.firebase.firestore)
  // implementation(libs.firebase.auth)
  // implementation(libs.androidx.credentials)
  // implementation(libs.androidx.credentials.play.services)
  // implementation(libs.googleid)
  implementation(libs.firebase.appcheck.recaptcha)
  implementation(libs.firebase.appcheck.debug)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)
  // implementation(libs.logging.interceptor)
  // implementation(libs.moshi.kotlin)
  // implementation(libs.okhttp)
  // implementation(libs.play.services.location)
  // implementation(libs.retrofit)
  testImplementation(libs.androidx.compose.ui.test.junit4)
  testImplementation(libs.androidx.core)
  testImplementation(libs.androidx.junit)
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.robolectric)
  androidTestImplementation(platform(libs.androidx.compose.bom))
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  androidTestImplementation(libs.androidx.espresso.core)
  androidTestImplementation(libs.androidx.junit)
  androidTestImplementation(libs.androidx.runner)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
  debugImplementation(libs.androidx.compose.ui.tooling)
  "ksp"(libs.androidx.room.compiler)
  // "ksp"(libs.moshi.kotlin.codegen)
}

val verifyReleaseFirebaseConfig = tasks.register("verifyReleaseFirebaseConfig") {
  group = "verification"
  description = "Validates google-services.json, generated Firebase resources, reCAPTCHA key, merged release manifest, and absence of production diagnostic screens."
  dependsOn("processReleaseGoogleServices", "packageReleaseResources", "processReleaseMainManifest")

  val projectRoot = rootDir
  val appModuleDir = projectDir
  val buildDirFile = layout.buildDirectory.asFile.get()

  doLast {
    val expectedPackage = "com.aistudio.rdfinance.krmdvp"
    val expectedProjectId = "gen-lang-client-0567044374"
    val expectedAppId = "1:865284741982:android:366208f7fdb5073e3e4dcf"
    val expectedSenderId = "865284741982"
    val expectedRecaptchaKey = "6LdEKlEuAAAAACZ_Zo7wsmeFb4bHKILOAzeUyk9h"

    val gsFile = appModuleDir.resolve("google-services.json")
    if (!gsFile.isFile) {
      throw GradleException("Firebase validation failed: app/google-services.json is missing.")
    }
    val gsText = gsFile.readText()
    listOf(
      "project_id" to expectedProjectId,
      "project_number" to expectedSenderId,
      "package_name" to expectedPackage,
      "mobilesdk_app_id" to expectedAppId
    ).forEach { (field, expected) ->
      if (!gsText.contains("\"$expected\"")) {
        throw GradleException("Firebase validation failed: app/google-services.json missing expected $field value.")
      }
    }

    val generatedGsXml = buildDirFile.resolve("generated/res/processReleaseGoogleServices/values/values.xml")
    if (!generatedGsXml.isFile) {
      throw GradleException("Firebase validation failed: generated processReleaseGoogleServices values.xml is missing.")
    }
    val generatedText = generatedGsXml.readText()
    if (!generatedText.contains("<string name=\"google_app_id\" translatable=\"false\">$expectedAppId</string>")) {
      throw GradleException("Firebase validation failed: generated google_app_id does not match expected app ID.")
    }
    if (!generatedText.contains("<string name=\"project_id\" translatable=\"false\">$expectedProjectId</string>")) {
      throw GradleException("Firebase validation failed: generated project_id does not match expected project ID.")
    }
    if (!generatedText.contains("<string name=\"gcm_defaultSenderId\" translatable=\"false\">$expectedSenderId</string>")) {
      throw GradleException("Firebase validation failed: generated gcm_defaultSenderId does not match expected sender ID.")
    }
    if (!Regex("<string name=\"google_api_key\"[^>]*>[^<]+</string>").containsMatchIn(generatedText)) {
      throw GradleException("Firebase validation failed: generated google_api_key is missing or empty.")
    }

    val packagedResXml = buildDirFile.resolve("intermediates/packaged_res/release/packageReleaseResources/values/values.xml")
    if (!packagedResXml.isFile) {
      throw GradleException("Firebase validation failed: packaged release values.xml is missing.")
    }
    val packagedText = packagedResXml.readText()
    if (!packagedText.contains("<string name=\"recaptcha_site_key\" translatable=\"false\">$expectedRecaptchaKey</string>")) {
      throw GradleException("Firebase validation failed: release recaptcha_site_key resource is missing or mismatched.")
    }
    if (!packagedText.contains("<string name=\"google_app_id\" translatable=\"false\">$expectedAppId</string>")) {
      throw GradleException("Firebase validation failed: packaged release google_app_id is missing or mismatched.")
    }

    val mergedManifest = buildDirFile.resolve("intermediates/merged_manifest/release/processReleaseMainManifest/AndroidManifest.xml")
    if (!mergedManifest.isFile) {
      throw GradleException("Firebase validation failed: merged release AndroidManifest.xml is missing.")
    }
    val manifestText = mergedManifest.readText()
    if (!manifestText.contains("android:name=\"com.example.RdFinanceApplication\"")) {
      throw GradleException("Firebase validation failed: RdFinanceApplication is not registered in merged release manifest.")
    }
    if (!manifestText.contains("com.google.firebase.provider.FirebaseInitProvider")) {
      throw GradleException("Firebase validation failed: FirebaseInitProvider is missing from merged release manifest.")
    }
    if (!manifestText.contains("$expectedPackage.firebaseinitprovider")) {
      throw GradleException("Firebase validation failed: FirebaseInitProvider authority mismatch in merged release manifest.")
    }
    if (manifestText.contains("android:debuggable=\"true\"")) {
      throw GradleException("Security validation failed: release manifest must not be debuggable.")
    }

    val mainSrcDir = appModuleDir.resolve("src/main")
    val forbiddenFiles = listOf(
      mainSrcDir.resolve("java/com/example/feature/settings/AiDiagnosticsScreen.kt"),
      mainSrcDir.resolve("java/com/example/core/ai/RdAiDiagnosticsRunner.kt")
    )
    forbiddenFiles.forEach { file ->
      if (file.exists()) {
        throw GradleException("Security validation failed: production diagnostic file still present: ${file.relativeTo(projectRoot)}")
      }
    }
    val forbiddenUiStrings = listOf("Diagnostik Koneksi AI", "Uji Koneksi AI", "Salin Laporan Diagnostik")
    mainSrcDir.walkTopDown()
      .filter { it.isFile && (it.extension == "kt" || it.extension == "xml") }
      .forEach { src ->
        val body = src.readText()
        forbiddenUiStrings.forEach { needle ->
          if (body.contains(needle)) {
            throw GradleException("Security validation failed: forbidden diagnostic UI string '$needle' found in ${src.relativeTo(projectRoot)}")
          }
        }
      }

    logger.lifecycle("RD Finance release Firebase & security validation passed (no credentials printed).")
  }
}

tasks.configureEach {
  if (name == "assembleRelease") {
    dependsOn(verifyReleaseFirebaseConfig)
  }
}

