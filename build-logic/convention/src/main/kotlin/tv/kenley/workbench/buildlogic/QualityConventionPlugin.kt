package tv.kenley.workbench.buildlogic

import com.ncorti.ktfmt.gradle.KtfmtExtension
import io.gitlab.arturbosch.detekt.extensions.DetektExtension
import kotlinx.kover.gradle.plugin.dsl.KoverProjectExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

private const val MIN_LINE_COVERAGE = 90

/**
 * The quality gates every module gets (Workbench LLD 4): ktfmt in Google style, detekt with no
 * baseline, and at least 90% line coverage of hand-written code per module.
 */
class QualityConventionPlugin : Plugin<Project> {
  override fun apply(target: Project) {
    with(target) {
      pluginManager.apply("com.ncorti.ktfmt.gradle")
      pluginManager.apply("io.gitlab.arturbosch.detekt")
      pluginManager.apply("org.jetbrains.kotlinx.kover")

      // Google Kotlin style (https://developer.android.com/kotlin/style-guide).
      extensions.configure<KtfmtExtension> { googleStyle() }

      // detekt's default rules plus config/detekt/detekt.yml. Any issue fails the build.
      extensions.configure<DetektExtension> {
        buildUponDefaultConfig = true
        config.setFrom(rootProject.file("config/detekt/detekt.yml"))
      }

      // Every exclusion is listed here with its reason.
      extensions.configure<KoverProjectExtension> {
        reports {
          filters {
            excludes {
              // Compose @Preview functions only render in the IDE.
              annotatedBy("androidx.compose.ui.tooling.preview.Preview")
              // Generated code: Dagger and Hilt, the Compose compiler and kotlinx.serialization.
              annotatedBy("dagger.internal.DaggerGenerated")
              classes(
                "*Hilt_*",
                "*_HiltModules*",
                "*.HiltWrapper_*",
                "*_HiltComponents*",
                "*_ComponentTreeDeps",
                "*_GeneratedInjector",
                "*_Factory",
                "*_Factory\$*",
                "*_MembersInjector",
                "*_Provide*Factory",
                "dagger.hilt.internal.*",
                "hilt_aggregated_deps.*",
                "*.ComposableSingletons*",
                "*\$\$serializer",
              )
              // Room's generated database and DAO implementations.
              classes("*_Impl", "*_Impl\$*")
              // Needs a browser, the network or the Android Keystore, none of which Robolectric
              // has. AuthManager, which acts on their results, is tested with fakes.
              classes(
                "tv.kenley.workbench.core.auth.AppAuthOidcClient*",
                "tv.kenley.workbench.core.auth.KeystoreAeadKt",
              )
              // Android's DNS-SD needs a real network. Its logic (boardHostname, BoardTable) is
              // tested on its own.
              classes("tv.kenley.workbench.core.local.NsdBoardDiscovery*")
              // Listens to the system's DisplayManager, which Robolectric can't attach a secure
              // second screen to. secondScreen(), which picks the screen, is tested.
              classes("tv.kenley.workbench.feature.glance.AndroidDisplays*")
              // Sends through the Pebble app, which Robolectric doesn't have. WatchBridge, which
              // decides what to send, is tested with a fake WatchSender.
              classes("tv.kenley.workbench.pebble.PebbleKitSender*")
              // mDL spike: needs BLE, a camera, Play Services or app assets, none of which
              // Robolectric has. The ViewModel and screen are tested with a fake MdlReader.
              classes(
                "tv.kenley.workbench.core.mdoc.MultipazMdlReader*",
                "tv.kenley.workbench.core.mdoc.TrustRoots*",
                "tv.kenley.workbench.feature.toolmdlverify.MdlVerifyRouteKt*",
                "tv.kenley.workbench.feature.toolmdlverify.QrScannerKt*",
              )
            }
          }
          variant("debug") { verify { rule { minBound(MIN_LINE_COVERAGE) } } }
        }
      }
    }
  }
}
