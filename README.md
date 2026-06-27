# UI Commenter (Compose)

An in-app, **debug-only** tool for any Jetpack Compose app. Tap any composable in
the running app, see it highlighted, type a comment, and copy a ready-to-paste
prompt describing that exact composable (source location, name, test tag,
ancestry) plus your comment. Paste it into a coding agent (Claude Code, Codex,
etc.) to drive a change against that composable.

This is the Compose port of the Flutter `ui_commenter` package. The capture
mechanism uses Compose's own tooling surface (the same composition data Android
Studio's Layout Inspector consumes).

## Install

Use a LeakCanary-style debug/release split so release builds link **nothing**:

```kotlin
dependencies {
    debugImplementation("io.github.royhcj:ui-commenter:0.1.0")
    releaseImplementation("io.github.royhcj:ui-commenter-noop:0.1.0")
}
```

The real artifact carries the overlay and the `ui-tooling-data` dependency; the
no-op artifact exposes the identical `UiCommenter` API whose body is just
`content()`.

## Usage

Wrap your top-level content once — **inside** your app's `MaterialTheme` if you
want the tool chrome to be able to read it:

```kotlin
setContent {
    AppTheme {
        UiCommenter(
            enabled = BuildConfig.DEBUG, // or your own debug-menu toggle
            config = UiCommenterConfig(appName = "Acme Android app"),
        ) {
            AppNavHost()
        }
    }
}
```

That is the only required host-app change. No annotation processors, no build
flags, no module conventions. A small draggable FAB toggles "select mode"; tap a
composable to add a comment; accumulate several; then **Copy Prompt** puts a
single combined prompt on the clipboard.

## Widget Inspector

The comment sheet's identity block has a ruler **inspect button** (top-right). It
opens a read-only **Widget Inspector** sheet for the currently selected
composable — a Compose take on Android Studio's Layout Inspector / Flutter
DevTools' Layout Explorer:

- a **box diagram** drawing the composable nested inside its nearest local
  parent, with the selected `w`/`h` and the per-side gaps;
- the **identity** (name, tag, path, file:line) and **geometry** (size, global
  offset, parent box, per-side gaps);
- the **modifiers** chain (`Modifier.*`) and the composable's **parameters**
  (`name → value`), with parameters left at their **default** badged and
  de-emphasized.

It is purely diagnostic: read-only, no prompt output, no change to the capture or
copy pipeline. The data is a snapshot frozen at selection time, so it never goes
stale on a recomposition. Dismiss it (close button or outside tap) to return to
the comment panel with the same composable still selected. Two honest
Compose-vs-Flutter differences: incoming **`BoxConstraints` are not available**
from `ui-tooling-data` (shown as a one-line note, never faked), and
parameters/modifiers depend on compiler source information just like file
locations — when absent, the sheet still shows geometry + modifiers and notes the
gap.

## Configuration

All fields of `UiCommenterConfig` have sensible defaults:

| Field | Purpose |
| --- | --- |
| `appName` | Woven into the default prompt header. |
| `promptBuilder` | Full override of the clipboard text: `(List<WidgetComment>) -> String`. |
| `highlightColor` | Color of the selection highlight. |
| `localSourcePredicate` | Override "is this source my project?": `(SourceContext) -> Boolean`. |
| `maxAncestors` | Cap on the ancestor chain length in the prompt. |
| `colorScheme` | Force the tool chrome's `ColorScheme` (else derived from `isSystemInDarkTheme()`). |

### Custom prompt

```kotlin
UiCommenterConfig(
    promptBuilder = { comments ->
        buildString {
            appendLine("Apply these UI changes:")
            comments.forEachIndexed { i, c ->
                appendLine("${i + 1}. ${c.widget.name} @ ${c.widget.relativeLocation}: ${c.text}")
            }
        }
    },
)
```

### Custom local-source classification

```kotlin
UiCommenterConfig(
    localSourcePredicate = { ctx ->
        // Treat anything not from a third-party file as local.
        ctx.fileName != null && ctx.fileName !in knownLibraryFiles
    },
)
```

## Output prompt format

Single comment:

```
You are editing the Acme Android app. The developer selected a composable in the
running app and left a comment about it.

Selected composable:
- File: HomeSummaryCard.kt:128
- Name: Button
- Tag:  refresh
- Path: HomeScreen › HomeSummaryCard › Card › Button

Comment:
Make this button full-width and use the primary color.
```

Multiple comments produce a single prompt with a count header and one numbered
block per composable.

## How it works

- Composition data is read from the `AndroidComposeView`'s inspection slot-table,
  the same surface Layout Inspector uses. A debug-only `ContentProvider` enables
  Compose inspector info at process start (required: Compose decides whether to
  collect source information when the host's `setContent` runs).
- A tap is resolved geometrically: every composition `Group` whose laid-out box
  contains the point is collected, and the most specific **project-local** group
  (smallest containing area, framework/SDK and the tool's own chrome excluded) is
  chosen.
- All contact with `androidx.compose.ui.tooling.data` is isolated to two files
  behind a single `@OptIn(UiToolingDataApi::class)`.

## Caveats

- **Debug-only.** The overlay is gated behind `enabled && BuildConfig.DEBUG`, and
  the real implementation ships only in the debug artifact. Release builds link
  the no-op and never mount the overlay or make tooling calls.
- **File name, not full path.** Compose source information provides a file *name*
  and line number (plus a package hash), not a repo-relative path — e.g.
  `HomeScreen.kt:128`. The composable name and ancestry disambiguate.
- **Source information must be enabled** (on by default in debug; Layout
  Inspector depends on it). If a host disables it, source locations degrade to
  name + ancestry and the prompt notes the location is unavailable.
- **Experimental tooling surface.** `androidx.compose.ui.tooling.data` is opt-in
  and can change between Compose versions; re-verify on Compose BOM upgrades.

## Compatibility

Built and tested against:

| Tool | Version |
| --- | --- |
| Compose BOM | 2024.12.01 (`ui-tooling-data` 1.7.6) |
| Kotlin | 2.1.0 |
| Android Gradle Plugin | 8.7.3 |
| compileSdk / minSdk | 35 / 24 |

## Modules

- `:ui-commenter` — the library (real implementation).
- `:ui-commenter-noop` — identical API, body is `content()`; for release.
- `:sample` — demo app and manual-test harness.

## License

[MIT](LICENSE).
