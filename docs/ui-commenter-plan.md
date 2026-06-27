# UI Commenter (Compose) — Implementation Plan

Companion to [`ui-commenter.md`](ui-commenter.md) (the spec) and
[`ui-commenter-tasks.md`](ui-commenter-tasks.md) (the checklist). The spec says
*what* and *why*; this plan says *in what order* and *how we de-risk it*.

## 1. Current state

**Greenfield.** The repository currently holds only `README.md` and these docs;
no Gradle project exists yet. Everything below is to be built. The design is a
direct port of the validated Flutter package
(`../../ui-commenter-flutter/ui-commenter-flutter`), so the UX and prompt format
are settled — the new risk is entirely in the **Compose capture pipeline**
(composition `Group` tree → source location), which has no Flutter analog code
to copy.

## 2. Strategy

The capture pipeline (geometric hit-test over the `Group` tree → nearest local
group → `SourceLocation`) is the **highest technical risk** and depends on the
experimental `androidx.compose.ui.tooling.data` surface (spec §10). The UI is
lower risk but only meaningful once capture works. So we build **bottom-up,
pure-first**, but with one deliberate exception: **spike the tooling-data read
on a real device early** (Phase 2.5), before investing in the overlay, because
that surface is the make-or-break unknown.

1. Stand up the standard Android library project (modules, version catalog,
   no-op split) so every later phase has a home and stays buildable.
2. Pure formatters and helpers we can unit-test with no running app.
3. The capture pipeline, proven against a real composition on an emulator (the
   only place source information is populated).
4. The overlay + panel UI on top of a working capture.
5. Wire into `UiCommenter`, then harden (tests, lint, sample, docs, publishing).

Each phase lands behind the debug/no-op gate, so `main` stays releasable and the
sample app stays runnable throughout.

## 3. Phases

### Phase 0 — Project scaffold (standard Android library)
Create the Gradle project the standard way so the rest has structure.
- Gradle wrapper, root `build.gradle.kts`, `settings.gradle.kts`,
  `gradle.properties`, and a `gradle/libs.versions.toml` version catalog (AGP,
  Kotlin, Compose BOM, Compose compiler).
- `:ui-commenter` (`com.android.library`, namespace `io.github.royhcj.uicommenter`),
  `:ui-commenter-noop`, and `:sample` (`com.android.application`) modules.
- Compose enabled in library + sample; `:ui-commenter` depends on
  `androidx.compose.ui:ui-tooling-data`.
- Stub `UiCommenter(enabled, config, content)` in both `:ui-commenter` (mounts a
  placeholder) and `:ui-commenter-noop` (calls `content()`), so the gate exists
  from day one. Sample wires it in.
- **Done when:** `./gradlew :sample:assembleDebug` and `:ui-commenter:assemble`
  succeed.

### Phase 1 — `PromptFormatter` (pure, no Compose runtime)
- `build(WidgetComment)` and `buildAll(List<WidgetComment>)` producing the exact
  text in spec §7 (single vs. count-header/numbered forms).
- Resolve `<appName>` from `config.appName` → generic default.
- Honor `config.promptBuilder` as a full override.
- Omit the `Tag:` line with no test tag; render degraded note when
  `!hasLocation`.
- **Tests (JVM unit):** golden strings for single, multiple, missing-location
  (degraded), no-tag, and custom-`promptBuilder` cases.

### Phase 2 — `CompositionInspector` + source classification (isolated)
All `ui-tooling-data` contact lives here so the risky surface is one file.
- `resolve(group, ancestors) -> SelectedWidget`: read `group.location`
  (`SourceLocation`) behind one scoped `@OptIn(UiToolingDataApi::class)`,
  tolerantly (missing fields → null, never throw); read `group.name`, recover
  `testTag` from `modifierInfo`, take `box` as `bounds`.
- Build `ancestry` (nearest local ancestor names, capped at
  `config.maxAncestors`).
- The local-source heuristic (spec §6.3) + `config.localSourcePredicate`
  override lives here (or a tiny helper it owns).
- **Tests (JVM unit):** source classification (Compose/AndroidX runtime / known
  library / self / local) and relativize as pure unit tests; `SourceLocation`
  parsing tolerance against constructed fixtures.

### Phase 2.5 — Capture spike on a real composition (critical-path de-risk)
Before the overlay, prove the unknown end-to-end in the sample app.
- In a debug-only screen, provide `LocalInspectionTables`, read the populated
  `CompositionData`, walk the `Group` tree, and log the source location of a
  known composable. Confirm `FileName.kt:line` is correct and that box bounds map
  to on-screen geometry.
- **Exit gate:** a tap point resolves to the right local group with a correct
  `File:` line on an emulator. If the tooling surface can't deliver this, stop
  and revisit §13 path strategy *before* building UI.

### Phase 3 — `WidgetLocator` (geometric hit test)
- Given the root `CompositionData` and a tap point, collect every `Group` whose
  `box` contains the point, deepest-first (geometric, not consumption-based).
- Resolve each hit to the nearest **local** group (spec §6 self/SDK filter);
  accept the deepest local group.
- **Tests:** unit tests over a constructed `Group` tree (leaf inside nested
  boxes returns the leaf; a full-screen non-local wrapper is skipped for content
  beneath). Real-tree behavior is covered by Phase 2.5 + Phase 6.

### Phase 4 — `CommentPanel` (controlled sheet UI)
- Stateless/controlled: identity block + text field + prev/next + `INDEX/TOTAL`
  + trash + Clear All + Copy Prompt (§8). All state via callbacks; no capture
  coupling.
- **Tests (Compose UI):** nav moves index, edits persist on nav, trash/clear
  callbacks fire, Copy invokes the formatter.

### Phase 5 — `CommenterController` + `CommenterOverlay` (stateful glue)
- `CommenterController`: select-mode flag, comment list (`mutableStateListOf`),
  current index, highlight `Rect`.
- `CommenterOverlay`: full-screen `Box` over `content()`; `pointerInput`
  intercepts taps **only when armed** (passthrough otherwise); draws the
  highlight with `drawBehind`/`Canvas`; hosts the FAB cluster + count badge +
  re-open mini-FAB; its own `MaterialTheme` chrome (§8.9).
- Tap → resolve via locator/inspector → append comment, draw highlight, show
  panel at the new item.
- Continuous edit-save on nav and hide; outside-tap hides + empty-drop; Copy →
  clipboard (`LocalClipboardManager`), clear, close, snackbar.
- **Tests (Compose UI):** with a fake locator/inspector — accumulate, navigate,
  empty-field drop on outside-tap, copy-then-clear, never selects own overlay.

### Phase 6 — Wire `UiCommenter` + integration
- Replace the Phase 0 stub: `UiCommenter` provides `LocalInspectionTables`,
  mounts `CommenterOverlay` over `content()` when `enabled && BuildConfig.DEBUG`;
  no-op module stays `content()`.
- Manual pass in the sample app on an emulator/device: tap real composables,
  confirm `File:` points at the right `*.kt:line`, confirm self-exclusion and
  degraded mode.

### Phase 7 — Harden & release-prep
- `./gradlew lint` zero warnings (the one `@OptIn` excepted); verify the no-op
  release build links no tooling classes (spec §11).
- Flesh out `:sample` with a few varied commentable composables.
- Write `README.md` (debug/release split, wrap, config, caveats); add
  `CHANGELOG.md` and `LICENSE` (MIT).
- Configure `maven-publish`; pin & document the supported Compose BOM / Kotlin /
  AGP range and the experimental symbols to re-verify on upgrades (spec §10).

## 4. Sequencing & parallelism

```
Phase 0 (scaffold)
  ├─ Phase 1 (PromptFormatter)        ─┐ pure, independent
  ├─ Phase 2 (CompositionInspector)   ─┤ can proceed in parallel
  └─ Phase 4 (CommentPanel)           ─┘
        Phase 2.5 (capture spike)  ──  needs an emulator; gates Phase 3/5
        Phase 3 (WidgetLocator)    ──  needs Phase 2 + the spike's findings
        Phase 5 (Overlay)          ──  needs 1–4
        Phase 6 (wire)             ──  needs 5
        Phase 7 (harden)           ──  last
```

Phases 1, 2, and 4 are independent and can be built in parallel after the
scaffold. **Phase 2.5 is the critical-path risk** and wants an emulator early —
validate the tooling-data read on the sample app **before** investing in the
overlay.

## 5. Risks & how this plan addresses them

| Risk (spec §10) | Mitigation in this plan |
| --- | --- |
| `ui-tooling-data` is experimental / may shift | Isolated in Phase 2; one scoped `@OptIn`; spiked in 2.5; pinned BOM in 7. |
| Tooling-data read might not work at runtime | Phase 2.5 exit gate proves it on a real device before any UI is built. |
| Source gives file name, not path | Documented (§6/§13); name+ancestry disambiguate; revisit only if agents misfire. |
| Hit test passes through leaf composables | Phase 3 geometric `box` walk over the group tree, unit-tested. |
| Overlay intercepts itself, not the app | Armed-only `pointerInput`; self-exclusion filter (Phases 5, 2). |
| Release leakage | No-op artifact split (Phase 0); Phase 7 verifies release links nothing. |
| Compose version drift | Symbols touched in only 2 files (2, 3); pinned ranges + re-verify note (Phase 7). |

## 6. Definition of done

All §11 acceptance criteria pass, `lint` is clean, unit + Compose UI tests are
green, the release no-op links no tooling classes, and the sample app builds and
is manually verified on an emulator/device. Tracked item-by-item in
[`ui-commenter-tasks.md`](ui-commenter-tasks.md).
