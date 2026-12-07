pluginManagement { repositories { gradlePluginPortal(); google(); mavenCentral() } }
rootProject.name = "APRSERJX"
include(":core")
project(":core").projectDir = file("shared/aprs-core")

include(":aprserjui")
project(":aprserjui").projectDir = file("shared/APRSERJui")
