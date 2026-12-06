plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
  namespace = "com.mi.litertdemo"
  compileSdk = 35
  defaultConfig {
    applicationId = "com.mi.litertdemo"
    minSdk = 24
    targetSdk = 35
    versionCode = 1
    versionName = "0.1"
    ndk { abiFilters += "arm64-v8a" }
  }
  compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
  buildTypes {
    debug {
      applicationIdSuffix = ".fork"
      isDebuggable = true
    }
    release {
      isMinifyEnabled = false
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
    }
  }
}
kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }
dependencies {
  // LiteRT from Google Maven (required runtime deps; fork provides litertlm-native via local JARs)
  implementation("com.google.ai.edge.litert:litert:2.4.0")
  implementation("com.google.ai.edge.litert:litert-gpu:2.4.0")
  // Fork's native JARs: Kotlin API + native JNI bindings (built in prior job, copied to app/libs)
  implementation(fileTree(mapOf("dir" to "libs", "include" to listOf("*.jar"))))
  // Dependencies required by the fork's JAR (liblitertlm-android.jar):
  // - kotlin-reflect 2.4.21: Tool.kt uses kotlin.reflect.full.functions (KClass, KFunction, KParameter, KType)
  // - gson 2.14.0: Config.kt and Tool.kt use com.google.gson.*
  implementation("org.jetbrains.kotlin:kotlin-reflect:2.4.21")
  implementation("com.google.code.gson:gson:2.14.0")
  implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")
}
