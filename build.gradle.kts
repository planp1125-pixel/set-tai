plugins {
    id("com.android.application") version "9.4.1" apply false
    // Puts Kotlin Gradle Plugin 2.4.21 on the classpath so AGP's built-in Kotlin can read
    // LiteRT-LM's Kotlin 2.4 metadata.
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.21" apply false
    // Desktop (Ubuntu) app: plain Kotlin/JVM + Swing, sharing ../shared with Android.
    id("org.jetbrains.kotlin.jvm") version "2.4.21" apply false
    // D3: Compose for Desktop (the desktop app window)
    id("org.jetbrains.compose") version "1.12.2" apply false
    // v10.86: Firebase Cloud Messaging (applied conditionally when app/google-services.json is present)
    id("com.google.gms.google-services") version "4.4.2" apply false
}
