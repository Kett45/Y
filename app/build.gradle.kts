import com.google.gms.googleservices.GoogleServicesPlugin.MissingGoogleServicesStrategy
import java.security.MessageDigest
import java.time.Duration
import java.time.Instant
import java.time.temporal.ChronoUnit

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.google.devtools.ksp)
  alias(libs.plugins.secrets)
  alias(libs.plugins.google.services)
}

android {
  namespace = "com.example"
  compileSdk { version = release(36) { minorApiLevel = 1 } }

  defaultConfig {
    applicationId = "com.aistudio.kamlite.rtyxqp"
    minSdk = 24
    targetSdk = 36
    val propVersionCode = (project.findProperty("APP_VERSION_CODE") as? String)?.toIntOrNull() ?: 18
    val propVersionName = (project.findProperty("APP_VERSION_NAME") as? String)?.takeIf { it.isNotBlank() } ?: "1.18"
    val propGithubRepo = (project.findProperty("GITHUB_REPO") as? String)?.takeIf { it.isNotBlank() } ?: "Kett45/Y"
    val propEnableStrictMode = (project.findProperty("ENABLE_STRICT_MODE") as? String)?.toBoolean() ?: false
    versionCode = propVersionCode
    versionName = propVersionName
    buildConfigField("String", "GITHUB_REPO", "\"$propGithubRepo\"")
    buildConfigField("boolean", "ENABLE_STRICT_MODE_BY_DEFAULT", "$propEnableStrictMode")

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
  }

  // Do not remove or modify these signingConfigs. They are necessary for building, installing,
  // and updating Android apps in AI Studio.
  signingConfigs {
    create("release") {
      val keystorePath = System.getenv("KEYSTORE_PATH") ?: "${rootDir}/my-upload-key.jks"
      storeFile = file(keystorePath)
      storePassword = System.getenv("STORE_PASSWORD")
      keyAlias = "upload"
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
      isMinifyEnabled = true
      isShrinkResources = true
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
    create("optimized") {
      initWith(getByName("release"))
      isDebuggable = false
      isMinifyEnabled = true
      isShrinkResources = true
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      signingConfig = signingConfigs.getByName("debugConfig")
      matchingFallbacks += listOf("release")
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
  packaging {
    dex {
      useLegacyPackaging = false
    }
  }
}

tasks.withType<Test> {
  failFast = true
  timeout.set(Duration.ofMinutes(2))
  testLogging {
    events("passed", "failed", "skipped")
  }
}

val hasReleaseKeystore = file(System.getenv("KEYSTORE_PATH") ?: "${rootDir}/my-upload-key.jks").exists()
tasks.register("syncReleaseApk") {
  dependsOn(if (hasReleaseKeystore) "assembleRelease" else "assembleDebug")
  outputs.upToDateWhen { false }

  val verCode = (project.findProperty("APP_VERSION_CODE") as? String)?.toIntOrNull() ?: 18
  val verName = (project.findProperty("APP_VERSION_NAME") as? String)?.takeIf { it.isNotBlank() } ?: "1.18"
  val repoSlug = (project.findProperty("GITHUB_REPO") as? String)?.takeIf { it.isNotBlank() } ?: "Kett45/Y"
  val releasesDir = rootProject.layout.projectDirectory.dir("releases").asFile
  val readmeFile = rootProject.layout.projectDirectory.file("README.md").asFile
  val builtApkProvider = layout.buildDirectory.file(
    if (hasReleaseKeystore) "outputs/apk/release/app-release.apk"
    else "outputs/apk/debug/app-debug.apk"
  )
  val fallbackBuiltApk = rootProject.layout.projectDirectory.file(".build-outputs/app-debug.apk").asFile

  doLast {
    val minDeltaBase = (verCode - 3).coerceAtLeast(1)
    val singleAutoUrl = "https://github.com/$repoSlug/raw/main/releases/kAM-Lite.apk"
    val deltaUrl = "https://raw.githubusercontent.com/$repoSlug/main/releases/delta-sync.json"

    releasesDir.mkdirs()
    val apkFile = File(releasesDir, "kAM-Lite.apk")
    val perfApkFile = File(releasesDir, "kAM-Lite-perf.apk")

    // Always delete stale APKs (e.g., the old 10.36 MB v1.17 binary) before writing the fresh build
    if (perfApkFile.exists()) {
      runCatching { perfApkFile.delete() }
    }
    if (apkFile.exists()) {
      runCatching { apkFile.delete() }
    }

    val sourceApk = builtApkProvider.get().asFile.takeIf { it.exists() && it.length() > 100_000L }
      ?: fallbackBuiltApk.takeIf { it.exists() && it.length() > 100_000L }
      ?: error("Built APK not found for syncReleaseApk")

    sourceApk.copyTo(apkFile, overwrite = true)

    val apkSha256 = if (apkFile.exists()) {
      val digest = MessageDigest.getInstance("SHA-256")
      apkFile.inputStream().use { input ->
        val buffer = ByteArray(32 * 1024)
        var read: Int
        while (input.read(buffer).also { read = it } != -1) {
          digest.update(buffer, 0, read)
        }
      }
      digest.digest().joinToString("") { b -> "%02x".format(b) }
    } else {
      ""
    }
    val shortCommit = if (apkSha256.length >= 12) apkSha256.take(12) else "latest"
    val nowIsoUtc = Instant.now().truncatedTo(ChronoUnit.SECONDS).toString()

    File(releasesDir, "version.json").writeText(
      """
      {
        "versionCode": $verCode,
        "versionName": "$verName",
        "minDeltaBaseVersionCode": $minDeltaBase,
        "maxDeltaGap": 3,
        "requiresFullInstall": true,
        "commitSha": "$shortCommit",
        "apkSha256": "$apkSha256",
        "updatedAt": "$nowIsoUtc",
        "apkDirectUrl": "$singleAutoUrl",
        "deltaSyncUrl": "$deltaUrl",
        "releaseNotesArabic": "الإصدار $verName (نجم الكارت v$verName): إعادة هيكلة الإعدادات في صفحات فرعية، دمج إعدادات المجموعة والدعوة عبر Gmail، تحريك البلوكات مع إعادة الترقيم التلقائي، قفل نقل الطلاب، وسجل الأحداث مع التراجع للأمين."
      }
      """.trimIndent() + "\n"
    )

    File(releasesDir, "delta-sync.json").writeText(
      """
      {
        "targetVersionCode": $verCode,
        "targetVersionName": "$verName",
        "minCompatibleBaseVersion": $minDeltaBase,
        "commitSha": "$shortCommit",
        "apkSha256": "$apkSha256",
        "updatedAt": "$nowIsoUtc",
        "deltaSummaryArabic": "تمت مزامنة أحدث نسخة من تطبيق نجم الكارت v$verName ($shortCommit)",
        "latestApkDirectUrl": "$singleAutoUrl",
        "changedModules": [
          "settings_restructure_and_subscreens",
          "merged_group_settings_and_gmail_invite",
          "servant_block_reorder_and_global_renumbering",
          "lock_student_transfer_policy",
          "admin_audit_log_and_one_tap_undo",
          "smart_swipe_star_selector_and_spotlight",
          "smart_swipe_expanded_student_photo",
          "single_consolidated_attendance_chat_report_with_footer",
          "home_double_tap_and_pull_to_refresh_cloud_sync",
          "student_attendance_indicator_lamp",
          "reports_multi_filters_and_period_summary",
          "custom_elder_card_settings_and_analytics"
        ],
        "dynamicConfig": {
          "maxStudentsPerGroup": 150,
          "defaultLeaderboardMultiMonthEnabled": true,
          "enableGalleryPhotoDownload": true,
          "announcementBanner": ""
        }
      }
      """.trimIndent() + "\n"
    )

    if (readmeFile.exists()) {
      var readme = readmeFile.readText()
      readme = readme.replace(Regex("""https://github\.com/[^ )\]]+/raw/[^ )\]]+/releases/kAM-Lite\.apk(\?v=[^ )\]]+)?"""), singleAutoUrl)
      readmeFile.writeText(readme)
    }
  }
}

tasks.matching { it.name == "assembleDebug" || it.name == "assembleRelease" || it.name == "assembleOptimized" }.configureEach {
  finalizedBy("syncReleaseApk")
}

// Configure the Secrets Gradle Plugin to use .env and .env.example files
// to match the convention used in Web projects.
secrets {
  propertiesFileName = ".env"
  defaultPropertiesFileName = ".env.example"
  ignoreList.add("FIREBASE_APPCHECK_DEBUG_TOKEN")
}

googleServices { missingGoogleServicesStrategy = MissingGoogleServicesStrategy.WARN }

// Some unused dependencies are commented out below instead of being removed.
// This makes it easy to add them back in the future if needed.
dependencies {
  implementation(platform(libs.androidx.compose.bom))
  implementation(platform(libs.firebase.bom))
  // implementation(libs.accompanist.permissions)
  implementation(libs.androidx.activity.compose)
  // implementation(libs.androidx.camera.camera2)
  // implementation(libs.androidx.camera.core)
  // implementation(libs.androidx.camera.lifecycle)
  // implementation(libs.androidx.camera.view)
  implementation(libs.androidx.compose.material.icons.core)
  // implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.profileinstaller)
  // implementation(libs.androidx.datastore.preferences)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  // implementation(libs.androidx.navigation.compose)
  // implementation(libs.androidx.room.ktx)
  // implementation(libs.androidx.room.runtime)
  // implementation(libs.coil.compose)
  // implementation(libs.converter.moshi)
  // implementation(libs.firebase.ai)
  // Uncomment to use Firestore:
  implementation(libs.firebase.firestore)

  // Uncomment ALL FOUR of the following dependencies together to use Firebase Auth and Google
  // Sign-In via Credential Manager:
  implementation(libs.firebase.auth)
  implementation(libs.androidx.credentials)
  implementation(libs.androidx.credentials.play.services)
  implementation(libs.googleid)
  implementation(libs.play.services.auth)
  // implementation(libs.firebase.appcheck.recaptcha)
  // implementation(libs.firebase.appcheck.debug)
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
  // androidTestImplementation(platform(libs.androidx.compose.bom))
  // androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  // androidTestImplementation(libs.androidx.espresso.core)
  // androidTestImplementation(libs.androidx.junit)
  // androidTestImplementation(libs.androidx.runner)
  // debugImplementation(libs.androidx.compose.ui.test.manifest)
  // debugImplementation(libs.androidx.compose.ui.tooling)
  // "ksp"(libs.androidx.room.compiler)
  // "ksp"(libs.moshi.kotlin.codegen)
}
