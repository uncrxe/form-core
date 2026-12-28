import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.Sync
import org.gradle.api.tasks.testing.Test
import org.gradle.process.CommandLineArgumentProvider

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.hilt.android) apply false
    alias(libs.plugins.ksp) apply false
}

tasks.register("verifyFeatureArchitecture") {
    group = "verification"
    description = "Verifies that :feature:* modules do not depend on :core:data, :core:database, or :core:datastore."

    val forbiddenProjects = setOf(":core:data", ":core:database", ":core:datastore")
    val forbiddenPackages = listOf(
        "com.formcore.core.data",
        "com.formcore.core.database",
        "com.formcore.core.datastore",
    )

    val featureModuleSnapshots = provider {
        subprojects
            .filter { it.path.startsWith(":feature:") }
            .map { sub ->
                val declaredProjectDeps = sub.configurations.flatMap { cfg ->
                    cfg.dependencies
                        .filterIsInstance<org.gradle.api.artifacts.ProjectDependency>()
                        .map { cfg.name to it.path }
                }
                Triple(sub.path, sub.projectDir, declaredProjectDeps)
            }
    }

    inputs.property("forbiddenProjects", forbiddenProjects.sorted())
    inputs.property("forbiddenPackages", forbiddenPackages)

    doLast {
        val violations = mutableListOf<String>()
        for ((modulePath, projectDir, declaredDeps) in featureModuleSnapshots.get()) {
            for ((cfgName, depPath) in declaredDeps) {
                if (depPath in forbiddenProjects) {
                    violations += "$modulePath [$cfgName] depends on forbidden module $depPath"
                }
            }
            val srcDir = projectDir.resolve("src")
            if (srcDir.exists()) {
                srcDir.walkTopDown()
                    .filter { it.isFile && (it.extension == "kt" || it.extension == "kts") }
                    .forEach { file ->
                        val text = file.readText()
                        for (pkg in forbiddenPackages) {
                            if (text.contains(pkg)) {
                                val rel = projectDir.toPath().relativize(file.toPath())
                                violations += "$modulePath/$rel references forbidden package $pkg"
                            }
                        }
                    }
            }
        }
        if (violations.isNotEmpty()) {
            throw org.gradle.api.GradleException(
                "Feature architecture violations detected:\n" + violations.joinToString("\n") { " - $it" },
            )
        }
        logger.lifecycle("verifyFeatureArchitecture: checked ${featureModuleSnapshots.get().size} feature module(s), 0 violations.")
    }
}

val robolectricPreinstrumentedSdks by configurations.creating {
    description = "Pre-instrumented Android SDK JARs resolved via Gradle for offline Robolectric tests."
    isCanBeConsumed = false
    isCanBeResolved = true
    isTransitive = false
}

dependencies {
    robolectricPreinstrumentedSdks(libs.robolectric.android.all.sdk34)
    robolectricPreinstrumentedSdks(libs.robolectric.android.all.sdk28)
}

val robolectricSdkDir = layout.buildDirectory.dir("robolectric-sdks")

val prepareRobolectricSdks by tasks.registering(Sync::class) {
    group = "verification"
    description = "Syncs Gradle-cached Robolectric android-all-instrumented SDK JARs for offline test execution."
    from(robolectricPreinstrumentedSdks)
    into(robolectricSdkDir)
}

val robolectricModules = setOf(
    ":app",
    ":core:database",
    ":feature:workouts",
    ":feature:profile",
    ":feature:onboarding",
)

subprojects {
    if (path in robolectricModules) {
        tasks.withType<Test>().configureEach {
            dependsOn(prepareRobolectricSdks)
            inputs.dir(robolectricSdkDir)
                .withPropertyName("robolectricSdkDir")
                .withPathSensitivity(PathSensitivity.RELATIVE)
            val sdkDirProvider = robolectricSdkDir
            jvmArgumentProviders.add(
                CommandLineArgumentProvider {
                    listOf(
                        "-Drobolectric.offline=true",
                        "-Drobolectric.dependency.dir=${sdkDirProvider.get().asFile.absolutePath}",
                    )
                },
            )
        }
    }
}


