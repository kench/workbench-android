plugins {
  alias(libs.plugins.workbench.android.library)
  alias(libs.plugins.workbench.hilt)
}

dependencies { api(libs.androidx.datastore.preferences) }
