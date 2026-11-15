# iosTest

The iOS side of the test harness. `TestDriver.ios.kt` provides `actual fun testDriver()`, which returns an
in-memory SQLite database, so each test starts from an empty schema and leaves nothing on disk.

```mermaid
flowchart LR
    expect["commonTest<br/>expect fun testDriver()"] -.->|actual| actual["iosTest<br/>inMemoryDriver(DexDatabase.Schema)"]
    actual --> env["TestEnv<br/>(commonTest)"]
```

The tests themselves live in [commonTest](../commonTest/README.md). Gradle runs them on the iOS simulator:

```sh
./gradlew :sharedLogic:iosSimulatorArm64Test
```
