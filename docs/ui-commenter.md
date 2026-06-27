# UI Commenter (Compose) — Package Spec

## 1. Summary

`ui-commenter` is an Android library (Jetpack Compose, Kotlin) that provides an
in-app, **debug-only** tool for any Compose app. It lets a developer **tap any
composable on the running app**, see it highlighted, **type a comment about
it**, and **copy a ready-to-paste prompt** describing the selected composable
(its source location, type, test tag/key, ancestry) plus the typed comment. The
copied prompt is then pasted into a coding agent (Claude Code, Codex, etc.) to
drive a change against that exact composable.

This is the Compose port of the Flutter `ui_commenter` package (see
`../../ui-commenter-flutter/ui-commenter-flutter/docs/ui-commenter.md`). The
feature set is identical; only the capture mechanism changes to use Compose's
own tooling surface. The web/Flutter/Compose analogies line up directly:

| Web mechanism | Flutter mechanism | Compose mechanism |
| --- | --- | --- |
| Transparent overlay div | `Overlay` / `Stack` + `Listener` | Full-screen overlay `Box` + `pointerInput` |
| `document.elementFromPoint(x, y)` | `RenderView.hitTest()` → walk `RenderObject`s | Walk the composition `Group` tree, collect groups whose `box` contains the point |
| Babel `__source` injection (dev only) | `--track-widget-creation` build flag | Compose compiler **source information** (on by default; consumed by Layout Inspector) |
| Reading `data-source` attribute | `WidgetInspectorService` → `creationLocation` | `androidx.compose.ui.tooling.data` → `Group.location` (`SourceLocation{file, line}`) |
| dev-only bundle | `kDebugMode` gate | `BuildConfig.DEBUG` + `debugImplementation`-only artifact (LeakCanary pattern) |

The Flutter capture pipeline is proven in a production app. The Compose pipeline
relies on the same data the **Layout Inspector** uses (composition source
information), surfaced through `androidx.compose.ui:ui-tooling` /
`ui-tooling-data`. That tooling surface is the highest technical risk and the
focus of de-risking (see §10).

## 2. Goals

- Ship as a normal Gradle/Maven dependency that any Compose app adds and wraps
  once (a single composable around the app content).
- Tap a composable on screen → highlight it.
- Show an in-app text field to type a free-form comment.
- Accumulate **multiple comments** (one per tapped composable) and copy them all
  as a single prompt.
- Copy a structured prompt to the clipboard containing, per composable:
  - **Source location**: `HomeScreen.kt:128` (file name + line; see §6 for why
    Compose gives a file *name*, not a repo-relative path).
  - **Composable name** (e.g. `Button`, `HomeSummaryCard`).
  - **Test tag / key** if present (`Modifier.testTag(...)`).
  - **A short ancestor chain** for disambiguation.
  - **The typed comment.**
- Be completely **debug-only** and trivially toggleable; zero impact on release
  builds (no tooling classes linked, no overlay).
- Require **one wrapping composable** and no other host-app changes.
- Be configurable (enable flag, prompt wording/app name, highlight color, tool
  color scheme) **without forking the library**.
- Follow the host app's light/dark theme where possible, with an optional
  override.

## 3. Non-Goals

- No editing of code from inside the app (we only produce a prompt to paste).
- No network/IPC channel to the coding agent — clipboard is the transport.
- No support in release builds (Compose source information and `ui-tooling`
  composition data are not available there).
- No persistence of comments across app restarts or process death (the comment
  list is in-memory only and cleared on copy / clear-all).
- No dependency on the host project's module layout, DI, navigation, or
  string-resource setup.
- The **Widget Inspector** sheet (the DevTools-style box/geometry/property
  panel) from the Flutter package is **out of scope for v1** and tracked
  separately (`docs/widget-inspector.md`, later).

## 4. Public API

The library exposes one entry point: a single wrapping composable. Everything
else (`internal` classes) stays unexported.

### 4.1 `UiCommenter` (the only thing apps need)

```kotlin
@Composable
fun UiCommenter(
    enabled: Boolean = true,
    config: UiCommenterConfig = UiCommenterConfig(),
    content: @Composable () -> Unit,
)
```

Behavior contract:

- The overlay is mounted **only** when `enabled && BuildConfig.DEBUG` (and only
  when the real, non-no-op artifact is linked — see §11). In a release build the
  composable reduces to calling `content()` directly with no overlay, no
  `pointerInput`, and no tooling calls.
- `enabled` is the host app's dev flag (e.g. a `BuildConfig` field, a flavor
  constant, or a debug-menu toggle). Default `true` is convenient because the
  debug/no-op gate already prevents release leakage; apps that want an explicit
  off switch pass their own flag.

### 4.2 `UiCommenterConfig`

Makes the tool reusable across projects without forking. All fields have
sensible defaults so `UiCommenterConfig()` works out of the box.

```kotlin
@Immutable
data class UiCommenterConfig(
    /** App name woven into the default prompt header, e.g. "Acme Android app".
     *  Ignored when [promptBuilder] is supplied. Defaults to a generic phrasing. */
    val appName: String? = null,

    /** Full override of the clipboard prompt. Receives every captured comment
     *  and returns the exact text to copy. When null, the built-in formatter is
     *  used. */
    val promptBuilder: ((List<WidgetComment>) -> String)? = null,

    /** Color of the selection highlight box and select-mode tint. */
    val highlightColor: Color = Color(0xFF2196F3),

    /** Optional override for "is this source part of my project?"
     *  classification. Receives the resolved [SourceContext] (file name +
     *  package hash + composable name). When null, the built-in heuristic is
     *  used (see §6.3). */
    val localSourcePredicate: ((SourceContext) -> Boolean)? = null,

    /** Cap on the ancestor chain length in the prompt (readability). */
    val maxAncestors: Int = 4,

    /** Forces the [ColorScheme] of the tool's own chrome, independent of the
     *  host app. When null (default), the tool derives a scheme from
     *  `isSystemInDarkTheme()` (see §8.9). Only the tool overlay is affected;
     *  the host content keeps its own theme. */
    val colorScheme: ColorScheme? = null,
)
```

### 4.3 Exported data types

`WidgetComment`, `SelectedWidget`, and `SourceContext` are exported (read-only
data) so a custom `promptBuilder`/`localSourcePredicate` can use them. The
capture-coupled classes (`WidgetLocator`, `CompositionInspector`,
`PromptFormatter`, `CommenterOverlay`, `CommentPanel`) stay `internal`.

- **`SelectedWidget`** — immutable capture of one tapped composable: `file?`,
  `line?`, `name` (composable function name), `testTag?`, `ancestry: List<String>`,
  `bounds: Rect`, plus `hasLocation` and `relativeLocation` helpers.
- **`WidgetComment`** — a `SelectedWidget` paired with mutable `text`.
- **`SourceContext`** — the inputs to the local-source decision: `fileName?`,
  `packageHash?`, `name`.

## 5. Usage

```kotlin
// settings.gradle.kts / version catalog: add the dependency.
// Debug-only, LeakCanary-style:
dependencies {
    debugImplementation("io.github.royhcj:ui-commenter:0.1.0")
    releaseImplementation("io.github.royhcj:ui-commenter-noop:0.1.0")
}
```

Wrap your top-level content once, **inside** your app's `MaterialTheme` if you
want the tool chrome to be able to read it (see §8.9):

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
flags beyond the Compose compiler's default source information, and no module
conventions are imposed on the host project.

## 6. How a Composable Is "Addressed"

A single tap covers many stacked composables. We pick the **deepest
project-local composable at the tap point**, mirroring how Layout Inspector
filters to user code.

The capture reads the **composition `Group` tree** exposed by
`androidx.compose.ui.tooling.data` (`@UiToolingDataApi`). Each `Group` carries:

- a `box` (`IntRect`) — its laid-out bounds, used for geometric hit testing;
- an optional `location` (`SourceLocation{ lineNumber, offset, length,
  sourceFile, packageHash }`) — present when the compiler emitted source
  information for that group;
- a `name` — the composable function name where available;
- `children` — nested groups;
- `modifierInfo` / `data` — from which a `testTag` (and other inspectable
  values) can be recovered.

Composition data is collected by providing `LocalInspectionTables` (a
`CompositionLocal<MutableSet<CompositionData>>`) around `content()`. The
`ui-tooling`/`ui-tooling-data` artifacts then populate the set, which the tool
reads on demand.

The identity we emit in the prompt:

1. **Source location** (primary anchor): `FileName.kt:line`. Unlike Flutter's
   `--track-widget-creation` (which yields a full repo-relative path), Compose
   source information provides the **file name and line number only** (plus a
   `packageHash`). That is enough for a coding agent to locate the composable
   (file names are near-unique within a module, and the composable name +
   ancestry disambiguate). This difference is documented honestly; see §13.
2. **Composable name**: `group.name` (e.g. `HomeSummaryCard`).
3. **Test tag / key**: recovered from the group's `Modifier.testTag(...)` when
   present.
4. **Ancestor chain**: the nearest few *local* ancestor composable names (capped
   at `config.maxAncestors`), e.g. `HomeScreen › HomeSummaryCard › Card › Button`.

### 6.1 Source of the location data

The Compose compiler emits **source information** for composable groups; this is
on by default and is exactly what Android Studio's Layout Inspector consumes.
The `ui-tooling-data` library parses it into `SourceLocation`. We read it via the
group tree rather than any private symbol, but the parsing API is marked
`@UiToolingDataApi` (experimental) — see §10.

### 6.2 Degradation

If a group has no `location` (source information disabled, or the group is
framework-internal), the tool degrades: it still emits name + test tag +
ancestry and a note that the source location is unavailable. Geometry (`box`)
is independent and almost always present for laid-out content.

### 6.3 Local-source filter (package-aware)

We classify "local" by the source's **file/package**, not by any inspector flag.
The built-in heuristic: **local** means a group that has a `SourceLocation` whose
`sourceFile` is **not** from the Compose/AndroidX runtime (`androidx.compose.*`,
`androidx.*` UI packages), **not** from a known library, and **not** from
`ui-commenter` itself (so the tool never selects its own overlay/FABs). Because
Compose source info exposes a `packageHash` and file name rather than a full
path, the heuristic keys off those plus the group `name`/package where
available.

Hosts whose code spans modules, or who hit false positives/negatives, can supply
`config.localSourcePredicate` to fully override the decision (analogous to the
Flutter `localPathPredicate`).

## 7. Output Prompt Format

The default formatter produces, for a single comment:

```
You are editing the <appName>. The developer selected a composable in the
running app and left a comment about it.

Selected composable:
- File: HomeSummaryCard.kt:128
- Name: Button
- Tag:  refresh
- Path: HomeScreen › HomeSummaryCard › Card › Button

Comment:
Make this button full-width and use the primary color.
```

For multiple comments, a single prompt with a count header and one numbered
block per commented composable:

```
You are editing the <appName>. The developer selected 2 composables in the
running app and left a comment about each.

Composable 1:
- File: HomeSummaryCard.kt:128
- Name: Button
- Tag:  refresh
- Path: HomeScreen › HomeSummaryCard › Card › Button
- Comment: Make this button full-width and use the primary color.

Composable 2:
- File: HomeScreen.kt:236
- Name: Text
- Path: HomeScreen › Column › Text
- Comment: Increase the font size and bold it.
```

`<appName>` resolves from `config.appName` (or a generic "Android app" default).
The `Tag:` line is omitted when there is no test tag; a degraded note replaces
the `File:` line when the source location is unavailable. Wording is centralized
in one formatter so it can be tuned without touching capture logic, and fully
replaced via `config.promptBuilder`.

## 8. UX Flow

(Identical to the Flutter package; only the widget toolkit differs.)

1. Developer enables the tool (the `enabled` flag is on; a small draggable FAB
   toggles "select mode").
2. In select mode, a translucent overlay intercepts taps and a hint chip
   (`Tap a composable to comment on it`) appears at the top center.
3. Tap a composable → a **new comment is appended to the list**, the overlay
   draws a highlight rectangle over the composable's bounds, and the comment
   sheet slides up showing that comment (it becomes the current/last item).
4. The sheet's top row is: **title** (`UI Commenter`), a **prev** arrow, the
   position indicator `INDEX/TOTAL`, a **next** arrow, and a **trash** button
   that removes the current comment. Prev/next navigate the list (editing other
   comments in place). The read-only identity block and the text field below
   always reflect the current comment.
5. The sheet's bottom row is **Clear All** (left) and **Copy Prompt** (right).
   - **Copy Prompt** writes the combined prompt for *all* comments to the
     clipboard, then clears the whole list and closes the sheet; a transient
     toast/snackbar confirms.
   - **Clear All** removes every comment and closes the sheet.
   - **Trash** removes only the current comment (the sheet shows the neighbour,
     or closes if the list becomes empty).
6. Tapping outside the sheet hides it. The list is preserved, **except** the
   current comment is dropped if its text field is empty.
7. Edits are saved continuously: switching comments via prev/next, and hiding
   the sheet, both persist the in-progress text into the list first.
8. The FAB cluster has two same-size buttons: the **select toggle** (pick widget)
   on top and an **edit/reopen** button directly beneath it that re-opens the
   sheet (with the full list) without adding a new comment.
   - The **comment-count badge** rides the **edit/reopen** button.
   - The edit/reopen button is shown only when the list is non-empty **and** not
     in select mode.
   - While the sheet is open, **both** buttons are hidden.
   - The cluster is draggable; its dragged position is remembered in memory for
     the lifetime of the process (it survives the sheet opening/closing), but is
     not persisted across app restarts.
9. **Theming.** The tool chrome derives a Material 3 `ColorScheme`: when
   `config.colorScheme` is set it pins that; otherwise it builds a light/dark
   scheme from `isSystemInDarkTheme()`. Because `UiCommenter` may wrap *above*
   the host `MaterialTheme`, the tool wraps its own chrome in a dedicated
   `MaterialTheme` rather than assuming it can read the host's — only the tool
   overlay is re-themed; the host content keeps its own theme. Only the
   selection accent is fixed (`config.highlightColor`).

## 9. Architecture

The library is one overlay composable over a few pure-ish helpers, so capture
logic stays unit-testable and host apps depend on only the top-level composable.

| File (under `ui-commenter/src/main/kotlin/.../uicommenter/`) | Role | Visibility |
| --- | --- | --- |
| `UiCommenter.kt` | Public composable: the enable/`DEBUG` gate; mounts `CommenterOverlay`, provides `LocalInspectionTables`. | public |
| `UiCommenterConfig.kt` | `UiCommenterConfig` data class. | public |
| `model/SelectedWidget.kt` | Immutable capture data + helpers. | public |
| `model/WidgetComment.kt` | Selection + mutable comment text. | public |
| `model/SourceContext.kt` | Inputs to the local-source predicate. | public |
| `capture/WidgetLocator.kt` | Geometric hit test over the `Group` tree → nearest local group. | internal |
| `capture/CompositionInspector.kt` | All `ui-tooling-data` coupling; resolves a `SelectedWidget` from a `Group`. | internal |
| `format/PromptFormatter.kt` | `build` / `buildAll` clipboard text (default `promptBuilder`). | internal |
| `ui/CommenterOverlay.kt` | Stateful overlay: select mode, comment list, highlight, FAB cluster. | internal |
| `ui/CommentPanel.kt` | Controlled sheet UI (identity + text field + nav + actions). | internal |
| `CommenterController.kt` | Hoisted state holder (select-mode flag, list, index, highlight). | internal |

`CommenterOverlay`'s collaborators (`WidgetLocator`, `CompositionInspector`,
`PromptFormatter`) are injected with defaults so they can be swapped in tests.

### 9.1 Project / module layout (standard Android library)

A standard multi-module Gradle (Kotlin DSL) project with a version catalog:

```
ui-commenter-compose/
├── settings.gradle.kts            # includes :ui-commenter, :ui-commenter-noop, :sample
├── build.gradle.kts               # root; plugins via `apply false`
├── gradle.properties
├── gradle/
│   ├── wrapper/                    # Gradle wrapper
│   └── libs.versions.toml          # version catalog (Compose BOM, AGP, Kotlin)
├── ui-commenter/                   # the library (com.android.library)
│   ├── build.gradle.kts            # namespace io.github.royhcj.uicommenter; publish config
│   └── src/main/kotlin/...         # §9 files
├── ui-commenter-noop/              # release no-op artifact (same public API)
│   └── src/main/kotlin/...         # UiCommenter just calls content()
└── sample/                         # demo app (com.android.application)
    └── src/main/kotlin/...
```

- **`:ui-commenter`** — `com.android.library`, depends on Compose UI, Material 3,
  and `androidx.compose.ui:ui-tooling-data` (the capture surface). Published as
  `io.github.royhcj:ui-commenter`.
- **`:ui-commenter-noop`** — exposes the identical `UiCommenter` signature whose
  body is `content()`; carries no tooling dependency. Published as
  `io.github.royhcj:ui-commenter-noop`. This is the LeakCanary-style split that
  guarantees release builds link nothing.
- **`:sample`** — minimal app demonstrating the wrap and a few commentable
  composables; the manual-test harness on emulator/device.
- Publishing via `maven-publish` (or `com.vanniktech.maven.publish`).

## 10. Constraints & Risks

- **Debug-only**: the entire overlay is gated behind `BuildConfig.DEBUG` **and**
  the `enabled` flag, and the real implementation ships only in the debug
  artifact. Released apps link the no-op and never ship the overlay or tooling
  calls.
- **Compose tooling coupling** (the main maintenance burden — analogous to
  Flutter's semi-private inspector symbols):
  - `androidx.compose.ui.tooling.data` (`CompositionData`, `Group`,
    `SourceLocation`, `UiToolingDataApi`) is **experimental/opt-in** and can
    change between Compose versions. All contact is isolated to
    `CompositionInspector.kt` + `WidgetLocator.kt`, behind one scoped
    `@OptIn(UiToolingDataApi::class)`.
  - `LocalInspectionTables` registration relies on `ui-tooling`/`ui-tooling-data`
    being on the (debug) classpath; without it, composition data is empty and
    the tool degrades.
  - Compiler **source information** must be enabled (default on; Layout Inspector
    depends on it). If a host disables it, source locations degrade to
    name+ancestry.
  - The library must declare a tested Compose BOM / compiler range and re-verify
    these symbols on upgrades; deprecations here are the principal risk.
- **Hit testing must be geometric.** As in Flutter, leaf composables won't be
  caught by a naive pointer hit test that respects consumption; we walk the
  `Group` tree and collect every group whose `box` contains the point,
  deepest-first, then filter to the nearest local group.
- **Source path is a file name, not a full path** (see §6/§13). The prompt's
  `File:` line is `FileName.kt:line`. This is a genuine difference from the
  Flutter package and is documented for users.
- **Overlay must intercept the app, not itself.** The overlay `Box` is a sibling
  drawn over `content()`; it intercepts pointer input **only while select mode
  is armed** (full passthrough otherwise), so the app is untouched when idle. We
  hit-test the composition data of `content()`, never the tool's own groups (the
  self-exclusion in §6.3 also guards this).
- **No assumptions about the host app.** The library depends only on Compose UI +
  Material 3 + the tooling-data artifact. It imposes no DI, navigation, or
  resource conventions, and re-themes only its own overlay (§8.9).

## 11. Acceptance Criteria

- Adding the dependency (`debugImplementation` real + `releaseImplementation`
  no-op) and wrapping with `UiCommenter(enabled = true) { content() }` requires
  no other host-app changes.
- In a debug build, tapping a composable defined in the host's own source
  highlights it and produces a prompt whose `File:` line points at the correct
  `*.kt:line`.
- Copy button places the formatted prompt on the system clipboard.
- Tapping several composables in turn accumulates one comment per composable;
  prev/next navigate them with the `INDEX/TOTAL` indicator, edits survive
  navigation, and **Copy Prompt** emits a single prompt covering all of them.
- **Clear All** empties the list; **trash** removes only the current comment;
  tapping outside hides the sheet and drops the current comment only when its
  field is empty.
- The library never selects its own overlay/FABs.
- `config.appName` changes the prompt header; `config.promptBuilder` fully
  replaces the prompt; `config.highlightColor` changes the highlight;
  `config.colorScheme` forces the tool chrome's scheme without re-theming the
  host content.
- With `enabled = false` (or a release build linking the no-op), there is no
  overlay, no behavior change, and no tooling calls anywhere; the overlay code
  is absent from release builds.
- Library `assembleDebug` + `lint` pass clean (the one `@OptIn` excepted), and
  the sample app builds and runs on an emulator.

## 12. Package Deliverables

- `:ui-commenter` library module (`src/main/kotlin/**` as in §9) + its
  `build.gradle.kts` with publishing config.
- `:ui-commenter-noop` module exposing the identical no-op `UiCommenter`.
- `:sample` — a minimal app demonstrating the wrap and a few commentable
  composables, usable as the manual-test harness on emulator/device.
- `ui-commenter/src/test/**` and/or `androidTest/**` — unit tests for prompt
  formatting (golden text) and source classification; Compose UI tests for the
  panel list/navigation behavior and the hit-test locator.
- `README.md` — install (debug/release split), the one-composable wrap,
  configuration, and the debug-only / source-information caveats.
- `CHANGELOG.md`, `LICENSE` (MIT), and pub-ready Gradle module metadata with a
  documented Compose/Kotlin/AGP range.

## 13. Open Questions

- **File path granularity.** Compose source information yields a file *name* +
  line, not a repo-relative path. Options: (a) emit `FileName.kt:line` and lean
  on name+ancestry for disambiguation (default); (b) build a one-time file-name →
  path index by scanning the host source set at build time (extra tooling, host
  coupling); (c) emit the `packageHash` to help agents disambiguate. Default is
  (a); revisit if agents misfire on duplicate file names.
- **Distribution**: public Maven Central (`io.github.royhcj`) vs. an internal Maven /
  Git dependency.
- **Theme inheritance**: whether to attempt reading the host `MaterialTheme`
  (only possible when `UiCommenter` is placed inside it) versus always using the
  tool's own derived scheme. Default: own scheme (§8.9), document the placement.
- **State survival**: whether to retain comments across configuration changes
  via `rememberSaveable` (the in-memory list is currently dropped on process
  death — matches the Flutter non-goal).
- **Widget Inspector sheet**: ported later (`docs/widget-inspector.md`), reusing
  `Group.box`/geometry and `modifierInfo` for the box diagram and property table.
