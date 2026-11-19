plugins { `java-library`; application }

application { mainClass.set("io.github.gbalazsfalvi.slotkeeper.permit.LocalMaterial") }

description = "Strict signed hold permits, fixed cryptography and bounded service primitives."

dependencies {
    api(project(":core"))
    implementation(platform(libs.spring.boot.bom))
    implementation("tools.jackson.core:jackson-databind")
    implementation(libs.bouncycastle)
}

tasks.register<Sync>("providerProbe") {
    dependsOn("testClasses")
    from(sourceSets.test.get().output) { into("classes") }
    from(sourceSets.main.get().output) { into("classes") }
    from(configurations.testRuntimeClasspath) { into("lib") }
    into(layout.buildDirectory.dir("probe"))
}
