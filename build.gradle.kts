// AGP 9 compiles Kotlin itself, so there is no kotlin-android plugin here.
// The classpath entry keeps its Kotlin version equal to the Compose compiler plugin's.
buildscript {
    dependencies {
        classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:2.5.0")
    }
}

plugins {
    id("com.android.application") version "9.5.3" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.5.0" apply false
    id("com.google.devtools.ksp") version "2.3.16" apply false
    id("androidx.room") version "2.8.5" apply false
}
