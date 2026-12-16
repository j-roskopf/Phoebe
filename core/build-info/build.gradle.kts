plugins {
    id("phoebe.kmp.library")
}

// Isolated on purpose: every release bumps versionName/versionCode, which rewrites
// the generated source below and invalidates this module's klib. Anything that
// depends on this module recompiles on every release, so keep the dependents to a
// minimum (:data:updates and :feature:settings) rather than hanging this off
// :core:platform, which 28 modules depend on.
val phoebeVersionName = providers.gradleProperty("phoebe.versionName")
    .orElse(providers.environmentVariable("PHOEBE_VERSION_NAME"))
    .orElse("1.0.0")

val phoebeVersionCode = providers.gradleProperty("phoebe.versionCode")
    .orElse(providers.environmentVariable("PHOEBE_VERSION_CODE"))
    .map(String::toInt)
    .orElse(1)

val phoebeBuildInfoOutput = layout.buildDirectory.dir("generated/phoebeBuildInfo/kotlin")
val generatePhoebeBuildInfo = tasks.register("generatePhoebeBuildInfo") {
    val outputDir = phoebeBuildInfoOutput
    inputs.property("versionName", phoebeVersionName)
    inputs.property("versionCode", phoebeVersionCode)
    inputs.property("githubOwner", "j-roskopf")
    inputs.property("githubRepo", "Phoebe")
    outputs.dir(outputDir)
    doLast {
        val file = outputDir.get().file("com/phoebe/app/buildinfo/PhoebeBuildInfo.kt").asFile
        file.parentFile.mkdirs()
        file.writeText(
            """
            package com.phoebe.app.buildinfo

            object PhoebeBuildInfo {
                const val versionName: String = "${phoebeVersionName.get()}"
                const val versionCode: Int = ${phoebeVersionCode.get()}
                const val githubOwner: String = "j-roskopf"
                const val githubRepo: String = "Phoebe"
            }
            """.trimIndent() + "\n",
        )
    }
}

kotlin {
    sourceSets {
        commonMain {
            kotlin.srcDir(phoebeBuildInfoOutput)
        }
    }
}

tasks.configureEach {
    val compileUsesCommonMainSources =
        name.startsWith("compile") &&
            (name.contains("Kotlin") || name.startsWith("compileAndroid"))
    if (compileUsesCommonMainSources) {
        dependsOn(generatePhoebeBuildInfo)
    }
}
