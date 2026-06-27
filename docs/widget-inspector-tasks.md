# Widget Inspector (Compose) — Task Checklist

Actionable breakdown of [`widget-inspector-plan.md`](widget-inspector-plan.md).
Phases match the plan. Each task notes its file/module and the acceptance check it
serves (spec [`widget-inspector.md`](widget-inspector.md) §12). Check items off as
they land; keep `main` green (`assembleDebug` + tests) after each.

Legend: `[ ]` todo · `[~]` in progress · `[x]` done.

---

## Phase 0 — InspectorData model + capture extension

- [x] `model/InspectorData.kt` (internal, immutable): `parentBounds: Rect?`,
      `selectedBounds: Rect`, `parameters: List<PropertyRow>`,
      `modifiers: List<PropertyRow>`, optional group-kind/meta.
- [x] `PropertyRow(name: String, value: String, isDefault: Boolean)` (internal).
- [x] `CompositionInspector.inspect(group, localAncestors) → InspectorData` behind
      the **existing** scoped `@OptIn(UiToolingDataApi::class)`.
- [x] Parent box = nearest local ancestor's `box`; per-side gaps computed (clamp
      negatives). *(spec §6.3)*
- [x] Parameter rows from `group.parameters` (`name`/`value`/`fromDefault →
      isDefault`), tolerant (missing → empty, never throws). *(spec §6.5)*
- [x] Modifier rows from `group.modifierInfo` reusing the `InspectableValue`
      extraction pattern from `testTagOf`. *(spec §6.5)*
- [x] **Tests (JVM):** `ParameterInformation`/`InspectableValue` → `PropertyRow`
      mapping; `fromDefault` badge flag; per-side gap math; tolerant empties.
      *(AC: properties table, default badge)*

## Phase 1 — Thread the snapshot through capture → state

- [x] `WidgetLocator.locate` builds `InspectorData` from the hit `Group` + local
      path and carries it alongside the `SelectedWidget` (no `SelectedWidget`
      change).
- [x] `model/WidgetComment.kt`: add `internal val inspector: InspectorData?`
      (no exported API change). *(spec §6.2, §10)*
- [x] `CommenterController`: `inspectorVisible` state + `openInspector()` /
      `closeInspector()`, independent of `panelVisible`; reset on
      `clearAll`/`trashCurrent`/`hidePanel` as appropriate.
- [x] **Tests (JVM):** open/close transitions; `closeInspector` leaves list,
      index, and highlight intact. *(AC: dismiss returns with selection intact)*

## Phase 1.5 — Parameters spike on a real composition (emulator)

- [x] Extend `CaptureSpikeTest` (`connectedDebugAndroidTest`) to log
      `group.parameters` + `modifierInfo` rows for a known sample composable.
- [~] **Exit gate:** a known composable yields a sensible parameter/modifier list
      with `fromDefault` populated. If parameters are empty for host code, fall
      back to **modifiers-only** in the property section and note it in the spec.
      *(AC: properties table — proven before UI)*
      — Test written + compiles; awaiting an emulator/device run (no `adb` in this
      env). The property UI already degrades to a "no parameters captured" note,
      so the modifiers-only fallback is in place regardless of the finding.

## Phase 2 — LayoutBoxDiagram (`Canvas`)

- [x] `ui/LayoutBoxDiagram.kt`: `Canvas` drawing parent box + label, hatched gap
      region, selected box + label, `w`/`h` text, four side-gap labels. *(spec
      §5.2, §7.3)*
- [x] Fixed height (≈180–220.dp), letterboxed aspect, clamped for extreme
      ratios / asymmetric gaps. *(spec §9)*
- [x] Colors from the tool theme (accent + muted parent/hatch). *(spec §8)*
- [x] Extract rect→diagram-space normalization into a pure, testable function.
- [x] **Tests (JVM):** normalization/scaling + gap clamping. *(AC: diagram
      geometry, graceful degradation)*

## Phase 3 — WidgetInspectorSheet

- [x] `ui/WidgetInspectorSheet.kt`: header (title + ruler icon + name + close),
      diagram, identity, geometry, modifiers + parameters sections.
- [x] Geometry section: size, global offset, parent box, per-side gaps;
      constraints **omitted with a note** (not available). *(spec §5.4, §6.4)*
- [x] Property rows monospace; **default** parameters badged + de-emphasized.
      *(spec §5.5)*
- [x] Controlled/stateless: `SelectedWidget` + `InspectorData` + `onClose`
      (+ optional `onCopy`); renders inside the overlay tool `MaterialTheme`.
- [x] Fallbacks: no parent → lone box, no gaps; empty bounds → "geometry
      unavailable"; empty parameters → "no parameters captured" note. *(spec §9)*
- [x] Test tags for sheet + key rows (e.g. `uicommenter_inspector_sheet`).

## Phase 4 — Inspect button + overlay wiring

- [x] `ui/CommentPanel.kt`: circular ruler `IconButton` in `IdentityBlock`
      (`Row[Column(identity).weight(1f), inspectButton]`) + `onInspect` callback;
      test tag `uicommenter_inspect`. *(spec §7.1)*
- [x] `ui/CommenterOverlay.kt`: `onInspect = controller::openInspector`; render
      `WidgetInspectorSheet` above the panel when `inspectorVisible`, with an
      outside-tap barrier; `onClose = controller::closeInspector`; optional copy
      via the existing clipboard writer. *(spec §7.2)*
- [x] **Tests (Compose UI / Robolectric):** inspect button opens the sheet; sheet
      shows name/geometry/property rows; default badge present; close returns to
      the panel with selection intact. *(AC: button opens sheet, read-only,
      dismiss intact)*

## Phase 5 — Sample + harden

- [x] Add a sample composable with explicit + default parameters and a few
      modifiers for a rich inspector table. (`InspectorDemoCard` in the sample.)
- [x] **Manual (emulator):** select → inspect → diagram matches on-screen layout;
      parameters/modifiers read correctly; default badge shows; close returns
      cleanly. *(AC: emulator demo)* — VERIFIED on Medium_Phone_API_36.1: diagram,
      identity, geometry (incl. parent box + gaps), and the parameter table with
      default badges all render live. **Finding:** `Group.parameters` IS populated
      for host composables (Phase 1.5 unknown resolved — full table, no
      modifiers-only fallback needed). **Open gap:** the hit groups are Compose
      `CallGroup`s whose `Group.modifierInfo` is empty, so the dedicated Modifiers
      section always shows "No modifiers captured" — the modifier chain instead
      shows up as the `modifier` *parameter*. Follow-up: source modifiers from the
      group's layout node / `NodeGroup` descendant rather than the CallGroup.
- [x] `./gradlew lint` → zero warnings (existing `@OptIn` excepted). ("No Issues
      Found".)
- [x] Re-confirm release/no-op links none of the inspector code (all in
      `:ui-commenter`; no-op untouched). *(AC: release safety / no API change)*
- [x] Update `README.md` (inspector overview + constraints/parameters caveats)
      and `CHANGELOG.md`.

---

## Acceptance criteria coverage (spec §12)

| Criterion | Covered by |
| --- | --- |
| Inspect button opens sheet; panel untouched underneath | Phases 1, 4 |
| Sheet shows diagram + identity + geometry + modifiers/parameters | Phases 2, 3 |
| Default parameters badged + de-emphasized | Phases 0, 3 |
| Diagram degrades (no parent / empty bounds) | Phases 2, 3 |
| Read-only: no prompt/capture/copy-pipeline change | Phases 0–4 (additive) |
| Theming follows tool chrome | Phases 2, 3 |
| Dismiss returns with selection + highlight intact | Phases 1, 4 |
| No public API change; no-op + release link nothing new | Phases 1, 5 |
| `lint` clean; sample demonstrates on emulator | Phases 1.5, 5 |
