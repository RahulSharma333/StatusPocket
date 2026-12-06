# Status Pocket

Android app to save photo and video statuses the user has already viewed, plus a small photo editor and tools.
Kotlin, Jetpack Compose, Material 3. Min SDK 26, target SDK 36.

## Features

- Statuses: Images / Videos / Saved tabs, WhatsApp and WA Business folders, save and share, swipe viewer
- Photo editor: 9:16 crop, resize, compress to a file size, rotate, background removal (ML Kit, on device)
- Tools: Direct Chat, Cleaner for saved statuses
- Light, dark and wallpaper-colour themes; English and Hindi

## Project layout

```
app/src/main/java/com/rahulsharma/statuspocket/
  data/         StatusRepository (status folder, MediaStore save/list/delete), AppSettings
  models/       Status, StatusType, StatusSource
  viewmodels/   StatusViewModel, EditorViewModel
  ui/screens/   Home (statuses), StatusDetail (viewer), Editor, Tools, Settings, Main (bottom nav)
  ui/components shared UI (empty states, toasts, storage permission)
  ui/theme/     colours, typography, shapes
  utils/        ImageEditorUtils
store/          Play Store icon, feature graphic, listing text
```

## Build

- Debug: open in Android Studio and Run, or `./gradlew assembleDebug`
- Unit tests: `./gradlew testDebugUnitTest`
- Release: see [RELEASE.md](RELEASE.md) (signing key, AAB, Play Console checklist)

## Privacy

See [PRIVACY_POLICY.md](PRIVACY_POLICY.md). Statuses and photos never leave the device.

Status Pocket is not affiliated with WhatsApp LLC or Meta Platforms, Inc.
