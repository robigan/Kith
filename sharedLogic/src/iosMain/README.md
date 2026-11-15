# iosMain

iOS-only implementations of the `expect` declarations in [commonMain](../commonMain/README.md). There is
currently one: `di/PlatformModule.ios.kt` provides the SQL driver.

```mermaid
flowchart LR
    expect["commonMain<br/>expect val platformModule"] -.->|actual| actual["iosMain<br/>actual val platformModule"]
    actual --> driver["NativeSqliteDriver<br/>(DexDatabase.Schema, dex.db)"]
    driver --> db["DexDatabase<br/>(dataModule)"]
```

`NativeSqliteDriver` comes from SQLDelight's `native-driver` and links against the system SQLite, which is why the
Xcode target passes `-lsqlite3` to the linker. It creates `dex.db` in the app's sandbox on first launch using the
schema SQLDelight generates from the `.sq` files, and on later launches runs any migrations the database is missing
(see [Migrations](../commonMain/README.md#migrations)).

This source set also produces the `SharedLogic` framework the iOS app imports (configured in
`sharedLogic/build.gradle.kts`). SKIE runs as part of that build and adds the Swift-friendly wrappers described in
the [iosApp README](../../../iosApp/README.md#how-swift-talks-to-kotlin).
