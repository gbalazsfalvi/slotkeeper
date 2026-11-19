plugins { application }

description = "Isolated security/performance harness; never a dependency of the product."
application { mainClass.set("io.github.gbalazsfalvi.slotkeeper.measurement.MeasurementCli") }
dependencies {
    implementation(project(":core"))
    implementation(project(":admission-protocol"))
    implementation(project(":application"))
    implementation(project(":issuer"))
    implementation(platform(libs.spring.boot.bom))
    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation("org.springframework.boot:spring-boot-starter-jdbc")
    implementation("org.springframework.security:spring-security-core")
    implementation("org.springframework.boot:spring-boot-starter-flyway")
    implementation("org.flywaydb:flyway-database-postgresql")
    implementation("tools.jackson.core:jackson-databind")
    implementation("org.testcontainers:testcontainers-postgresql")
    runtimeOnly("org.postgresql:postgresql")
}
tasks.named<Test>("test") {
    useJUnitPlatform { excludeTags("docker") }
    dependsOn(":application:bootJar",":issuer:bootJar")
    systemProperty("slotkeeper.product.jar",rootProject.layout.projectDirectory.file("application/build/libs/application-0.1.0.jar").asFile.absolutePath)
    systemProperty("slotkeeper.issuer.jar",rootProject.layout.projectDirectory.file("issuer/build/libs/issuer-0.1.0.jar").asFile.absolutePath)
}

val integrationTest by tasks.registering(Test::class) {
    dependsOn(":application:bootJar",":issuer:bootJar")
    testClassesDirs=sourceSets.test.get().output.classesDirs
    classpath=sourceSets.test.get().runtimeClasspath
    useJUnitPlatform { includeTags("docker") }
    shouldRunAfter(tasks.named("test"))
    outputs.upToDateWhen { false }
    outputs.cacheIf("Always observe owned comparison processes") { false }
}
tasks.withType<Test>().configureEach {
    systemProperty("slotkeeper.checkout",rootProject.projectDir.absolutePath)
    systemProperty("slotkeeper.fixture.classpath",sourceSets.main.get().runtimeClasspath.asPath)
}
