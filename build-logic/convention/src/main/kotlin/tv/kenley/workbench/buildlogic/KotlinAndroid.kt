package tv.kenley.workbench.buildlogic

import com.android.build.api.dsl.CommonExtension
import org.gradle.api.JavaVersion
import org.gradle.api.Project
import org.gradle.api.tasks.testing.Test
import org.gradle.jvm.toolchain.JavaLanguageVersion
import org.gradle.jvm.toolchain.JavaToolchainService
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.dsl.KotlinAndroidProjectExtension

internal const val COMPILE_SDK = 37

// Compose 1.13 (BOM 2026.11) and later need API level 37.1 to compile against.
internal const val COMPILE_SDK_MINOR = 1
internal const val TARGET_SDK = 37
internal const val MIN_SDK = 31
private const val BYTECODE_JAVA = 17

// Robolectric needs Java 21 to run Android SDK 35 and later.
private const val TEST_JAVA = 21

/** Settings shared by the app and every Android library (Workbench LLD 1, section 2.3). */
internal fun Project.configureKotlinAndroid(android: CommonExtension) {
  android.apply {
    compileSdk = COMPILE_SDK
    compileSdkMinor = COMPILE_SDK_MINOR
    defaultConfig.minSdk = MIN_SDK
    // AppAuth's redirect activity (from :core:auth) listens on this scheme. Every module that
    // has :core:auth on its classpath merges that activity's manifest, tests included.
    defaultConfig.manifestPlaceholders["appAuthRedirectScheme"] = "tv.kenley.workbench"
    compileOptions.apply {
      sourceCompatibility = JavaVersion.VERSION_17
      targetCompatibility = JavaVersion.VERSION_17
    }
    testOptions.unitTests.isIncludeAndroidResources = true
    lint.apply {
      warningsAsErrors = true
      abortOnError = true
      checkDependencies = true
      // Version updates come from Dependabot. Failing the build whenever a newer release
      // appears would break CI on unrelated changes.
      disable += setOf("GradleDependency", "AndroidGradlePluginVersion", "NewerVersionAvailable")
    }
    packaging.resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
  }

  extensions.configure<KotlinAndroidProjectExtension> {
    jvmToolchain(BYTECODE_JAVA)
    compilerOptions.allWarningsAsErrors.set(true)
  }

  val toolchains = extensions.getByType<JavaToolchainService>()
  tasks.withType<Test>().configureEach {
    javaLauncher.set(
      toolchains.launcherFor { languageVersion.set(JavaLanguageVersion.of(TEST_JAVA)) }
    )
  }

  dependencies {
    add("testImplementation", libs.lib("junit"))
    add("testImplementation", libs.lib("kotlinx-coroutines-test"))
    add("testImplementation", libs.lib("robolectric"))
    add("testImplementation", libs.lib("turbine"))
    add("testImplementation", libs.lib("androidx-test-core"))
    add("testImplementation", libs.lib("androidx-test-ext-junit"))
  }
}
