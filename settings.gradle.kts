pluginManagement {
    repositories { google(); mavenCentral(); gradlePluginPortal() }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories { google(); mavenCentral() }
}
rootProject.name = "FreezeAlert"
include(":app")

// In this workspace iOS and Android share the same generated ZIP file.
// The standalone Android source distribution already includes this asset.
val sourceAreas = file("../ios/Resources/zips.txt")
val areas = file("app/src/main/assets/zips.txt")
if (sourceAreas.exists() && (!areas.exists() || !sourceAreas.readBytes().contentEquals(areas.readBytes()))) {
    sourceAreas.copyTo(areas, overwrite = true)
}
check(areas.isFile) { "Missing ZIP areas. Run the shared forecast data export before building." }
