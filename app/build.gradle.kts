plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.hilt.android)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.formcore.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.formcore.app"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"

        vectorDrawables {
            useSupportLibrary = true
        }
    }

    androidResources {
        localeFilters += listOf("ru", "en")
    }

    fun firstNonBlank(vararg values: String?): String =
        values.firstOrNull { !it.isNullOrBlank() }?.trim().orEmpty()

    val sharedKeystorePath = firstNonBlank(
        System.getenv("ANDROID_KEYSTORE_PATH"),
        System.getenv("KEYSTORE_PATH"),
        providers.gradleProperty("RELEASE_KEYSTORE_PATH").orNull,
    )
    val sharedStorePassword = firstNonBlank(
        System.getenv("ANDROID_KEYSTORE_PASSWORD"),
        System.getenv("KEYSTORE_PASSWORD"),
        providers.gradleProperty("RELEASE_KEYSTORE_PASSWORD").orNull,
    )
    val sharedKeyAlias = firstNonBlank(
        System.getenv("ANDROID_KEY_ALIAS"),
        System.getenv("KEY_ALIAS"),
        providers.gradleProperty("RELEASE_KEY_ALIAS").orNull,
    )
    val sharedKeyPassword = firstNonBlank(
        System.getenv("ANDROID_KEY_PASSWORD"),
        System.getenv("KEY_PASSWORD"),
        providers.gradleProperty("RELEASE_KEY_PASSWORD").orNull,
        sharedStorePassword,
    )
    val missingSigningInputs = buildList {
        if (sharedKeystorePath.isEmpty()) {
            add("KEYSTORE_PATH / ANDROID_KEYSTORE_PATH")
        } else if (!file(sharedKeystorePath).isFile) {
            add("existing keystore file at '$sharedKeystorePath'")
        }
        if (sharedStorePassword.isEmpty()) add("KEYSTORE_PASSWORD / ANDROID_KEYSTORE_PASSWORD")
        if (sharedKeyAlias.isEmpty()) add("KEY_ALIAS / ANDROID_KEY_ALIAS")
        if (sharedKeyPassword.isEmpty()) add("KEY_PASSWORD / ANDROID_KEY_PASSWORD")
    }
    val hasSharedSigning = missingSigningInputs.isEmpty()

    signingConfigs {
        if (hasSharedSigning) {
            create("shared") {
                storeFile = file(sharedKeystorePath)
                storePassword = sharedStorePassword
                keyAlias = sharedKeyAlias
                keyPassword = sharedKeyPassword
            }
        }
    }

    buildTypes {
        getByName("debug") {
            signingConfig = if (hasSharedSigning) {
                signingConfigs.getByName("shared")
            } else {
                null
            }
        }
        getByName("release") {
            signingConfig = if (hasSharedSigning) {
                signingConfigs.getByName("shared")
            } else {
                null
            }
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    tasks.matching { task ->
        task.name in setOf(
            "packageDebug",
            "assembleDebug",
            "bundleDebug",
            "packageDebugBundle",
            "packageRelease",
            "assembleRelease",
            "bundleRelease",
            "packageReleaseBundle",
        )
    }.configureEach {
        doFirst {
            if (!hasSharedSigning) {
                throw GradleException(
                    "Shared APK signing is not configured (missing: ${missingSigningInputs.joinToString(", ")}). " +
                        "Refusing to fall back to a random debug keystore. " +
                        "Provide KEYSTORE_PATH/ANDROID_KEYSTORE_PATH, KEYSTORE_PASSWORD/ANDROID_KEYSTORE_PASSWORD, " +
                        "KEY_ALIAS/ANDROID_KEY_ALIAS, and KEY_PASSWORD/ANDROID_KEY_PASSWORD."
                )
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }
}

androidComponents {
    beforeVariants(selector().withBuildType("release")) { variantBuilder ->
        variantBuilder.enableUnitTest = false
    }
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:domain"))
    implementation(project(":core:data"))
    implementation(project(":core:designsystem"))
    implementation(project(":feature:overview"))
    implementation(project(":feature:workouts"))
    implementation(project(":feature:anatomy"))
    implementation(project(":feature:statistics"))
    implementation(project(":feature:profile"))
    implementation(project(":feature:onboarding"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(libs.androidx.work.runtime.ktx)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)

    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core.ktx)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
