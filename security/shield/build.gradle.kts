// No network library here on purpose: a test checks that okhttp/retrofit can't be loaded (section 8).
plugins { alias(libs.plugins.mecres.jvm.library) }
dependencies { api(project(":core:ai")) }
