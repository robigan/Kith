# Software Requirements Specification: Personal CRM for iPhone

| | |
|---|---|
| **Project** | TheRealDex (working product name in design: **Kith**) |
| **Platform** | iOS (iPhone), Kotlin Multiplatform shared logic + SwiftUI app shell |
| **Source design** | Claude Design document "Kith — iOS Personal CRM" (boards: Today, People, Contact profile, Log interaction, Groups & smart views) |
| **Status** | Draft v0.1 |
| **Date** | 2026-11-09 |

---

## 1. Introduction

### 1.1 Purpose
This document specifies the functional, UI and non-functional requirements for a personal relationship manager ("personal CRM") for iPhone. It is derived from the five-screen interactive design and its accompanying notes (Core model, Motion spec). It is intended for developers, designers and testers of the app.

### 1.2 Scope
The app helps a single user keep in touch with the people who matter to them. It:

- stores rich, private notes about contacts (how we met, family, birthdays, gift ideas, work history);
- assigns each contact or group a **keep-in-touch cadence** and surfaces who is due;
- lets the user quickly **log interactions** (coffee, call, meeting, message, event), which resets the cadence;
- generates **reasons to reach out** from signals (birthdays, job changes, met-anniversaries, un-noted calendar meetings);
- organizes people into **groups** and **smart views** (saved filters);
- imports and enriches data from **sources**: iPhone Contacts, LinkedIn, Gmail and Google Calendar.

Out of scope for this version: multi-user/shared CRMs, sales pipelines, iPad/Mac-specific layouts, Android UI (the shared-logic module may make this possible later).

### 1.3 Definitions

| Term | Meaning |
|---|---|
| **Contact** | A person record in the app. |
| **Interaction** | A logged touchpoint with one or more contacts (type, date, people, note). |
| **Cadence** | Desired interval between interactions with a contact (1 week to 1 year, or never). |
| **Due date** | Last interaction date + cadence. |
| **Overdue** | Today is after the due date. |
| **Signal** | An external or derived event that suggests reaching out (birthday, title change, anniversary, calendar meeting without a note). |
| **Group** | A user-defined, manually curated set of contacts with its own default cadence. |
| **Smart view** | A saved filter over tags, groups, last contact, location or source. |
| **Source** | A connected data provider (iPhone Contacts, LinkedIn, Gmail, Google Calendar). |

### 1.4 Conventions
Requirements use IDs: `FR-xxx` for functional requirements (what the app does), `UI-xxx` for UI requirements (how screens present it) and `NFR-xxx` for non-functional requirements. A UI requirement shares its number with the functional requirement it presents where there is one (UI-015 presents FR-015). Requirements use **SHALL** (mandatory), **SHOULD** (recommended) and **MAY** (optional). Items marked *(inferred)* are not explicit in the design but are needed for a coherent product; they need confirmation (see §9). Items marked *(planned)* are specified but not built yet.

---

## 2. Overall description

### 2.1 Product perspective
A standalone iPhone app. Business logic (data model, cadence computation, signal generation, filtering) lives in the Kotlin Multiplatform `sharedLogic` module; UI is native SwiftUI in `iosApp`.

### 2.2 User
A single individual who maintains personal and professional relationships (friends, family, colleagues, founders, mentors). They are a fluent iOS user and expect native iOS conventions, haptics and accessibility support.

### 2.3 Navigation structure
A bottom **tab bar** with three tabs:

1. **Today**: what needs attention now.
2. **People**: the full contact directory.
3. **Groups**: groups, smart views and data sources.

The **Contact profile** opens by pushing it onto the navigation stack from any list. **Log interaction** is a modal **sheet**.

### 2.4 Constraints
- C-1: Targets iPhone with iOS conventions (navigation stacks, sheets with detents, swipe actions, SF Pro system font).
- C-2: Shared logic SHALL be written in Kotlin (commonMain) and exposed to Swift.
- C-3: Third-party integrations (LinkedIn, Gmail, Google Calendar) are subject to those providers' API terms and availability.

---

## 3. Data model

### 3.1 Contact
| Field | Notes |
|---|---|
| id | Stable identifier |
| name | Display name; initials derived for avatar |
| avatar color | One of the palette tints (peach, sage, sky, lilac, sand, rose) |
| photo | Optional *(inferred)* |
| role / company | e.g. "Product Lead at Fernwood" |
| location | e.g. "London" |
| how we met | Free text, may reference another contact ("via Leo Brandt") |
| family | Free text / related people (partner, siblings, children) |
| birthday | Day + month, optional year |
| important dates | Additional named dates |
| gift ideas | List of free-text items |
| work history | Ordered list of employers with years |
| phone numbers | Zero or more, in the user's order. Each has a label (mobile, home, work, other, or a custom label) and a number *(planned: multiple)* |
| email addresses | Zero or more, in the user's order. Each has a label (home, work, other, or a custom label) and an address *(planned: multiple)* |
| tags | e.g. work, family |
| starred | Boolean |
| groups | Many-to-many with Group |
| cadence | Optional override (else inherited from group) |
| sources | Which sources contributed data (Contacts, LinkedIn, Gmail, Calendar) and per-source stats (e.g. "14 threads", "6 events") |

### 3.2 Interaction
| Field | Notes |
|---|---|
| id | |
| type | Coffee, Call, Meeting, Message, Event. Timeline also shows Email and Note entries |
| date | Default today |
| participants | One or more contacts |
| note | Free text; may be dictated |
| mentions | Contacts detected in the note text |
| follow-ups | Zero or more action items (e.g. "Intro Priya → Ada Lindqvist") |
| origin | Manual, or imported (Gmail thread, Calendar event) |

### 3.3 Group
name, member contacts, default cadence (weekly, 2 weeks, monthly, quarterly, …), and derived counts (members, due).

### 3.4 Smart view
name, icon code/colour, filter predicate over: tags, groups, last-contact age, location, source, birthday window, recent job change, how-we-met context.

### 3.5 Signal / Reason to reach out
type (birthday, new role, met-anniversary, calendar meeting needs note), subject contact(s), date, descriptive text, optional linked data (gift idea, calendar event).

### 3.6 Source connection
provider, connected state, last-sync time, status text.

---

## 4. Functional requirements

What the app does, independent of how it is presented. Screen layout, controls, gestures and wording are in §5.

### 4.1 Cadence and reminders (core)
- **FR-001** The user SHALL be able to set a keep-in-touch cadence per contact and per group, ranging from 1 week to 1 year, or "Never".
- **FR-002** A contact's effective cadence SHALL be its own cadence if set, else its group's cadence. *(inferred: precedence when the contact belongs to several groups, e.g. shortest wins, needs confirmation.)*
- **FR-003** Due date SHALL be computed as last interaction date + effective cadence.
- **FR-004** Logging an interaction with a contact SHALL reset that contact's cadence (the new last-interaction date becomes the interaction's date).
- **FR-005** The system SHALL describe due status in relative language: "N days overdue", "Due today", "Due tomorrow", "Due <weekday>".
- **FR-006** The system SHALL deliver a local notification on a contact's reminder date *(inferred from "Kith will remind you on …")*.

### 4.2 Today
- **FR-012** The keep-in-touch list SHALL contain the contacts that are due or overdue, and those due within the next few days, each with its due status and effective cadence.
- **FR-013** The system SHALL count the keep-in-touch items that are still open (not marked done).
- **FR-014** The user SHALL be able to mark a keep-in-touch item done, and undo it. A done item SHALL report when the contact is next due (one cadence from now).
- **FR-015** The user SHALL be able to snooze a keep-in-touch item, which moves its due date forward 1 week.
- **FR-016** Marking an item done SHALL record a lightweight interaction and reset the cadence *(inferred: whether it opens the Log sheet or logs silently needs confirmation)*.
- **FR-018** The system SHALL list reasons to reach out, generated from signals (see §4.7). A birthday reason SHALL include a saved gift idea when one exists.
- **FR-019** For a past calendar meeting with a known contact and no logged note, the system SHALL offer a "Needs a note" item. Acting on it SHALL start logging an interaction prefilled from the meeting.

### 4.3 People
- **FR-021** Search SHALL be full-text across names, companies and interaction notes.
- **FR-022** The directory SHALL be filterable by **All, Due, Starred, Family, Work**, with a count for each filter. Exactly one filter is active at a time.
- **FR-023** The directory SHALL be sorted alphabetically and sectioned by first letter, with names that don't start with a letter under "#".
- **FR-024** Each contact SHALL have a directory subtitle (role/company, relationship, or a contextual hint like "Birthday Thursday") and a flag saying whether it is due.
- **FR-026** **Scan business card** SHALL capture a card with the camera, extract name/role/company and every phone number and email address on the card via on-device OCR, and present a prefilled new-contact form *(behavior inferred; planned: more than one phone number or email address)*.

### 4.4 Contact profile
- **FR-031** From a contact, the user SHALL be able to message, call or email them by handing off to the system apps, and to log an interaction with the contact preselected.
- **FR-038** When a contact has more than one phone number (for message or call) or more than one email address (for email), the user SHALL choose which one to use. With exactly one, the system SHALL use it directly. With none, the action is unavailable. *(planned)*
- **FR-032** For each contact the system SHALL provide its effective cadence, its last interaction (type and date), its due status, and the days elapsed against the cadence length.
- **FR-034** A contact's timeline SHALL list its interactions in reverse-chronological order, including imported emails and notes.

### 4.5 Logging interactions
- **FR-041** An interaction SHALL have one of the types **Coffee, Call, Meeting, Message, Event**. Coffee is the default.
- **FR-042** An interaction SHALL have one or more participants. Logging SHALL apply to every participant.
- **FR-043** The date SHALL default to today and be editable.
- **FR-044** The note SHALL be free text, and the user SHALL be able to dictate it (speech-to-text).
- **FR-045** **Mention detection**: the system SHALL detect known contacts named in the note. It SHOULD detect facts implying updates, such as a new role, and offer to update the contact.
- **FR-046** **Next reminder**: the user SHALL choose **2 weeks, 1 month, 3 months** or **Never**, defaulting to the contact's cadence. "Never" turns reminders off for that contact.
- **FR-047** The user SHALL be able to add optional follow-up tasks with text. The system SHOULD suggest them from the note (e.g. "Intro Priya → Ada Lindqvist").
- **FR-048** Saving SHALL persist the interaction, reset cadence(s) per FR-004 and schedule the next reminder.

### 4.6 Groups and smart views
- **FR-052** The user SHALL be able to create groups, see a group's members, and edit its name, members and cadence.
- **FR-053** Each smart view SHALL have a live count of the contacts it matches (e.g. "Not talked in 90+ days", "Birthdays this month", "Changed jobs recently", "Lives in London", "Met at conferences").
- **FR-054** The user SHALL be able to create, edit and delete smart views as saved filters over tags, groups, last contact, location or source.
- **FR-055** The user SHALL be able to connect each source (iPhone Contacts, LinkedIn, Google Calendar, Gmail). The system SHALL track each source's connection state and last sync time.

### 4.7 Sources and signals
- **FR-060** **iPhone Contacts**: import contacts with user permission, including every phone number and email address with its label. Keep them in sync. *(planned: more than one phone number or email address, labels)*
- **FR-061** **LinkedIn**: import connections and detect role/company changes, producing "New role" signals.
- **FR-062** **Gmail**: associate email threads with contacts and show them in the timeline and source stats.
- **FR-063** **Google Calendar**: associate events with contacts. Create "Needs a note" signals for past meetings with no logged interaction.
- **FR-064** Signals SHALL also include upcoming birthdays (with gift ideas) and met-anniversaries (from "how we met" date).
- **FR-065** The user SHALL be able to disconnect a source. *(inferred: whether imported data is retained after disconnect needs confirmation.)*
- **FR-066** Data from multiple sources for the same person SHALL be merged into one contact, with duplicate detection *(inferred)*.
- **FR-067** Duplicate detection and association (calendar attendees, email threads) SHALL match on any of a contact's phone numbers or email addresses. Merging SHALL keep every phone number and email address from each source, dropping duplicates: email addresses compare case-insensitively, and phone numbers compare by digits only, ignoring spaces and punctuation. *(planned)*

### 4.8 Contact management
- **FR-070** Create, edit and delete contacts manually.
- **FR-071** Star/unstar a contact.
- **FR-072** Add/remove tags and group memberships.
- **FR-073** Add, edit, relabel, reorder and remove a contact's phone numbers and email addresses. *(planned)*

---

## 5. UI requirements

How each screen presents the functional requirements in §4: layout, controls, gestures and wording. Navigation between screens is in §2.3. Motion, accessibility and visual design are in §6.

### 5.1 Today tab
- **UI-010** The Today screen SHALL show the current date (e.g. "Monday, 9 November") and the title "Today".
- **UI-011** It SHALL provide an **Add contact** action.
- **UI-012** **Keep in touch** section: each row shows avatar, name, status (colored by urgency; overdue/today in accent orange) and cadence.
- **UI-013** The section header SHALL show the count of open items ("4 due") or "All caught up" when none remain.
- **UI-014** Each row SHALL have a toggle button to mark done or undo. When done, the row shows "Logged · next in <cadence>".
- **UI-015** Swiping a row **right** SHALL mark it **Done**. Swiping **left** SHALL **snooze** it.
- **UI-017** A helper caption SHALL explain the gestures: "Swipe right to mark done, left to snooze. Logging an interaction resets the cadence."
- **UI-018** **Reasons to reach out** section: signal cards, each with a label (e.g. "Birthday · Thursday", "New role · LinkedIn", "Met 1 year ago"), the contact avatar and a sentence. Birthday cards show the gift idea when there is one.
- **UI-019** **Needs a note · From Calendar** card: shows the meeting's date, title, location and duration, with an **Add note** action that opens the Log interaction sheet.

### 5.2 People tab
- **UI-020** Title "People", with **Scan business card** and **Add contact** actions.
- **UI-021** A search field with the placeholder "Names, companies, notes".
- **UI-022** Filters SHALL appear as chips showing their counts. Selecting a chip filters the list.
- **UI-023** An A–Z (+ #) section index SHALL run along the trailing edge.
- **UI-024** Each row SHALL show avatar, name and subtitle, plus a **Due** badge when the contact is due.
- **UI-025** Tapping a row SHALL open the Contact profile.

### 5.3 Contact profile
- **UI-030** Header: large avatar, name, "role at company · location", and group/tag chips (e.g. "Close friends", "Product people", "London").
- **UI-031** Quick actions: **Message, Call, Email, Log**. **Log** opens the Log interaction sheet.
- **UI-032** **Keep in touch** card: shows the cadence ("Every month") with a **Change** action, the last interaction ("Last: coffee, 28 Sep"), the overdue/due status, and a progress meter of elapsed vs. cadence days (accessible label e.g. "42 of 30 days elapsed, 12 days overdue").
- **UI-033** Segmented control with **Timeline** and **About**.
- **UI-034** **Timeline**: each interaction shows a type badge (CAF, CALL, MAIL, EVT, NOTE), title, date and note.
- **UI-035** **About**: labeled facts: How we met, Birthday, Family, Gift ideas, Work history, and each phone number and email address under its own label (e.g. "mobile", "work"). Tapping a phone number or email address SHALL start a call or email to it. *(planned: multiple, tap to call or email)*
- **UI-036** **Synced from** section listing contributing sources with stats (e.g. "Gmail · 14 threads", "Calendar · 6 events").
- **UI-037** Navigation bar: back to People, **Star** toggle, **Edit** (opens the editable form for all contact fields).
- **UI-038** When a quick action needs a choice (FR-038), it SHALL present a menu listing each phone number or email address with its label (e.g. "mobile · +44 7700 900123"). *(planned)*

### 5.4 Log interaction sheet
- **UI-040** Presented as a sheet with **Cancel** and **Save**. Save dismisses the sheet once the interaction is saved.
- **UI-041** Type selector: **Coffee (CAF), Call, Meeting (MTG), Message (MSG), Event (EVT)**.
- **UI-042** **With**: the participants, with an **Add person** action.
- **UI-044** **Note**: a multi-line field with a **Dictate note** button.
- **UI-045** Detected mentions are shown (e.g. "Mentions: Ada Lindqvist"), as is a detected update offer ("new role detected").
- **UI-046** **Next reminder** selector: **2 wks, 1 mo, 3 mo, Never**, with a confirmation line: "Kith will remind you on <date>." or "Reminders are off for <name>."
- **UI-047** **Add a follow-up**: the suggested follow-up text with an **Add** action.

### 5.5 Groups tab
- **UI-050** Title "Groups" with a **New group** action.
- **UI-051** Group list: each row shows up to three member avatars, name, "N people · <cadence>", and an "N due" badge when any members are due.
- **UI-052** Tapping a group SHALL open a detail screen showing its members, where its name, members and cadence can be edited *(detail screen inferred)*.
- **UI-053** **Smart views** section: rows with an icon code, label and live count.
- **UI-055** **Sources** section: each source shows its status ("Synced", "Synced · 2 h ago") or a **Connect** button when disconnected.

### 5.6 Add / Edit contact
- **UI-073** Phone numbers and email addresses SHALL each appear as a list of rows with a label picker and a value field, an **Add phone** / **Add email** action, swipe or button to delete, and drag to reorder. *(planned)*

---

## 6. Non-functional requirements

### 6.1 Interaction and motion
- **NFR-001** Default spring for push/pop, tab switch and segment change: damping 1.0, response 0.35 s (no overshoot).
- **NFR-002** Sheets: damping 0.8, response 0.3 s, bouncing only after a flick. On release, the target detent SHALL be chosen by projecting release velocity (deceleration rate 0.998). Rubber-band past the top detent.
- **NFR-003** Swipe actions on Today rows: 10 px hysteresis before tracking, 1:1 finger tracking, and a `.success` haptic fired on commit in the same frame as the check fill.
- **NFR-004** Press feedback on touch-down: scale to 0.97 over 100 ms.

### 6.2 Accessibility
- **NFR-010** With **Reduce Motion** enabled, all transitions SHALL become cross-fades.
- **NFR-011** With **Reduce Transparency** enabled, the tab bar and sheets SHALL render with solid backgrounds.
- **NFR-012** All icon-only controls SHALL have VoiceOver labels (e.g. "Add contact", "Scan business card", "Dictate note", "Mark <name> as done" / "Undo, <name>").
- **NFR-013** Progress indicators SHALL expose a textual value (see UI-032).
- **NFR-014** Swipe actions SHALL also be reachable via VoiceOver custom actions *(inferred)*.
- **NFR-015** Text SHALL support Dynamic Type.

### 6.3 Visual design
- **NFR-020** Typography: system font (SF Pro).
- **NFR-021** Palette: near-black text `#111114`, secondary text `#3A3A40` / `#5E5E66`, grouped background `#F2F2F7`, white cards, accent `#B8461B` (urgent/overdue and primary actions).
- **NFR-022** Avatar/badge tints (background / foreground): peach `#FCE3D6/#8A3A12`, sage `#DDEFE3/#1F5E3B`, sky `#DCE8FA/#1E4E8C`, lilac `#E9E1F8/#5B3A99`, sand `#F3EBD6/#6B5317`, rose `#F8DDE4/#8E2D4B`.
- **NFR-023** Interaction types SHALL have consistent tint + code: coffee→peach/CAF, call→sage/CALL, email→sky/MAIL, event→lilac/EVT, note→sand/NOTE.
- **NFR-024** Dark Mode SHALL be supported with this palette: black grouped background `#000000`, cards `#1C1C1E`, text `#FFFFFF`, secondary text `#AEAEB2` / `#98989F`, separators `rgba(84,84,88,0.65)`, accent `#F0875A` with soft accent fill `#3D2015`, success `#30D158`, unchecked ring `#636366`. Sheets SHALL be `#1C1C1E` with cards `#2C2C2E` on them: elevated layers get lighter rather than shadowed. Filled accent, success and selected controls SHALL use dark text `#1C1C1E`. Under Reduce Transparency the glass tab bar SHALL become solid `#1C1C1E`.
- **NFR-025** Dark Mode avatar/badge tints SHALL invert to a deep fill with light ink (background / foreground): peach `#4A2416/#FFB892`, sage `#173A27/#8EE0AE`, sky `#16304F/#9CC3FF`, lilac `#2F2350/#C9B2FF`, sand `#3A3016/#E6CF8E`, rose `#4A1C2A/#FFA9C0`.

### 6.4 Privacy and security
- **NFR-030** All personal data SHALL be stored on-device by default. Any cloud sync SHALL be opt-in *(inferred)*.
- **NFR-031** Third-party OAuth tokens SHALL be stored in the iOS Keychain.
- **NFR-032** The app SHALL request Contacts, Camera, Microphone/Speech, and Notification permissions only when the related feature is first used, with clear purpose strings.
- **NFR-033** Speech recognition and business-card OCR SHOULD run on-device.

### 6.5 Performance
- **NFR-040** Search results SHALL update while typing, within 100 ms for up to 5,000 contacts *(target inferred)*.
- **NFR-041** Today screen SHALL render from local data without waiting for network sync.
- **NFR-042** Source sync SHALL run in the background and never block UI.

### 6.6 Localization
- **NFR-050** Dates SHALL be formatted per user locale (design uses en-GB style: "Monday, 9 November", "Fri 6 Nov").

---

## 7. Screen inventory

| Screen | Type | Entry points |
|---|---|---|
| Today | Tab root | Tab bar |
| People | Tab root | Tab bar |
| Groups & smart views | Tab root | Tab bar |
| Contact profile | Pushed | People row, Today row, signal card, group detail |
| Log interaction | Sheet | Profile "Log", "Add note" on calendar card, Today row *(inferred)* |
| Add / Edit contact | Sheet or push *(not designed)* | Add contact, Edit, card scan |
| Scan business card | Full-screen camera *(not designed)* | People |
| Group detail / editor | Pushed *(not designed)* | Groups row, New group |
| Smart view results / editor | Pushed *(not designed)* | Smart view row |
| Source connect flow | System auth / OAuth *(not designed)* | Connect |

---

## 8. Sample acceptance scenarios

1. **Overdue contact**: Given Priya's cadence is monthly and the last interaction was 28 Sep, when today is 9 Nov, then Today lists Priya as "12 days overdue" in accent color, and her profile meter shows 42 of 30 days elapsed.
2. **Swipe done**: Given Sam is "Due today", when the user swipes his row right past the threshold, then a success haptic fires, the row shows "Logged · next in 2 weeks", and the "due" count decrements.
3. **Snooze**: When the user swipes Jules's row left, then his due date moves forward 1 week and he leaves the due list until then.
4. **Log with reminder**: Given the Log sheet for Priya with "1 mo" selected on Fri 6 Nov, when Save is tapped, then a Coffee interaction is stored, the cadence is reset, and a reminder is scheduled for Sun 6 Dec.
5. **Reminders off**: When "Never" is selected, the sheet shows "Reminders are off for Priya." and no reminder is scheduled.
6. **Filter**: When the People "Starred" chip is tapped, only starred contacts are listed and the chip shows the count.
7. **All caught up**: When every Keep-in-touch row is marked done, the header reads "All caught up".

---

## 9. Open questions

1. Product name: "Kith" (design) vs. "TheRealDex" (repo)?
2. Contact in multiple groups with different cadences: which cadence wins?
3. Does marking done from Today log a silent interaction, or open the Log sheet?
4. Is snooze duration configurable, or fixed at 1 week?
5. Which "Due" window does Today show (overdue + next N days)?
6. LinkedIn integration: the public API is heavily restricted, so which mechanism should we use (official API, data export import, manual)?
7. Is iCloud sync or backup in scope for v1?
8. Should follow-ups become reminders/tasks with due dates, and where do they appear?
9. Retention of source-imported data after disconnecting a source.
10. iPad support for v1?
