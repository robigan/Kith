# commonMain

All of the app's behaviour that isn't UI or a device API: the database, the rules from the
[requirements spec](../../../docs/specs/app-base.md), and one view model per screen. Everything lives under
`com.robigan.TheRealDex`.

| Package | What it holds |
| --- | --- |
| `db` (generated) | SQLDelight's `DexDatabase` and its query classes, generated from `sqldelight/…/db/*.sq` |
| `model` | Plain data and enums shared by every layer (`Contact`, `Interaction`, `Cadence`, …) |
| `domain` | Stateless rules and parsers with no database access (`Cadences`, `NoteAnalyzer`, `LinkedInCsv`, …) |
| `data` | `DexRepository` (reads and writes), `SourceSync` (imports), `SampleData`, and the input types Swift fills in |
| `presentation` | The `ViewModel` base class, one view model per screen, and the UI state types they emit |
| `di` | Koin modules and `Dex`, the object Swift calls into |

## Layers

Dependencies only point downwards. `model` and `domain` know nothing about storage or screens, which keeps them
trivially testable.

```mermaid
flowchart TD
    swift["iosApp (SwiftUI)"] -->|Dex.shared| di
    di["di<br/>Dex, Koin modules"] --> presentation
    di --> data
    presentation["presentation<br/>view models + UI state"] --> data
    presentation --> domain
    data["data<br/>DexRepository, SourceSync, SampleData"] --> db
    data --> domain
    db["db<br/>DexDatabase (SQLDelight)"]
    domain["domain<br/>rules and parsers"] --> model
    presentation --> model
    data --> model
    model["model<br/>data classes and enums"]
```

## Dependency injection

`di/Modules.kt` declares the Koin modules in the Compiler Plugin DSL (`single<T>()`, `factory<T>()`), and
`appModule` includes the other three. The Koin Compiler Plugin checks the whole graph at build time: a missing
definition fails the build with a `[KOIN-…]` error rather than crashing at launch. The SQL driver comes from the
platform source set (`platformModule`, see [iosMain](../iosMain/README.md)) so that tests can swap in an in-memory
database. Types without a usable constructor (`DexDatabase`, the driver) are built by function builders
(`single { create(::buildDatabase) }`).

Storage objects are singletons. View models are factories, so each screen gets its own instance. The ones that
need an id mark it `@InjectedParam`, and `Dex` passes it with `parametersOf`.

```mermaid
flowchart LR
    subgraph platformModule["platformModule (iosMain)"]
        driver[SqlDriver]
    end
    subgraph dataModule["dataModule (singletons)"]
        database[DexDatabase]
        dates[DateProvider = SystemDateProvider]
        repo[DexRepository]
        sync[SourceSync]
        sample[SampleData]
    end
    subgraph viewModelModule["viewModelModule (factories)"]
        appVM[AppViewModel]
        simple["Today / People / Groups<br/>ViewModels"]
        editor[ContactEditorViewModel]
        param["Profile / LogInteraction /<br/>GroupDetail / SmartView<br/>ViewModels (take ids)"]
    end
    driver --> database --> repo
    dates --> repo
    repo --> sync
    dates --> sync
    repo --> sample
    dates --> sample
    repo --> appVM
    sample --> appVM
    dates --> appVM
    repo --> simple
    dates --> simple
    repo --> editor
    repo --> param
    dates --> param
```

Swift can't call Koin's reified `get()`, so `di/Dex.kt` wraps each lookup in a typed function. `Dex.start()`
must run once before anything else; the iOS app does this in `iOSApp.init`.

```mermaid
classDiagram
    class Dex {
        <<object, KoinComponent>>
        +start()
        +sources SourceSync
        +app() AppViewModel
        +today() TodayViewModel
        +people() PeopleViewModel
        +groups() GroupsViewModel
        +editor() ContactEditorViewModel
        +profile(contactId) ProfileViewModel
        +log(contactIds, interactionId) LogInteractionViewModel
        +group(groupId) GroupDetailViewModel
        +smartView(viewId) SmartViewViewModel
    }
```

## Database

The schema is in `sqldelight/com/robigan/TheRealDex/db/`, one `.sq` file per area. SQLDelight generates
`DexDatabase` with one query class per file (`contactQueries`, `interactionQueries`, …). Dates are stored as epoch
days and timestamps as epoch milliseconds. Enums are stored by name or code.

### Migrations

The `.sq` files always describe how to create the current schema in an empty database. Each schema change also
needs a migration in `sqldelight/migrations/`, named after the version it upgrades from: `<n>.sqm` takes a version
`n` database to version `n + 1`. The schema version is the number of migrations plus one, and `NativeSqliteDriver`
runs any missing migrations, in a transaction, when the app opens the database. Migrations must not contain their
own `BEGIN`/`END TRANSACTION`.

`databases/1.db` is the schema of version 1, the first released version. `verifySqlDelightMigration` (part of
`./gradlew check`) applies every migration to it and fails if the result differs from the `.sq` files, and
`MigrationTest` runs the migrations over real rows. One `.db` file is enough: SQLDelight replays every migration
for each `.db` file it finds, so further snapshots only add work. The project uses SQLDelight's SQLite 3.35
dialect so that migrations can use `ALTER TABLE … DROP COLUMN`.

To change the schema, edit the `.sq` files and add the next `migrations/<n>.sqm`.

| Migration | Change |
| --- | --- |
| `1.sqm` | Moves each contact's single `phone` and `email` into `PhoneNumberRecord` and `EmailAddressRecord`, labelled "other" |

There are no foreign key constraints. `DexRepository.deleteContact` removes a contact's rows from every table in
one transaction, and deletes interactions that are left with no participants.

```mermaid
erDiagram
    ContactRecord ||--o{ ContactTagRecord : "tagged"
    ContactRecord ||--o{ GiftIdeaRecord : "gift ideas"
    ContactRecord ||--o{ PhoneNumberRecord : "phone numbers"
    ContactRecord ||--o{ EmailAddressRecord : "email addresses"
    ContactRecord ||--o{ ImportantDateRecord : "important dates"
    ContactRecord ||--o{ GroupMemberRecord : "member of"
    GroupRecord ||--o{ GroupMemberRecord : "has"
    ContactRecord ||--o{ InteractionParticipantRecord : "took part"
    InteractionRecord ||--|{ InteractionParticipantRecord : "with"
    ContactRecord ||--o{ FollowUpRecord : "follow-ups"
    InteractionRecord |o--o{ FollowUpRecord : "raised in"
    ContactRecord ||--o{ ContactSourceRecord : "imported from"
    SourceConnectionRecord ||--o{ ContactSourceRecord : "provider"
    ContactRecord ||--o{ SignalRecord : "reasons to reach out"
    GroupRecord |o--o{ SmartViewRecord : "filtered by"

    ContactRecord {
        TEXT id PK
        TEXT name
        TEXT role
        TEXT company
        TEXT cadence "own cadence, overrides groups"
        INTEGER dueOverride "set by snooze or Next reminder"
        INTEGER createdOn
    }
    PhoneNumberRecord {
        TEXT contactId PK
        INTEGER position PK "the user's order"
        TEXT label "mobile, work, or the user's own"
        TEXT number "as written"
        TEXT digits "digits only, for matching"
    }
    EmailAddressRecord {
        TEXT contactId PK
        INTEGER position PK
        TEXT label
        TEXT address "matched ignoring case"
    }
    InteractionRecord {
        TEXT id PK
        TEXT type
        INTEGER date
        TEXT note
        TEXT origin "MANUAL, CALENDAR or GMAIL"
        TEXT externalId UK "calendar event id"
    }
    GroupRecord {
        TEXT id PK
        TEXT name
        TEXT cadence
    }
    ContactSourceRecord {
        TEXT contactId PK
        TEXT provider PK
        TEXT externalId
        TEXT lastRole "used to detect job changes"
        TEXT lastCompany
    }
    SignalRecord {
        TEXT id PK
        TEXT type "BIRTHDAY, NEW_ROLE, MET_ANNIVERSARY"
        TEXT contactId
        TEXT externalKey UK
    }
    SmartViewRecord {
        TEXT id PK
        TEXT name
        TEXT groupId
        TEXT tag "one column per filter criterion"
    }
```

Three tables aren't drawn: `DismissedSignalRecord` (keys of dismissed reason cards and "Needs a note" rows),
`SettingRecord` (key/value flags, such as whether the default smart views were created) and the remaining columns
of the tables above.

## Data layer

`DexRepository` is the only class that writes app data, apart from `SourceSync`, which shares its database for
imports. Every write is a `suspend` function that runs on a background dispatcher and returns `Unit` or the new id.

```mermaid
classDiagram
    direction LR
    class DexRepository {
        +snapshot() Flow~Snapshot~
        +contact(id) Flow~Contact~
        +interactionsFor(contactId) Flow~List~
        +unnotedMeetings(from, to) Flow~List~
        +createContact(input) String
        +updateContact(id, input)
        +deleteContact(id)
        +logInteraction(input) String
        +markDone(contactId) DoneReceipt
        +undoDone(receipt)
        +snooze(contactId, due, days)
        +createGroup(...) String
        +saveSmartView(id, input) String
        +ensureDefaults()
    }
    class SourceSync {
        +importContacts(contacts) ImportResult
        +importCalendarEvents(events) ImportResult
        +importLinkedIn(csv) ImportResult
        +setConnected(provider, connected)
    }
    class SampleData {
        +load()
    }
    class Snapshot {
        +people List~ContactSummary~
        +groups List~PeopleGroup~
        +signals List~StoredSignal~
        +dismissed Set~String~
        +smartViews List~SmartView~
        +connections List~SourceConnection~
        +byId Map
    }
    class ContactSummary {
        +contact Contact
        +tags Set
        +groups List~PeopleGroup~
        +lastInteraction LocalDate
        +effectiveCadence Cadence
        +due LocalDate
    }
    class DexDatabase {
        <<generated>>
    }
    class DateProvider {
        <<interface>>
        +today() LocalDate
        +nowMillis() Long
        +todayFlow() Flow~LocalDate~
    }
    DexRepository --> DexDatabase
    DexRepository --> DateProvider
    DexRepository ..> Snapshot : emits
    Snapshot *-- ContactSummary
    SourceSync --> DexRepository : shares database
    SampleData --> DexRepository : writes through
    DexRepository ..> ContactInput : reads
    DexRepository ..> LogInput : reads
    DexRepository ..> SmartViewInput : reads
    SourceSync ..> ImportedContact : reads
    SourceSync ..> ImportedEvent : reads
```

The input types (`ContactInput`, `LogInput`, `SmartViewInput`, `ImportedContact`, `ImportedEvent`) are in
`data/Inputs.kt`. They use plain values such as epoch days so that Swift can build them without kotlinx-datetime.

### The snapshot

Most screens show derived facts about many contacts at once: who is due, their effective cadence, which groups they
are in. Rather than each view model querying tables, `DexRepository.snapshot()` combines SQLDelight's query flows
into one `Snapshot`, computing each contact's `ContactSummary` with `Cadences`. Any write to a watched table makes
SQLDelight re-run that query, and the snapshot is emitted again.

```mermaid
flowchart LR
    subgraph queries["SQLDelight query flows"]
        q1[contacts]
        q2[tags]
        q3[gift ideas]
        q4[groups + members]
        q5["last interaction<br/>per contact"]
        q6[contact sources]
        q7[signals]
        q8[dismissed keys]
        q9[smart views]
        q10[connections]
    end
    q1 & q2 & q3 & q4 & q5 & q6 --> people["ContactSummary per contact<br/>Cadences.effective + dueDate"]
    people & q7 & q8 & q9 & q10 --> snap[Snapshot]
    snap --> vms["view models<br/>(combine with todayFlow)"]
```

"Last interaction" skips calendar meetings that have no note yet, so an imported meeting only counts toward the
cadence once someone writes a note on it.

## Domain

Stateless `object`s, called from the data and presentation layers.

| Object | Job | Used by |
| --- | --- | --- |
| `Cadences` | Effective cadence (a contact's own, else the most frequent of its groups) and due dates | `DexRepository` |
| `People` | Due checks, People filters and search, row subtitles, smart view matching and descriptions | People, Groups, smart view models |
| `NoteAnalyzer` | Finds people mentioned in a note, job changes ("took the X offer at Y") and intro requests | `LogInteractionViewModel` |
| `Occasions` | Next birthday or anniversary, including 29 February | `TodayViewModel`, `People` |
| `DateText` | English date and "12 days overdue" style labels | view models, `People` |
| `LinkedInCsv` | Parses LinkedIn's `Connections.csv` export | `SourceSync` |
| `BusinessCardParser` | Turns OCR'd card lines into name, role, company, and every email address and phone number | `ContactEditorViewModel` |
| `DateProvider` | "Today", injectable so tests can fix the date | everything time-based |

## Presentation

Every screen model extends `ViewModel`, which owns a coroutine scope on the main dispatcher. `toState` turns a
flow into a `StateFlow` that only keeps its upstream running while something is collecting it (plus five seconds),
and `clear()` cancels the scope. Swift calls `clear()` when the screen goes away.

```mermaid
classDiagram
    class ViewModel {
        <<abstract>>
        #scope CoroutineScope
        #toState(initial) StateFlow
        #launch(block)
        +clear()
    }
    ViewModel <|-- AppViewModel
    ViewModel <|-- TodayViewModel
    ViewModel <|-- PeopleViewModel
    ViewModel <|-- ProfileViewModel
    ViewModel <|-- LogInteractionViewModel
    ViewModel <|-- GroupsViewModel
    ViewModel <|-- GroupDetailViewModel
    ViewModel <|-- SmartViewViewModel
    ViewModel <|-- ContactEditorViewModel

    class AppViewModel {
        +reminders StateFlow~List~PlannedReminder~~
        +start()
        +loadSampleData()
    }
    class TodayViewModel {
        +state StateFlow~TodayState~
        +markDone(contactId)
        +undo(contactId)
        +snooze(contactId)
        +dismissReason(key)
    }
    class PeopleViewModel {
        +state StateFlow~PeopleState~
        +setQuery(text)
        +setFilter(filter)
    }
    class ProfileViewModel {
        +state StateFlow~ProfileState~
        +toggleStar()
        +setCadence(cadence)
        +delete()
    }
    class LogInteractionViewModel {
        +state StateFlow~LogState~
        +setType / setNote / setDate / setNext
        +addFollowUp(text)
        +setRoleChangeAccepted(accepted)
        +save() Boolean
    }
    class GroupsViewModel {
        +state StateFlow~GroupsState~
        +createGroup(name, cadence)
        +saveSmartView(id, input)
    }
    class GroupDetailViewModel {
        +state StateFlow~GroupDetailState~
        +addMembers(ids)
        +removeMember(id)
    }
    class SmartViewViewModel {
        +state StateFlow~SmartViewState~
        +input() SmartViewInput
    }
    class ContactEditorViewModel {
        +groups StateFlow~List~GroupOption~~
        +load(contactId) ContactInput
        +save(contactId, input) String
        +fromBusinessCard(lines) ContactInput
    }
```

Each `…State` class in `presentation/UiModels.kt` is ready to display: strings are already formatted (for example
"12 days overdue · Every month"), so the SwiftUI views contain no business logic. Actions that the UI needs to wait
for (saving, deleting) are `suspend` functions; fire-and-forget actions launch in the view model's scope.

A screen's state is always derived from `repository.snapshot()` and `dates.todayFlow()`, plus any local input such
as a search query or the Log sheet's draft:

```mermaid
sequenceDiagram
    participant UI as SwiftUI view
    participant VM as LogInteractionViewModel
    participant Repo as DexRepository
    participant DB as DexDatabase
    participant Other as TodayViewModel
    UI->>VM: setNote(text)
    VM->>VM: draft updated, NoteAnalyzer runs
    VM-->>UI: new LogState (suggestions, role change)
    UI->>VM: save()
    VM->>Repo: logInteraction(LogInput)
    Repo->>DB: insert interaction, participants, follow-ups, next reminder (one transaction)
    DB-->>Repo: query flows re-run
    Repo-->>Other: new Snapshot
    Other-->>UI: new TodayState (contact no longer due)
```
