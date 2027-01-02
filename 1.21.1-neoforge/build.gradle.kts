plugins {
    base
}

tasks.register("productionJar") {
    group = "build"
    description = "Builds the loadable mod jar for the release."
    dependsOn(rootProject.tasks.named("productionJar"))
}

tasks.register("shadowJar") {
    group = "build"
    description = "Builds the release jar expected by the shared release workflow."
    dependsOn(rootProject.tasks.named("shadowJar"))
}
