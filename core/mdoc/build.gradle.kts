plugins {
  alias(libs.plugins.workbench.android.library)
  alias(libs.plugins.workbench.hilt)
}

// Spike: wraps Multipaz (ISO 18013-5) so features never depend on it directly.
dependencies { implementation(libs.multipaz.android) }
