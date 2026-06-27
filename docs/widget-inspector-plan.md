# Widget Inspector (Compose) — Implementation Plan

Companion to [`widget-inspector.md`](widget-inspector.md) (the spec) and
[`widget-inspector-tasks.md`](widget-inspector-tasks.md) (the checklist). The spec
says *what* and *why*; this plan says *in what order* and *how we de-risk it*.

## 1. Current state

The base `ui-commenter` package is **complete and shipped** (Phases 0–7 of
[`ui-commenter-plan.md`](ui-commenter-plan.md)). The capture pipeline already
works on-device: `WidgetLocator` walks the composition `Group` tree, resolves the
deepest local group, and `CompositionInspector` reads source location, name,
testTag, and `box` bounds into a `SelectedWidget`. The overlay, controller, and
controlled comment panel are all in place and tested (JVM + Robolectric).

That means, unlike the base package, **the high-risk surface is already proven**.
The inspector reads the *same* `Group` data through the *same* scoped
`@OptIn(UiToolingDataApi::class)` — it adds two readers (`parameters`,
`modifierInfo` rows) and one new UI surface (the sheet + box diagram). No new
tooling dependency, no new selection model, no public API change.

## 2. Strategy

Build **data-first, then UI**, reusing every existing seam:

1. Extend the capture layer to snapshot the richer data (`InspectorData`) at
   selection time — the only change to the proven pipeline, kept additive and
   tolerant so the base flow is untouched if it returns nothing.
2. Thread that snapshot through the existing internal state holders
   (`WidgetComment`, `CommenterController`) — no public API widening.
3. Build the read-only UI on top: the box diagram, then the sheet that hosts it,
   then the inspect button that opens it.
4. Wire end-to-end, harden, and demo in the sample.

The single technical unknown is **what `Group.parameters` actually contains for
host composables at runtime** (it depends on compiler source information just like
locations do). We de-risk it the same way the base package de-risked locations:
an early **read-and-log spike** on the emulator (Phase 1.5) before building the
property UI, reusing the existing `CaptureSpikeTest` harness.

Each phase lands behind the existing debug/no-op gate, so `main` stays releasable
and the sample stays runnable throughout. The no-op module is **never touched**
(no public API change), which by construction keeps release builds clean.

## 3. Phases

### Phase 0 — `InspectorData` model + capture extension (additive, tolerant)
- `model/InspectorData.kt` (internal, immutable): `parentBounds: Rect?`,
  `selectedBounds: Rect`, `parameters: List<PropertyRow>`,
  `modifiers: List<PropertyRow>`, optional group-kind/meta. `PropertyRow(name,
  value, isDefault)`.
- `capture/CompositionInspector.kt`: add `inspect(group, localAncestors)
  -> InspectorData` behind the **existing** scoped `@OptIn`:
  - parent box = box of the nearest local ancestor (already filtered by the
    locator);
  - parameter rows from `group.parameters` (`ParameterInformation.name/value/
    fromDefault`), tolerant (missing → empty, never throws);
  - modifier rows from `group.modifierInfo` reusing the `InspectableValue`
    extraction pattern already in `testTagOf`.
- **Tests (JVM):** `PropertyRow` mapping from constructed `ParameterInformation`
  / `InspectableValue` fixtures; `fromDefault → isDefault`; per-side gap math from
  constructed parent/child rects; tolerant empties. (Mirrors the existing
  `SourceClassifierTest` / `WidgetLocatorTest` pure-unit style.)

### Phase 1 — Thread the snapshot through capture → state
- `capture/WidgetLocator.kt`: build the `InspectorData` from the hit `Group` +
  local path and attach it to the result (it already holds both). Keep
  `SelectedWidget` unchanged; carry `InspectorData` alongside.
- `model/WidgetComment.kt`: add `internal val inspector: InspectorData?` (analog
  of the Flutter `Element?` field; public class, internal property → no exported
  API change).
- `CommenterController.kt`: `inspectorVisible: Boolean` state +
  `openInspector()` / `closeInspector()`, independent of `panelVisible`; reset on
  `clearAll`/`trashCurrent`/`hidePanel` as appropriate.
- **Tests (JVM):** controller open/close transitions; `closeInspector` leaves the
  comment list + index + highlight intact (mirrors existing
  `CommenterControllerTest`).

### Phase 1.5 — Parameters spike on a real composition (de-risk)
Before building the property UI, confirm the unknown end-to-end.
- Extend the existing `CaptureSpikeTest` (`connectedDebugAndroidTest`) to log
  `group.parameters` and `modifierInfo` rows for a known sample composable.
- **Exit gate (emulator):** a known composable yields a sensible parameter/modifier
  list with at least the `fromDefault` flag populated. If parameters come back
  empty for host code, fall back to **modifiers-only** in the property section and
  note it in the spec (the diagram + geometry + modifiers still deliver the
  headline value).

### Phase 2 — `LayoutBoxDiagram` (`Canvas`)
- `ui/LayoutBoxDiagram.kt`: a `Canvas` composable taking selected + optional
  parent rects and theme colors; draws parent box + label, hatched gap region,
  selected box + label, `w`/`h` text, and four side-gap labels. Fixed height,
  letterboxed aspect, clamped for extremes (spec §7.3, §9).
- Pure-ish: coordinate normalization extracted to a testable function.
- **Tests (JVM):** the normalization/scaling helper (rect → diagram space, gap
  clamping); the `Canvas` itself is covered by the Phase 4 Robolectric render.

### Phase 3 — `WidgetInspectorSheet`
- `ui/WidgetInspectorSheet.kt`: header (title + ruler icon + name + close),
  the diagram, identity (reusing the panel's identity rows), geometry section,
  and the modifiers + parameters sections with the "default" badge + de-emphasis.
  Scrollable body; renders inside the overlay's tool `MaterialTheme`.
- Controlled/stateless: takes `SelectedWidget` + `InspectorData` + `onClose`
  (+ optional `onCopy`); no capture/clipboard coupling beyond injected callbacks.
- Handles all §9 fallbacks (no parent, empty bounds, empty parameters).

### Phase 4 — Inspect button + overlay wiring
- `ui/CommentPanel.kt`: add the circular ruler `IconButton` to `IdentityBlock`
  (`Row[Column(identity).weight(1f), inspectButton]`) + `onInspect` callback;
  test tag `uicommenter_inspect`.
- `ui/CommenterOverlay.kt`: pass `onInspect = controller::openInspector`; when
  `controller.inspectorVisible`, render `WidgetInspectorSheet` above the panel
  with an outside-tap barrier; wire `onClose = controller::closeInspector` and the
  optional copy through the existing clipboard writer.
- **Tests (Compose UI / Robolectric):** inspect button opens the sheet; sheet
  shows name/geometry/property rows; default badge present; close returns to the
  panel with selection intact; never renders for a release/no-op path. (Mirrors
  existing `CommentPanelTest` / `CommenterOverlayTest`.)

### Phase 5 — Sample + harden
- Add a sample composable with explicit + default parameters and a few modifiers
  so the inspector shows a rich, varied table on the emulator.
- **Manual (emulator):** select a known composable, open the inspector, confirm
  the diagram geometry matches the on-screen layout, parameters/modifiers read
  correctly, the default badge appears, and close returns cleanly.
- `./gradlew lint` clean (existing `@OptIn` excepted); re-confirm the release
  no-op build still links none of the new code (it is all in `:ui-commenter`).
- Update `README.md` (mention the inspector + the constraints/parameters caveats)
  and `CHANGELOG.md`.

## 4. Sequencing & parallelism

```
Phase 0 (InspectorData + capture)        ── data foundation
  └─ Phase 1 (thread through state)       ── needs 0
        Phase 1.5 (parameters spike)      ── needs 0/1; emulator; gates Phase 3 property UI
  ├─ Phase 2 (LayoutBoxDiagram)           ─┐ UI, can build in parallel with 1/1.5
  └─ Phase 3 (InspectorSheet)             ─┘ needs 0 (data shape) + 2 (diagram); property
                                              section finalized by 1.5's finding
        Phase 4 (button + wiring)         ── needs 1 + 3
        Phase 5 (sample + harden)         ── last
```

Phases 2 and 3's diagram work are independent of the capture spike and can proceed
in parallel; only the **property section** of the sheet is gated by Phase 1.5's
finding (parameters-present vs. modifiers-only).

## 5. Risks & mitigations

| Risk | Mitigation |
| --- | --- |
| `Group.parameters` empty for host code at runtime | Phase 1.5 spike before property UI; modifiers-only fallback keeps the feature valuable (spec §6.5). |
| `ParameterInformation` / `InspectableValue` shape drift across Compose | All contact stays in `CompositionInspector` behind the existing scoped `@OptIn`; tolerant readers (never throw); pinned BOM re-verified (base spec §10). |
| Constraints expected but unavailable | Documented omission with a UI note (spec §6.4); not attempted. |
| Diagram overflow / extreme aspect or gap asymmetry | Fixed height + letterbox + clamp; normalization unit-tested (Phase 2). |
| Snapshot staleness (composable rebuilt after selection) | Acceptable + simpler than Flutter: `asTree()` snapshot is frozen at selection; documented (spec §6.2, §9). |
| Release leakage | No public API change; all code in `:ui-commenter`; no-op untouched; Phase 5 re-confirms (base spec §11). |

## 6. Definition of done

All spec §12 acceptance criteria pass; the inspect button opens a read-only sheet
showing the diagram, identity, geometry, and modifier/parameter table with default
badges; the diagram degrades gracefully; theming follows the tool chrome; closing
returns to the panel with the selection intact; `lint` is clean; unit +
Robolectric tests are green; the no-op/release build links none of it; and the
sample demonstrates it on an emulator. Tracked item-by-item in
[`widget-inspector-tasks.md`](widget-inspector-tasks.md).
