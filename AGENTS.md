# scree

A plain black Android home screen in Kotlin and Compose Foundation. No Material components, no animations.
Runs on a Pixel 8 (Android 17). `make help` lists the commands, `make check` is the merge gate, `make run` installs on a
phone over adb.

| Path | Content |
|---|---|
| `Layout.kt` | The user's setup and its file format. Tested |
| `Find.kt` | Search, letters and the lean of the strip: pure functions. Tested |
| `ScreeApp.kt` | `Home`: the state, loading and saving |
| `Apps.kt`, `IconPack.kt`, `Widgets.kt`, `Services.kt` | What Android gives: apps, icons, widgets, notification counts, lock |
| `ui/Root.kt` | Which screen is open, and what is open over it |
| `ui/Strip.kt` | The right strip |
| `ui/Parts.kt` | Rows, menu, page, prompt, marks: use these for each new screen |

## Rules

- A layout file that old versions wrote must stay readable: raise `VERSION` in `Layout.kt` and convert.
- An unreadable layout file is moved aside, never written over, and its widgets are kept.
- `Widgets.HOST_ID` never changes: the system ties placed widgets to it.
- App keys are `package/class#userSerial`.
- An app row ends at the strip on every screen. The strip is the only free place for the double tap.
- `compileSdk` and the versions in `flake.nix` change together: the SDK in the Nix store is read-only.
- Screenshots of a real phone show its owner's apps. Use a layout with stock apps for the README.
