// All user-facing strings of the app live here, so translation files drop into one place (S5):
// src/main/res/values-<qualifier>/, copied as supplied from the translation task.
plugins { alias(libs.plugins.mecres.android.library) }
dependencies { testImplementation(project(":core:l10n")) }
