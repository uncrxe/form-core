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

    val releaseKeystorePath = firstNonBlank(
        System.getenv("ANDROID_KEYSTORE_PATH"),
        System.getenv("KEYSTORE_PATH"),
        providers.gradleProperty("RELEASE_KEYSTORE_PATH").orNull,
    )
    val releaseStorePassword = firstNonBlank(
        System.getenv("ANDROID_KEYSTORE_PASSWORD"),
        System.getenv("KEYSTORE_PASSWORD"),
        providers.gradleProperty("RELEASE_KEYSTORE_PASSWORD").orNull,
    )
    val releaseKeyAlias = firstNonBlank(
        System.getenv("ANDROID_KEY_ALIAS"),
        System.getenv("KEY_ALIAS"),
        providers.gradleProperty("RELEASE_KEY_ALIAS").orNull,
    )
    val releaseKeyPassword = firstNonBlank(
        System.getenv("ANDROID_KEY_PASSWORD"),
        System.getenv("KEY_PASSWORD"),
        providers.gradleProperty("RELEASE_KEY_PASSWORD").orNull,
        releaseStorePassword,
    )
    val allowUnsignedRelease = providers.gradleProperty("allowUnsignedRelease")
        .orNull
        ?.equals("true", ignoreCase = true) == true
    val hasCompleteReleaseSigning = releaseKeystorePath.isNotEmpty() &&
        file(releaseKeystorePath).isFile &&
        releaseStorePassword.isNotEmpty() &&
        releaseKeyAlias.isNotEmpty() &&
        releaseKeyPassword.isNotEmpty()

    signingConfigs {
        create("release") {
            if (hasCompleteReleaseSigning) {
                storeFile = file(releaseKeystorePath)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        release {
            signingConfig = if (hasCompleteReleaseSigning) {
                signingConfigs.getByName("release")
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
        task.name in setOf("packageRelease", "assembleRelease", "bundleRelease", "packageReleaseBundle")
    }.configureEach {
        doFirst {
            if (!hasCompleteReleaseSigning && !allowUnsignedRelease) {
                throw GradleException(
                    "Release signing is not configured. Refusing to sign release build with debug keystore. " +
                        "Provide ANDROID_KEYSTORE_PATH/KEYSTORE_PATH (existing file), " +
                        "ANDROID_KEYSTORE_PASSWORD/KEYSTORE_PASSWORD, ANDROID_KEY_ALIAS/KEY_ALIAS, " +
                        "and optional ANDROID_KEY_PASSWORD/KEY_PASSWORD " +
                        "(or pass -PallowUnsignedRelease=true for an unsigned release artifact)."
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
