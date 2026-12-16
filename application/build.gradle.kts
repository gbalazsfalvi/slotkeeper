plugins { alias(libs.plugins.spring.boot) }

description = "Hardened reservation API, PostgreSQL adapters, sessions and packaged product UI."

dependencies {
    implementation(project(":core"))
    implementation(project(":analytics"))
    implementation(project(":admission-protocol"))
    implementation(platform(libs.spring.boot.bom))
    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation("org.springframework.boot:spring-boot-starter-security")
    implementation("org.springframework.boot:spring-boot-starter-jdbc")
    implementation("org.springframework.boot:spring-boot-starter-session-jdbc")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("org.springframework.boot:spring-boot-starter-actuator")
    implementation("org.springframework.boot:spring-boot-starter-flyway")
    implementation("org.flywaydb:flyway-database-postgresql")
    implementation("com.zaxxer:HikariCP")
    implementation("org.apache.kafka:kafka-clients")
    implementation(libs.bouncycastle)
    runtimeOnly("org.postgresql:postgresql")
    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.springframework.security:spring-security-test")
    testImplementation("org.testcontainers:testcontainers-postgresql")
    testImplementation("org.testcontainers:testcontainers-kafka")
    testImplementation("org.testcontainers:testcontainers-junit-jupiter")
    testImplementation(libs.archunit)
}

springBoot { mainClass.set("io.github.gbalazsfalvi.slotkeeper.SlotkeeperApplication") }

tasks.named<Test>("test") { useJUnitPlatform { excludeTags("docker") } }
val integrationTest by tasks.registering(Test::class) {
    dependsOn(":issuer:bootJar")
    group = "verification"
    description = "Exercises actual PostgreSQL, real HTTP, and independent process contention."
    testClassesDirs = sourceSets.test.get().output.classesDirs
    classpath = sourceSets.test.get().runtimeClasspath
    useJUnitPlatform { includeTags("docker") }
    shouldRunAfter(tasks.named("test"))
    maxHeapSize = "1024m"
    systemProperty("slotkeeper.test.classpath", sourceSets.test.get().runtimeClasspath.asPath)
    systemProperty("slotkeeper.test.issuerJar", rootProject.layout.projectDirectory.file("issuer/build/libs/issuer-0.1.0.jar").asFile.absolutePath)
    // Real database/process evidence must be observed afresh, never restored from a task cache.
    outputs.upToDateWhen { false }
    outputs.cacheIf("Always observe PostgreSQL and independent worker processes") { false }
}

tasks.named<ProcessResources>("processResources") {
    if (!providers.gradleProperty("externalWebBuild").isPresent) dependsOn(rootProject.tasks.named("webBuild"))
    from(rootProject.layout.projectDirectory.dir("web/dist")) { into("static") }
}
