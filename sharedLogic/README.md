# sharedLogic

The Kotlin Multiplatform module behind TheRealDex. It holds the database, the app's rules and one view model per
screen, and builds into the static `SharedLogic` framework that the [iOS app](../iosApp/README.md) imports.

Libraries: SQLDelight (database), Koin (dependency injection), kotlinx-coroutines and kotlinx-datetime, and SKIE
(Swift interop).

## Source sets

| Source set | Contents |
| --- | --- |
| [commonMain](src/commonMain/README.md) | Almost everything: schema, repository, rules, view models, Koin modules |
| [iosMain](src/iosMain/README.md) | The iOS SQL driver |
| [commonTest](src/commonTest/README.md) | Unit and integration tests |
| [iosTest](src/iosTest/README.md) | The in-memory SQL driver for tests |

```mermaid
flowchart TB
    commonMain --> iosMain
    commonMain --> commonTest
    commonTest --> iosTest
    iosMain --> iosTest
    iosMain --> fw["SharedLogic.framework<br/>(iosArm64, iosSimulatorArm64)"]
    fw --> app[iosApp]
```

Each arrow points from a source set to one that can see its code. Platform code is kept to the two `expect`/`actual`
pairs that choose a SQL driver, so nearly all logic is in `commonMain` and tested from `commonTest`.

## Build

- `./gradlew :sharedLogic:iosSimulatorArm64Test` runs the tests.
- Xcode builds the framework itself through `./gradlew :sharedLogic:embedAndSignAppleFrameworkForXcode`, which
  the app target runs as a build phase.
