# iosApp

The SwiftUI app. It draws the screens and talks to the device (Contacts, Calendar, camera, speech, notifications).
Everything else, including what each screen shows, comes from the Kotlin view models in
[sharedLogic](../sharedLogic/README.md), imported as the `SharedLogic` framework.

```
iosApp/
├── iOSApp.swift          App entry point: starts the shared module
├── Support/              Glue and shared UI: Screen, Router, theme, components, date helpers
├── Views/                One folder per screen
│   ├── RootView.swift    Tabs, app-wide sheets, reminder sync
│   ├── Today/  People/  Profile/  Log/  Groups/  Contact/
└── Services/             Device integrations: importers, dictation, notifications
```

The app icon's light, dark and tinted variants are drawn as SVGs in `AppIconSource/` and exported as 1024×1024
PNGs into `iosApp/Assets.xcassets/AppIcon.appiconset/`. The backgrounds are full-bleed squares because iOS applies
the rounded mask itself.

The Xcode project uses synchronized folders, so new Swift files are picked up without editing the project. A build
phase runs `./gradlew :sharedLogic:embedAndSignAppleFrameworkForXcode` to build the framework before Swift compiles.

## How Swift talks to Kotlin

Swift reaches the shared module through one object, `Dex.shared`, which hands out view models and the `SourceSync`
importer. SKIE, a compiler plugin in the Kotlin build, makes the Kotlin API feel native:

| Kotlin | Swift (via SKIE) |
| --- | --- |
| `StateFlow<T>` | `SkieSwiftStateFlow<T>`, an `AsyncSequence` with a current `value` |
| `suspend fun` | `async throws` function |
| `enum class Cadence` | Swift `enum` (`.monthly`, `.twoWeeks`), usable in `switch` |

### Screen

`Support/Screen.swift` is the bridge every view uses. It owns one Kotlin view model, copies its `StateFlow` into an
`@Observable` property so SwiftUI re-renders, and calls the view model's `clear()` when it is released.

```mermaid
classDiagram
    class Screen {
        <<@Observable, @MainActor>>
        +vm VM
        +state State
        -flow SkieSwiftStateFlow
        +init(vm, state)
        +run() async
        +deinit() calls vm.clear()
    }
    class ViewModel {
        <<Kotlin, abstract>>
        +clear()
    }
    class TodayViewModel {
        <<Kotlin>>
        +state StateFlow~TodayState~
    }
    class TodayView {
        <<SwiftUI View>>
        -screen Screen
    }
    ViewModel <|-- TodayViewModel
    Screen o-- ViewModel : vm
    TodayView *-- Screen : @State
    TodayView ..> TodayViewModel : actions via screen.vm
```

A view creates its `Screen` as `@State`, reads `screen.state`, calls actions on `screen.vm`, and starts collecting
with `.task { await screen.run() }`. Because collection is tied to the view's task, it stops when the view leaves
the screen, and the Kotlin flow's upstream stops five seconds later.

```mermaid
sequenceDiagram
    participant View as TodayView
    participant Screen as Screen (Swift)
    participant VM as TodayViewModel (Kotlin)
    participant Repo as DexRepository (Kotlin)
    View->>Screen: init(Dex.shared.today()) { $0.state }
    Screen->>VM: read state.value (initial render)
    View->>Screen: .task { await run() }
    loop for await value in flow
        VM-->>Screen: new TodayState
        Screen-->>View: state changed, body re-renders
    end
    View->>VM: screen.vm.markDone(contactId)
    VM->>Repo: markDone (background)
    Repo-->>VM: new Snapshot
    VM-->>Screen: new TodayState
    Note over View,Screen: view disappears: task cancelled, Screen released, vm.clear()
```

## Navigation

`RootView` holds a `TabView` with Today, People and Groups, each with its own `NavigationStack`. Two things make
navigation work across tabs:

- `Route` is a `Hashable` enum (`profile`, `group`, `smartView`). Lists push it with `NavigationLink(value:)`, and
  `routeDestinations()` maps each case to its view, so any tab can open a profile.
- `Router` is an `@Observable` object in the environment for modals that any screen can open: the Log interaction
  sheet, the contact editor and the business card scanner. `RootView` presents them.

```mermaid
flowchart TD
    app[iOSApp] -->|Dex.shared.start| root[RootView]
    root --> today[TodayView]
    root --> people[PeopleView]
    root --> groups[GroupsView]

    today -->|Route.profile| profile[ProfileView]
    people -->|Route.profile| profile
    groups -->|Route.group| groupDetail[GroupDetailView]
    groups -->|Route.smartView| smartView[SmartViewDetailView]
    groupDetail -->|Route.profile| profile
    smartView -->|Route.profile| profile

    subgraph router["Router (environment), presented by RootView"]
        log[LogInteractionView sheet]
        editor[ContactEditView sheet]
        scanner[BusinessCardScanner cover]
    end
    today -.->|logInteraction / editContact| router
    people -.->|logInteraction / editContact / scanningCard| router
    profile -.->|logInteraction / editContact| router
    scanner -.->|fromBusinessCard prefill| editor

    groups --> groupSheet[GroupSettingsSheet]
    groups --> smartEditor[SmartViewEditor]
    groupDetail --> picker[ContactPicker]
    log --> picker
```

## Screens and their view models

Each screen gets its view model from `Dex.shared`. Views with an id pass it in, so each profile or group gets its
own instance.

| View | View model | Notes |
| --- | --- | --- |
| `RootView` | `AppViewModel` | Creates default data on launch; feeds `reminders` to `ReminderScheduler` |
| `TodayView` | `TodayViewModel` | Swipe to mark done or snooze, reason cards, "Needs a note" rows |
| `PeopleView`, `ContactPicker` | `PeopleViewModel` | Search, filter chips, A–Z index |
| `ProfileView` | `ProfileViewModel(contactId)` | Keep-in-touch card, timeline, facts, follow-ups |
| `LogInteractionView` | `LogInteractionViewModel(contactIds, interactionId)` | Uses `Dictation` for the note |
| `GroupsView`, `SmartViewEditor` | `GroupsViewModel` | Also connects and syncs sources |
| `GroupDetailView` | `GroupDetailViewModel(groupId)` | |
| `SmartViewDetailView` | `SmartViewViewModel(viewId)` | |
| `ContactEditView` | `ContactEditorViewModel` | Plain form state in `ContactForm`, saved as a `ContactInput` |

## Services

Device APIs stay in Swift. Each service turns what iOS gives it into plain Kotlin inputs and hands them to
`SourceSync`, which matches people and writes the database.

```mermaid
flowchart LR
    subgraph iOS
        cn[Contacts<br/>CNContactStore]
        ek[Calendar<br/>EKEventStore]
        file[Files<br/>LinkedIn Connections.csv]
        cam[Camera<br/>VisionKit + Vision OCR]
        mic[Microphone<br/>SFSpeechRecognizer]
        un[UNUserNotificationCenter]
    end
    cn --> ci[ContactsImporter] -->|ImportedContact list| sync[SourceSync]
    ek --> cal["CalendarImporter<br/>(last 90 days)"] -->|ImportedEvent list| sync
    file -->|GroupsView fileImporter| sync
    cam --> scan[BusinessCardScanner] -->|text lines| edvm[ContactEditorViewModel.fromBusinessCard]
    mic --> dict[Dictation] -->|transcript| logvm[LogInteractionViewModel.setNote]
    appvm[AppViewModel.reminders] -->|PlannedReminder list| rs[ReminderScheduler] --> un
```

| Service | What it does |
| --- | --- |
| `ContactsImporter` | Reads names, emails, phones, job and birthday from Contacts |
| `CalendarImporter` | Reads past events with attendees from the last 90 days |
| `Dictation` | On-device speech-to-text for the Log interaction note |
| `ReminderScheduler` | Schedules a 9:00 notification on each contact's due date, up to 60 at a time, and only reschedules when the list changes |
| `BusinessCardScanner` (in `Views/Contact`) | Document camera plus text recognition, returning lines for the shared parser |

Privacy strings for each permission are in `Info.plist`.

## Support

| File | Contents |
| --- | --- |
| `Screen.swift` | Kotlin view model to SwiftUI bridge (above) |
| `Router.swift` | `Route`, `Router` and the navigation destinations |
| `Theme.swift` | `Palette` colour tokens with dark mode, `Tint` colours, `Motion` timings, `PressableStyle` |
| `Components.swift` | Shared views: avatars, chips, cards, person rows, `FlowLayout`, interaction type icons |
| `Dates.swift` | Converts between Kotlin epoch days and Foundation `Date` |

## Debug launch arguments

Debug builds accept `-seedSampleData YES` (loads the design's sample people into an empty database) and
`-initialTab people|groups`. Set them in the scheme's Run arguments or pass them to `simctl launch`.

## Differences from the spec

- **One phone number and one email address per contact.** The spec calls for any number of each, with labels
  (UI-035, UI-038, UI-073). `ContactsImporter` passes on only the first phone number and email address from each
  address-book card (FR-060), `ContactEditView` has a single Email and a single Phone field, the profile's quick
  actions open that one value directly, and the About tab's phone and email facts can't be tapped.
