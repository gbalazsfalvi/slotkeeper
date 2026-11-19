plugins { alias(libs.plugins.spring.boot) }

description = "Independent, mutually authenticated issuer with a durable nonrefundable approval ledger."
dependencies {
    implementation(project(":admission-protocol"))
    implementation(platform(libs.spring.boot.bom))
    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation("org.springframework.boot:spring-boot-starter-jdbc")
    runtimeOnly("org.postgresql:postgresql")
    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.flywaydb:flyway-core")
    testRuntimeOnly("org.flywaydb:flyway-database-postgresql")
    testImplementation("org.testcontainers:testcontainers-postgresql")
}
springBoot { mainClass.set("io.github.gbalazsfalvi.slotkeeper.issuer.IssuerApplication") }
tasks.named<Test>("test") { outputs.upToDateWhen { false }; outputs.cacheIf("Observe the real issuer database") { false } }
tasks.named<ProcessResources>("processTestResources") {
    from(rootProject.layout.projectDirectory.dir("application/src/main/resources/db")) { into("db") }
}
