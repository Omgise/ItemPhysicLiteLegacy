
plugins {
    id("com.gtnewhorizons.gtnhconvention")
}

// The Avaritia Expanded stub under com/lkust is only there to satisfy the Mixin annotation processor; the real class
// comes from that mod at runtime, so it must never end up in the jars we ship.
tasks.withType<Jar>().configureEach {
    exclude("com/lkust/**")
}

// A UTF-8 BOM at the start of a mixin config is fatal: Mixin's Gson reports
// "Expected BEGIN_OBJECT but was STRING at line 1 column 1" and throws MixinInitialisationError during startup, so the
// game dies before the main menu - and it dies *only* in some launchers, which makes it easy to ship. Editing the json
// with Windows PowerShell's `Set-Content -Encoding utf8` adds exactly that BOM, so the build refuses it.
val checkResourcesHaveNoBom by tasks.registering {
    val resources = fileTree("src/main/resources")
    inputs.files(resources)
    doLast {
        resources.forEach { file ->
            val head = file.inputStream().use { it.readNBytes(3) }
            if (head.size == 3 && head[0] == 0xEF.toByte() && head[1] == 0xBB.toByte() && head[2] == 0xBF.toByte()) {
                throw GradleException(
                    "UTF-8 BOM at the start of ${file.path} - remove it (Mixin cannot parse a BOM-prefixed config)",
                )
            }
        }
    }
}

tasks.named("processResources") {
    dependsOn(checkResourcesHaveNoBom)
}

