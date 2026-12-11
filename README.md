# Project Manager (ManagerProject)

A Kanban-style task manager for Android, built with Kotlin and Jetpack Compose for the
Mobile Applications course. Work is organised in **boards → columns → cards**: every board
starts with **To Do**, **In Progress** and **Done** columns, and cards can hold a description,
priority, due date and a photo taken with the camera.

All data stays on the device (Room + DataStore); the app works fully offline.

---

**Clickable prototype (Penpot, view-only):**
[open the prototype](https://design.penpot.app/?screen=viewer&file-id=91105550-651e-80c4-8009-14c52e2734bb&page-id=91105550-651e-80c4-8009-14c52e2734bc&section=interactions&index=0&share-id=a7dafb7b-ad4d-47aa-9cfd-17fbfa2b511e)

---

## Features

| Area | What the app does |
|---|---|
| **Boards** | Create, rename, delete and search boards. Each board shows its card count and a progress bar (cards in Done / all cards). |
| **Board** | Columns side by side with their cards, coloured by status (To Do red, In Progress purple, Done green). Add and delete columns. |
| **Cards** | Add / edit with validation, column, due date (Material 3 date picker), priority and photo. Card detail with *Move to…*, *Mark done*, edit and delete. |
| **Undo** | Deleting a card shows a snackbar with **Undo**; shaking the phone does the same. |
| **Camera** | CameraX preview, capture, review (*Retake* / *Use photo*), flash and front/back camera. Runtime permission with an explanation screen when it is denied. |
| **Sensors** | **Accelerometer**: shake to undo the last delete (sensitivity set in Settings). **Ambient light sensor**: *Auto* theme switches to dark below 20 lx and back to light above 50 lx (hysteresis). |
| **Background work** | **WorkManager**: daily check at 9:00 for cards due today/tomorrow with a notification that opens the card (deep link); weekly cleanup of old archived cards and unused photo files. |
| **Settings** | Theme (System / Light / Dark / Auto), shake on/off and sensitivity, reminders on/off, *Check now*, *Clean up*, show the onboarding again. Stored with DataStore. |
| **Onboarding** | Four swipeable welcome pages, shown only on the first launch. |
| **Adaptive UI** | Portrait and landscape layouts for every screen, light and dark theme, Material 3 window size classes. |

## Screens

1. **Onboarding** – first launch only
2. **Boards** – home screen
3. **Board** – columns and cards
4. **Card detail**
5. **Add / Edit card**
6. **Camera**
7. **Settings**

## Architecture

The app follows the architecture recommended by Android (UI layer → data layer) with
unidirectional data flow.

```
 Compose screens  ──events──▶  ViewModels  ──calls──▶  TaskRepository (interface)
       ▲                           │                         │
       └──── StateFlow<UiState> ◀──┘                 OfflineTaskRepository
                                                             │
                                               Room: BoardDao · ColumnDao · CardDao
                                                             │
                                                     SQLite (manager_project.db)

 DataStore (settings) · CameraX · SensorManager · WorkManager (workers read the repository)
```

- **UI**: Jetpack Compose + Material 3. Screens are stateless `…Content` composables fed by
  a `…Screen` wrapper that collects the ViewModel state with `collectAsStateWithLifecycle()`.
- **State**: each screen has a ViewModel exposing one `StateFlow<UiState>`, built with
  `combine` / `flatMapLatest` from Room flows and `stateIn(WhileSubscribed(5000))`.
  One-off events (e.g. *Saved*) use a `Channel`.
- **Navigation**: Navigation Compose with string routes that only carry IDs
  (`board/{boardId}`, `card/{cardId}`, `edit?boardId=…&columnId=…&cardId=…`).
  The camera returns the photo path through `savedStateHandle`.
  The notification opens `managerproject://card/{cardId}`.
- **Data**: Room with three tables (`boards`, `board_columns`, `cards`) linked by foreign keys
  with `ON DELETE CASCADE`; the schema is exported to `app/schemas`. Photos are JPEG files in
  the app's private storage; the database stores only their path.
- **Dependency injection**: a small manual container (`AppContainer`) created in
  `ManagerApplication` and passed to ViewModels by `AppViewModelProvider.Factory`.

### Package structure

```
com.example.managerproject
├── data
│   ├── local          Room database, entities, DAOs, type converters, sample data
│   ├── model          TaskStatus
│   ├── photos         PhotoStorage (photo files in app storage)
│   ├── preferences    DataStore settings
│   ├── repository     TaskRepository + OfflineTaskRepository
│   └── undo           UndoDeleteManager
├── sensors            ShakeDetector (accelerometer), AmbientLight (light sensor)
├── work               WorkManager workers, scheduler, notifications
└── ui
    ├── adaptive       window size class helpers
    ├── boards · board · cardedit · carddetail · camera · settings · onboarding
    ├── components     shared composables and formatters
    ├── navigation     routes and NavHost
    └── theme          colours, status colours, typography, shapes
```

## Tech stack

| | Version |
|---|---|
| Kotlin / Android Gradle Plugin | 2.2.10 / 9.5.2 |
| Compose BOM / Material 3 | 2026.02.01 |
| Navigation Compose | 2.9.0 |
| Lifecycle (ViewModel, runtime-compose) | 2.9.1 |
| Room (with KSP) | 2.8.4 |
| DataStore Preferences | 1.1.7 |
| CameraX | 1.4.2 |
| WorkManager | 2.10.2 |
| Coil (image loading) | 2.7.0 |

`minSdk 24` (Android 7.0), `targetSdk 37`.

## Build and run

1. Open the project folder in **Android Studio** (a recent version with AGP 9.5 support).
2. Let Gradle sync, then run the **app** configuration on an emulator or a phone.

From a terminal:

```powershell
./gradlew assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

On the first launch the database is filled with a sample board (*University project*) so
the app is not empty.

### Trying the hardware features on the emulator

- **Camera**: the emulator's virtual scene is used as the back camera.
- **Shake**: `adb emu sensor set acceleration 30:5:9.8`, then `adb emu sensor set acceleration 0:9.81:0`
  (or *Extended controls → Virtual sensors*).
- **Light sensor** (Settings → Theme → *Auto*): `adb emu sensor set light 5` (dark) and
  `adb emu sensor set light 300` (light).
- **Reminders**: give a card a due date of tomorrow, then Settings → *Check now*.
  The scheduled jobs are visible in *App Inspection → Background Task Inspector*.

## Permissions

| Permission | Why | When it is asked |
|---|---|---|
| `CAMERA` | Take photos for cards | When the Camera screen opens |
| `POST_NOTIFICATIONS` (Android 13+) | Due-date reminders | When reminders are switched on in Settings |

The camera is declared with `required="false"`, so the app also installs on devices without one.

## Tests

**Unit tests** (`app/src/test`, 32 tests, run on the JVM):

```powershell
./gradlew testDebugUnitTest
```

They cover the shake detector, the light-sensor theme logic with hysteresis, input
validation, the Boards and Card edit ViewModels (with an in-memory fake repository),
the undo manager and the WorkManager scheduling maths.

**Instrumented tests** (`app/src/androidTest`, 12 tests, need an emulator or device):

- `TaskRepositoryTest` – Room CRUD, cascade delete, search, due-date and cleanup queries
  on an in-memory database.
- `AppUiTest` – Compose UI tests: create a board through the dialog, card form validation
  and saving, mark done and delete on the card detail screen.

Run them from Android Studio (right-click `app/src/androidTest/java` → *Run*), or:

```powershell
./gradlew connectedDebugAndroidTest
```

Note: the Gradle task uninstalls the app after the run, which also removes its data.

## Author

Developed by Borys Moskalenko for the Mobile Applications assignment.
