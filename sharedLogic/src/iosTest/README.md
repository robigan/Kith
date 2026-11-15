# iosTest

The iOS side of the test harness. `TestDriver.ios.kt` provides `actual fun testDriver(schema)`, which returns an
in-memory SQLite database, so each test starts from an empty schema and leaves nothing on disk. The schema defaults
to the current `DexDatabase.Schema`; `MigrationTest` passes an older one to test upgrades.

```mermaid
flowchart LR
    expect["commonTest<br/>expect fun testDriver(schema)"] -.->|actual| actual["iosTest<br/>inMemoryDriver(schema)"]
    actual --> env["TestEnv<br/>(commonTest)"]
```

The tests themselves live in [commonTest](../commonTest/README.md). Gradle runs them on the iOS simulator:

```sh
./gradlew :sharedLogic:iosSimulatorArm64Test
```
