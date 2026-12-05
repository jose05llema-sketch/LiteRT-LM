buildscript {
  repositories {
    maven { url = uri("https://storage.googleapis.com/r8-releases/raw") }
    google()
    mavenCentral()
  }
  dependencies { classpath("com.android.tools:r8:9.1.29") }
}
plugins {
  id("com.android.application") version "8.7.3" apply false
  id("org.jetbrains.kotlin.android") version "2.4.21" apply false
}
