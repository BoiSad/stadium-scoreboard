rootProject.name = "stadium-scoreboard"

dependencyResolutionManagement {
    repositories {
        mavenCentral()
    }
    // Repositories are declared only here, never in individual projects.
    repositoriesMode = RepositoriesMode.FAIL_ON_PROJECT_REPOS
}

// A single backend module; features (matches, sponsors, ...) are separated by packages
// and the boundaries between them are enforced by ArchitectureSpec.
include(":backend")
