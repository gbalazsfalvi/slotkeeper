pluginManagement { repositories { gradlePluginPortal(); mavenCentral() } }
rootProject.name = "slotkeeper"
include("core", "application", "verification", "training-target")
include("admission-protocol")
include("issuer")
include("measurement")
include("analytics")
