import java.util.Base64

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

    fun firstNonBlank(vararg values: String?): String =
        values.firstOrNull { !it.isNullOrBlank() }?.trim().orEmpty()

    val manualBaseVersionCode = 1
    val rawVersionCodeInput = firstNonBlank(
        System.getenv("VERSION_CODE"),
        providers.gradleProperty("VERSION_CODE").orNull,
        System.getenv("GITHUB_RUN_NUMBER"),
        providers.gradleProperty("GITHUB_RUN_NUMBER").orNull,
    )
    val parsedCiVersionCode = if (rawVersionCodeInput.isNotEmpty()) {
        rawVersionCodeInput.toIntOrNull()
            ?: throw GradleException("VERSION_CODE / GITHUB_RUN_NUMBER must be an integer, got '$rawVersionCodeInput'.")
    } else {
        null
    }
    val rawPreviousVersionCode = firstNonBlank(
        System.getenv("PREVIOUS_VERSION_CODE"),
        providers.gradleProperty("PREVIOUS_VERSION_CODE").orNull,
    )
    val previousVersionCode = if (rawPreviousVersionCode.isNotEmpty()) {
        rawPreviousVersionCode.toIntOrNull()
            ?: throw GradleException("PREVIOUS_VERSION_CODE must be an integer, got '$rawPreviousVersionCode'.")
    } else {
        null
    }
    val resolvedVersionCode = parsedCiVersionCode ?: manualBaseVersionCode
    if (resolvedVersionCode < manualBaseVersionCode) {
        throw GradleException(
            "versionCode ($resolvedVersionCode) cannot be less than base versionCode ($manualBaseVersionCode)."
        )
    }
    if (previousVersionCode != null && resolvedVersionCode <= previousVersionCode) {
        throw GradleException(
            "versionCode ($resolvedVersionCode) must be greater than previous versionCode ($previousVersionCode) so updates install cleanly."
        )
    }

    defaultConfig {
        applicationId = "com.formcore.app"
        minSdk = 26
        targetSdk = 36
        versionCode = resolvedVersionCode
        versionName = "1.0.0"

        vectorDrawables {
            useSupportLibrary = true
        }
    }

    androidResources {
        localeFilters += listOf("ru", "en")
    }

    val isCi = firstNonBlank(
        System.getenv("CI"),
        System.getenv("GITHUB_ACTIONS"),
    ).equals("true", ignoreCase = true)

    val rawKeystorePath = firstNonBlank(
        System.getenv("ANDROID_KEYSTORE_PATH"),
        System.getenv("KEYSTORE_PATH"),
        providers.gradleProperty("RELEASE_KEYSTORE_PATH").orNull,
    )
    val rawKeystoreBase64 = firstNonBlank(
        System.getenv("KEYSTORE_BASE64"),
        providers.gradleProperty("KEYSTORE_BASE64").orNull,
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
    )

    val decodedBase64KeystorePath: String by lazy {
        val targetFile = file("${System.getProperty("java.io.tmpdir")}/formcore-shared-signing.jks")
        val cleaned = rawKeystoreBase64.replace(Regex("\\s+"), "")
        val decoded: ByteArray = try {
            Base64.getDecoder().decode(cleaned)
        } catch (e: IllegalArgumentException) {
            throw GradleException("Invalid KEYSTORE_BASE64 value: ${e.message}", e)
        }
        if (decoded.size == 0) {
            throw GradleException("Decoded KEYSTORE_BASE64 is empty.")
        }
        targetFile.parentFile?.mkdirs()
        targetFile.writeBytes(decoded)
        targetFile.absolutePath
    }

    val sharedKeystorePath = when {
        rawKeystorePath.isNotEmpty() -> rawKeystorePath
        rawKeystoreBase64.isNotEmpty() -> decodedBase64KeystorePath
        else -> ""
    }

    val anySigningInputProvided = listOf(
        rawKeystorePath,
        rawKeystoreBase64,
        sharedStorePassword,
        sharedKeyAlias,
        sharedKeyPassword,
    ).any { it.isNotEmpty() }

    val missingSigningInputs = buildList {
        if (sharedKeystorePath.isEmpty()) {
            add("KEYSTORE_BASE64 or KEYSTORE_PATH / ANDROID_KEYSTORE_PATH")
        } else if (!file(sharedKeystorePath).isFile) {
            add("existing keystore file at '$sharedKeystorePath'")
        }
        if (sharedStorePassword.isEmpty()) add("KEYSTORE_PASSWORD / ANDROID_KEYSTORE_PASSWORD")
        if (sharedKeyAlias.isEmpty()) add("KEY_ALIAS / ANDROID_KEY_ALIAS")
        if (sharedKeyPassword.isEmpty()) add("KEY_PASSWORD / ANDROID_KEY_PASSWORD")
    }
    val hasSharedSigning = missingSigningInputs.isEmpty()

    if (!hasSharedSigning && !anySigningInputProvided && !isCi) {
        val defaultDebugKeystore = file("${System.getProperty("user.home")}/.android/debug.keystore")
        logger.lifecycle(
            "[FORM Core] ЛОКАЛЬНАЯ СБОРКА: секреты подписи (KEYSTORE_BASE64, KEYSTORE_PASSWORD, KEY_ALIAS, KEY_PASSWORD) не заданы. " +
                "Для debug используется стандартный ~/.android/debug.keystore (${defaultDebugKeystore.absolutePath}). " +
                "Локальные debug APK несовместимы для обновления поверх сборок CI."
        )
    }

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
            signingConfig = when {
                hasSharedSigning -> signingConfigs.getByName("shared")
                !isCi && !anySigningInputProvided -> signingConfigs.getByName("debug")
                else -> null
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

    buildTypes.configureEach {
        if (!applicationIdSuffix.isNullOrEmpty()) {
            throw GradleException(
                "BuildType '$name' must not define applicationIdSuffix; applicationId must remain 'com.formcore.app' across all variants."
            )
        }
    }
    productFlavors.configureEach {
        if (!applicationIdSuffix.isNullOrEmpty() || (applicationId != null && applicationId != "com.formcore.app")) {
            throw GradleException(
                "ProductFlavor '$name' must keep applicationId = 'com.formcore.app' with no suffix."
            )
        }
    }

    tasks.matching { task ->
        task.name in setOf(
            "packageDebug",
            "assembleDebug",
            "bundleDebug",
            "packageDebugBundle",
        )
    }.configureEach {
        doFirst {
            if (!hasSharedSigning && (isCi || anySigningInputProvided)) {
                throw GradleException(
                    "Shared APK signing is not configured (missing: ${missingSigningInputs.joinToString(", ")}). " +
                        "Refusing to fall back to a generated debug keystore in CI or with partial signing config. " +
                        "Provide KEYSTORE_BASE64 (or KEYSTORE_PATH), KEYSTORE_PASSWORD, KEY_ALIAS, and KEY_PASSWORD."
                )
            }
            if (!hasSharedSigning && !isCi && !anySigningInputProvided) {
                logger.lifecycle(
                    "[FORM Core] Локальная сборка debug APK: используется стандартный ~/.android/debug.keystore (секреты не заданы)."
                )
            }
        }
    }

    tasks.matching { task ->
        task.name in setOf(
            "packageRelease",
            "assembleRelease",
            "bundleRelease",
            "packageReleaseBundle",
        )
    }.configureEach {
        doFirst {
            if (!hasSharedSigning) {
                throw GradleException(
                    "Release APK signing is not configured (missing: ${missingSigningInputs.joinToString(", ")}). " +
                        "Provide KEYSTORE_BASE64 (or KEYSTORE_PATH), KEYSTORE_PASSWORD, KEY_ALIAS, and KEY_PASSWORD."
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
