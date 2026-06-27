# UI Commenter (Compose) — Task Checklist

Actionable breakdown of [`ui-commenter-plan.md`](ui-commenter-plan.md). Phases
match the plan. Each task notes its file/module and the acceptance check it
serves. Check items off as they land; keep `main` green (`assembleDebug` +
tests) after each.

Legend: `[ ]` todo · `[~]` in progress · `[x]` done.

---

## Phase 0 — Project scaffold  ·  standard Android library

- [x] Gradle wrapper + root `build.gradle.kts` / `settings.gradle.kts` /
      `gradle.properties`.
- [x] `gradle/libs.versions.toml` version catalog: AGP, Kotlin, Compose BOM,
      Compose compiler, Material 3, `ui-tooling-data`, test libs.
- [x] `:ui-commenter` library module (`com.android.library`, namespace
      `io.github.royhcj.uicommenter`, Compose enabled, depends on `ui-tooling-data`).
- [x] `:ui-commenter-noop` module exposing the identical `UiCommenter` signature
      with body `content()` (no tooling dep).
- [x] `:sample` app module (`com.android.application`) wiring `UiCommenter`.
- [x] Stub `UiCommenter(enabled, config, content)` in both modules behind the
      `enabled && BuildConfig.DEBUG` gate.
- [x] **Build:** `./gradlew :ui-commenter:assemble :sample:assembleDebug`
      succeeds. *(AC: §11 wrap-only integration)*

## Phase 1 — PromptFormatter  ·  `:ui-commenter` `format/PromptFormatter.kt`

- [x] `build(WidgetComment)` → single-composable prompt (spec §7 exact layout).
- [x] `buildAll(List<WidgetComment>)` → count header + numbered blocks.
- [x] Resolve `<appName>` from `config.appName`, else generic "Android app".
- [x] Route through `config.promptBuilder` when non-null (full override).
- [x] Omit the `Tag:` line when no test tag; render degraded note when
      `!hasLocation`.
- [x] **Tests (JVM):** golden strings — single, multiple, no-tag, degraded,
      custom `promptBuilder`. *(AC: §11 appName/promptBuilder, prompt format)*

## Phase 2 — CompositionInspector  ·  `:ui-commenter` `capture/CompositionInspector.kt`

- [x] `resolve(group, ancestors) → SelectedWidget`: read `SourceLocation`
      behind one scoped `@OptIn(UiToolingDataApi::class)`.
- [x] Tolerant read of `location` (missing fields → null, never throws).
- [x] `name` from `group.name`; `testTag` recovered from `modifierInfo`
      (`TestTagElement` via `InspectableValue`, + semantics/reflection fallbacks,
      validated by the Phase 2.5 spike); `bounds` from `group.box`.
- [x] Build `ancestry` (nearest local ancestor names, capped at
      `config.maxAncestors`).
- [x] Local-source heuristic (spec §6.3): exclude `androidx.compose.*`/AndroidX
      UI, known libraries, and `ui-commenter` itself.
- [x] Honor `config.localSourcePredicate` override when provided.
- [x] **Tests (JVM):** source classification (runtime / library / self / local),
      relativize, tolerant parse against fixtures. *(AC: §11 File line, never
      selects self, override)* — classification + override covered by
      `SourceClassifierTest`; real-tree `resolve()` validated in Phase 2.5/6.

## Phase 2.5 — Capture spike  ·  `:sample` debug screen

- [x] Provide `LocalInspectionTables` around a sample subtree; read the populated
      `CompositionData`. — **Finding:** self-provided `LocalInspectionTables` does
      NOT capture inline root content. Real path: set
      `isDebugInspectorInfoEnabled = true` and read the `AndroidComposeView` view
      tag `R.id.inspection_slot_table_set`.
- [x] Walk the `Group` tree; log the source location + box of a known composable.
- [x] **Exit gate (emulator):** a tap point resolves to the right local
      group with a correct `File: *.kt:line`. Proven by `CaptureSpikeTest`
      (`connectedDebugAndroidTest`): source file/line, testTag, and box bounds all
      resolve. *(AC: §11 debug run correct `File:` line — proven early)*

## Phase 3 — WidgetLocator  ·  `:ui-commenter` `capture/WidgetLocator.kt`

- [x] Collect `Group`s whose `box` contains the point, deepest-first (geometric,
      not consumption-based).
- [x] Resolve hit → nearest **local** group; accept the deepest local group
      (spec §6 self/SDK filter). Ties broken by smallest area (most specific).
- [x] **Tests (JVM):** constructed group tree — nested leaf returns the leaf; a
      full-screen non-local wrapper is skipped for content beneath; deepest-local
      over deeper-framework; tie-break; null/zero boxes. 7 tests. *(AC: §11
      highlight correct composable)*

## Phase 4 — CommentPanel  ·  `:ui-commenter` `ui/CommentPanel.kt`

- [x] Controlled sheet: read-only identity block (name, tag, path, location).
- [x] Text field bound to current comment; edits surface via callback.
- [x] Top row: title · prev · `INDEX/TOTAL` · next · trash (spec §8.4).
- [x] Bottom row: Clear All (left) · Copy Prompt (right) (spec §8.5).
- [x] All actions are callbacks; no capture/clipboard coupling in the panel.
- [x] **Tests (Compose UI):** nav changes index, edit persists across nav,
      trash/clear/copy callbacks fire. *(AC: §11 prev/next, edits survive)* —
      run on JVM via Robolectric (Espresso is broken on the only installed
      emulator image). 4 tests.

## Phase 5 — Controller + Overlay  ·  `:ui-commenter` `CommenterController.kt`, `ui/CommenterOverlay.kt`

- [x] `CommenterController`: select-mode flag, comment `mutableStateListOf`,
      current index, highlight `Rect`. (10 pure unit tests.)
- [x] Full-screen overlay `Box` over `content()`; `pointerInput` intercepts taps
      **only when armed**; passthrough otherwise.
- [x] Highlight drawn via `Canvas` from the selected `bounds`.
- [x] Own `MaterialTheme` chrome from `config.colorScheme` else
      `isSystemInDarkTheme()` (spec §8.9).
- [x] Tap → resolve → append comment, draw highlight, show panel at new item.
- [x] Draggable toggle FAB; count badge + re-open mini-FAB when hidden &
      non-empty (spec §8.8).
- [x] Continuous edit-save: text is live `WidgetComment.text` state, so nav/hide
      need no explicit save; empty-current drop handled on hide.
- [x] Outside-tap hides sheet; drop current comment only if its field is empty.
- [x] Copy: write combined prompt via injected clipboard writer, clear, close,
      snackbar. Clear All: empty + close. Trash: remove current, show neighbour
      or close.
- [x] **Tests (Compose UI):** accumulate, navigate, empty-field drop,
      copy-then-clear, never selects own overlay (5 Robolectric tests). *(AC: §11
      accumulate/copy/clear/trash, no self)*

## Phase 6 — Wire UiCommenter  ·  `:ui-commenter` `UiCommenter.kt`

- [x] Replace the stub: mount `CommenterOverlay` over `content()` when
      `enabled && BuildConfig.DEBUG`. Composition data is collected by enabling
      `isDebugInspectorInfoEnabled` at process start via a debug-only
      `InspectorInitializer` ContentProvider (LeakCanary pattern); the overlay
      reads the `AndroidComposeView` slot-table view tag (see Phase 2.5 finding —
      providing `LocalInspectionTables` in-place does not capture inline content).
- [x] Pass `config` through to overlay/formatter/locator/inspector.
- [x] Keep `:ui-commenter-noop` `UiCommenter` as bare `content()`.
- [x] **Manual (emulator):** verified on Medium_Phone_API_36.1 — tapping the
      Refresh button highlights it precisely and resolves
      `Name: Button / Path: Column › Button / File: MainActivity.kt:55`; distinct
      composables resolve distinctly (Scaffold:44, Column:45); Copy places the
      formatted prompt on the system clipboard and clears the list. *(AC: §11
      debug run highlights + prompt)*

## Phase 7 — Harden & release-prep

- [x] `./gradlew lint` → zero warnings (the one `@OptIn` excepted).
- [x] Verify release links no tooling: `:sample` release build uses the no-op —
      dexdump confirms 0 occurrences of `tooling/data/Group`, `CommenterOverlay`,
      `CompositionInspector`, `WidgetLocator`, `InspectorInitializer`, and the
      merged release manifest has no `inspector-init` provider (spec §11). *(AC:
      §11 release safety)*
- [x] Flesh out `:sample` with a few varied commentable composables (Card +
      Button, ListItem, Chips, Icons, button row).
- [x] Write `README.md` (debug/release split, wrap, config, `promptBuilder` /
      `localSourcePredicate` examples, caveats, compatibility table).
- [x] Add `CHANGELOG.md` (0.1.0 entry) and `LICENSE` (MIT).
- [x] Configure `maven-publish` (`publishToMavenLocal` verified); documented
      Compose BOM / Kotlin / AGP range in README; experimental symbols isolated
      to `CompositionInspector`/`WidgetLocator`/`CompositionReader` (spec §10).
- [x] CI: `assemble` + `lint` + unit tests on the supported toolchain
      (`.github/workflows/ci.yml`).

---

## Acceptance criteria coverage (spec §11)

| Criterion | Covered by |
| --- | --- |
| Wrap-only integration, no other host change | Phase 0, 6 |
| Debug run: tap highlights + correct `File:` line | Phases 2, 2.5, 3, 6 |
| Copy places prompt on clipboard | Phases 1, 5 |
| Accumulate · prev/next · edits survive · copy-all | Phases 4, 5 |
| Clear All / trash / outside-tap empty-drop | Phases 4, 5 |
| Never selects own overlay/FABs | Phase 2 (self-exclude) + 5 |
| `appName` / `promptBuilder` / `highlightColor` / `colorScheme` | Phases 1, 5 |
| `enabled=false` & release: no overlay, no-op linked | Phases 0, 6, 7 |
| `lint` clean; sample builds + runs | Phases 6, 7 |
