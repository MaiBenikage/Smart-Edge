import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
}

android {
    namespace = "com.imi.smartedge.sidebar.panel"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.imi.smartedge.sidebar.panel"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        // Release tags pass -PversionName=<tag without the leading v>
        // (release.yml); local and CI builds fall back to "1".
        versionName = providers.gradleProperty("versionName").getOrElse("1")

        // Audit/M: AGP 8.x deprecated `resConfigs("en", "es")` in favour of
        // the underlying DSL property `resourceConfigurations`. Same effect —
        // strip all non en/es resource locales from the APK so we ship the
        // smallest possible resources-only build.
        resourceConfigurations += listOf("en", "es")
    }

    val keystorePropertiesFile = rootProject.file("keystore.properties")
    if (keystorePropertiesFile.exists()) {
        val keystoreProperties = Properties()
        keystorePropertiesFile.inputStream().use { keystoreProperties.load(it) }

        // Fail with a clear message instead of a bare `as String` cast
        // (which throws "null cannot be cast to non-null type String")
        // when the workflow writes an incomplete keystore.properties.
        fun key(name: String): String =
            keystoreProperties.getProperty(name)
                ?: error("keystore.properties is missing $name")

        signingConfigs {
            create("release") {
                keyAlias = key("KEY_ALIAS")
                keyPassword = key("KEY_PASSWORD")
                storeFile = file(key("STORE_FILE"))
                storePassword = key("STORE_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            // Audit fix: getByName("release") threw at configuration time on
            // any machine without keystore.properties, breaking even
            // assembleDebug. findByName returns null when the keystore is
            // absent, so release builds are simply unsigned then instead.
            signingConfig = signingConfigs.findByName("release")
        }
    }

    lint {
        checkReleaseBuilds = true
        abortOnError = true
    }

    testOptions {
        // Robolectric needs the merged resources and manifest on the unit-test
        // classpath. Pure JVM tests are unaffected.
        unitTests {
            isIncludeAndroidResources = true
        }
    }

    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    buildFeatures {
        viewBinding = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }

    kotlinOptions {
        jvmTarget = "1.8"
        // No project-wide deprecation suppression here. The Kotlin compiler
        // bundled with this Gradle wrapper rejected both
        // `-Xsuppress-deprecated-warnings` and
        // `-Xsuppress-deprecated-warnings-time=N` with "not supported by this
        // version of the compiler" — verified empirically against a Kotlin
        // 1.9.24 plugin. The per-call `@Suppress("DEPRECATION")` on
        // AutomationManager.runShizuku is the proven narrow-scope fix instead.
        // Revisit when we bump Kotlin past whichever minor release
        // recognises the flag.
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    // Provides repeatOnLifecycle (used by SecureSettingsDialog): the
    // lifecycle-runtime-ktx artifact is not pulled in by appcompat
    // (which only brings the base lifecycle-runtime), so the
    // LifecycleOwner extension was an unresolved reference until this
    // was declared. Version 2.6.1 matches the lifecycle version
    // appcompat 1.7.0 already resolves to, so nothing is upgraded.
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.material)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.recyclerview)
    implementation(libs.androidx.dynamicanimation)
    implementation(libs.glide)
    implementation("com.github.skydoves:colorpickerview:2.3.0")
    // Shizuku bumped 12.1.0 -> 13.1.0: api gains proper @Nullable annotations
    // on `newProcess(String[], String[], String)`; provider packaging unchanged.
    implementation("dev.rikka.shizuku:api:13.1.0")
    implementation("dev.rikka.shizuku:provider:13.1.0")

    testImplementation(libs.junit)
    // Robolectric runs Android framework code (SharedPreferences, resources,
    // Context) on the JVM, for the preference backup and migration tests.
    // 4.12.2 supports SDK 34 and runs on the JDK 17 that CI uses.
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    // Provide a real org.json on the JVM unit-test classpath to replace the
    // Android-stub `org.json` (which throws `RuntimeException("Stub!")` on use).
    // android.jar is on the unit-test compileClasspath but not at runtime.
    //
    // NB: this is Douglas Crockford's org.json:json (20231013), NOT the older
    // fork of org.json that Android bundles on device — the two differ in
    // edge cases (optString / null handling, number parsing), so a test can
    // pass on the JVM and behave differently on the phone. Keep fixtures to
    // behaviour both implementations share. The version itself is current
    // and contains the CVE-2023-5072 fix; it is test-only.
    testImplementation("org.json:json:20231013")
}
