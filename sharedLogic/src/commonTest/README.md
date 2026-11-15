# commonTest

Tests for [commonMain](../commonMain/README.md). They run against a real SQLDelight database (in memory, provided
by [iosTest](../iosTest/README.md)) rather than mocks, so they cover the SQL queries too.

| File | Covers |
| --- | --- |
| `TestSupport.kt` | `TestEnv`, `FixedDates` and the `testDriver()` expectation |
| `DomainTest.kt` | Cadence and due-date rules, date labels, leap-day birthdays, `NoteAnalyzer`, `LinkedInCsv`, `BusinessCardParser` |
| `RepositoryTest.kt` | Logging, Next reminder, mark done and undo, snooze, group cadences, calendar meetings without notes, imports and duplicate matching, phone numbers and email addresses, deleting a contact |
| `MigrationTest.kt` | Runs the `.sqm` migrations over rows written with an earlier schema |
| `ViewModelTest.kt` | Today, Profile and Log interaction state built from the design's sample data |
| `KoinGraphTest.kt` | Resolves every view model through the real Koin modules, including the ones that take ids |

## Test setup

`TestEnv` builds the same objects as the Koin `dataModule`, but by hand: an in-memory database, a `FixedDates`
whose "today" the test controls, and an unconfined dispatcher so writes finish before the next line runs. Most
tests use `DESIGN_TODAY` (9 November 2026), the date the design's mock-ups assume, so their assertions can quote
the design's text exactly ("12 days overdue").

```mermaid
classDiagram
    class TestEnv {
        +dates FixedDates
        +db DexDatabase
        +repo DexRepository
        +sync SourceSync
        +summary(id) ContactSummary
    }
    class FixedDates {
        +date LocalDate
        +today() LocalDate
        +nowMillis() Long
    }
    class DateProvider {
        <<interface>>
    }
    DateProvider <|.. FixedDates
    TestEnv *-- FixedDates
    TestEnv *-- DexRepository
    TestEnv *-- SourceSync
    TestEnv ..> testDriver : expect, actual in iosTest
    DomainTest ..> Cadences
    DomainTest ..> NoteAnalyzer
    RepositoryTest ..> TestEnv
    ViewModelTest ..> TestEnv
    ViewModelTest ..> SampleData
```

View model tests replace the main dispatcher with `Dispatchers.setMain(UnconfinedTestDispatcher(...))`, because
`ViewModel` launches on `Dispatchers.Main`, which doesn't exist in a test process.

Run them with `./gradlew :sharedLogic:iosSimulatorArm64Test`.
