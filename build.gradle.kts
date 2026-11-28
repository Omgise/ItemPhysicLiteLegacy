
plugins {
    id("com.gtnewhorizons.gtnhconvention")
}

// The Avaritia Expanded stub under com/lkust is only there to satisfy the Mixin annotation processor; the real class
// comes from that mod at runtime, so it must never end up in the jars we ship.
tasks.withType<Jar>().configureEach {
    exclude("com/lkust/**")
}
