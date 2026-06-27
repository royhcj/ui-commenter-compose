# Widget Inspector (Compose) — Feature Spec

## 1. Summary

The **Widget Inspector** is an in-app, **debug-only** detail view for the
composable the developer has currently selected in `ui-commenter`. Today the
comment sheet ([CommentPanel.kt](../ui-commenter/src/main/kotlin/io/github/royhcj/uicommenter/ui/CommentPanel.kt))
shows a compact identity block (Name / Tag / Path / File). This feature adds a
way to drill into a much richer view of the **same selected composable** — its
measured geometry, its relationship to its parent, the modifiers applied to it,
and its composable parameters — modelled on what Android Studio's **Layout
Inspector** and Flutter DevTools' **Widget Details / Layout Explorer** show.

The entry point is a small **inspect button** added to the top-right of the
identity block in the comment panel. Tapping it opens a **Widget Inspector
sheet**. The headline of that sheet is a **drawn box diagram with dimension
labels** that visualizes the selected composable nested inside its parent
(per-side gaps, width/height), plus scrollable sections for geometry, modifiers,
and parameters.

This is the Compose port of the Flutter `ui_commenter` Widget Inspector (see
`../../ui-commenter-flutter/ui-commenter-flutter/docs/widget-inspector.md`). The
*surface* is identical; the *data source* changes to use the same composition
`Group` tree the rest of this package already reads (spec
[ui-commenter.md](ui-commenter.md) §6), instead of Flutter's live
`Element`/`RenderObject`. The analogies line up directly:

| Flutter DevTools source | Compose source (this package) |
| --- | --- |
| `RenderBox.size` / `localToGlobal` | `Group.box` (`IntRect`, root pixels) |
| Parent `RenderBox` via `box.parent` | nearest **local** ancestor `Group.box` (already walked by `WidgetLocator`) |
| `BoxParentData.offset` (offset in parent) | derived: child `box.topLeft` − parent `box.topLeft` |
| `BoxConstraints` (`box.constraints`) | **not exposed** by `ui-tooling-data` — degraded (see §6.4) |
| `widget.toDiagnosticsNode().getProperties()` | `Group.parameters` (`ParameterInformation`: `name`, `value`, `fromDefault`) |
| `DiagnosticsNode.isDefault` → "default" badge | `ParameterInformation.fromDefault` → "default" badge |
| `debugFillProperties` extras | `Group.modifierInfo` → applied modifier chain (`InspectableValue`) |

This is a purely **read-only, in-app diagnostic surface**. It produces no prompt
output and changes nothing about the existing capture or copy pipeline. It is
gated behind the same debug-only flag and no-op split as the rest of the tool, so
release builds link nothing.

## 2. Goals

- Add an **inspect button** to the top-right of the identity block in the comment
  panel ([CommentPanel.kt](../ui-commenter/src/main/kotlin/io/github/royhcj/uicommenter/ui/CommentPanel.kt),
  `IdentityBlock`).
  - Circular `IconButton` using the tool accent, icon **`Icons.Default.Straighten`**
    (ruler — pairs with the box-diagram emphasis), tooltip/`contentDescription`
    "Inspect widget". Matches the Flutter package's resolved choice (§11.4 there).
  - Tap opens the Widget Inspector sheet for the **currently selected** composable
    (`controller.current`).
- Provide a **Widget Inspector sheet** that, for the selected composable, shows:
  1. A **box diagram with dimension labels** — the composable drawn inside its
     nearest local parent, with per-side gaps and the composable's own width ×
     height, mirroring the Layout Inspector / DevTools layout box (§5.2).
  2. The composable's **identity** (Name, Tag, Path, File:line) — reusing the
     existing `SelectedWidget` data.
  3. The composable's **measured geometry** (size, global offset, parent box,
     per-side gaps).
  4. The composable's **modifiers** (the `Modifier.*(...)` chain) and
     **parameters** (`name → value`, with a "default" marker when a parameter is
     at its default), the Compose analog of DevTools' properties table.
- Reuse the existing theming (own `MaterialTheme` chrome + `config.colorScheme` /
  `isSystemInDarkTheme()`, accent `config.highlightColor`) so the sheet looks
  native to the tool.
- Stay **debug-only** and read-only; **no new public API** is required of host
  apps (no change to `UiCommenter` / `UiCommenterConfig` signatures).

## 3. Non-Goals

- **No editing** of values from the inspector — strictly read-only.
- **No full composition tree browser.** We inspect the one selected composable
  plus its nearest local parent (for the diagram), not the whole `Group` tree.
- **No new capture mechanism.** The inspector reads from the **same**
  `Group`/`SelectedWidget` already produced by the capture pipeline; it does not
  introduce a second selection model or a second tree read.
- **No release/profile support.** Like the rest of the tool, the inspector
  depends on `ui-tooling-data` and Compose source information, which exist only in
  debug; the no-op artifact carries none of it.
- **No persistence.** The inspector is a transient view over the live selection;
  its data is the snapshot captured at selection time (§6.2).
- **No incoming `BoxConstraints`.** `ui-tooling-data` does not surface them; we
  show box-derived geometry only (§6.4). This is an honest Compose-vs-Flutter
  difference, like file-name-vs-full-path in the base spec.

## 4. Reference: what DevTools / Layout Inspector show

### 4.1 Layout Explorer (the box diagram)
A nested-box visualization of the selected node within its parent:
- An **outer box** labelled with the **parent**'s name.
- An **inner box** labelled with the **selected** node's name, drawn
  proportionally inside the parent, with a hatched/striped fill for the
  surrounding gap region.
- **Dimension labels**: the selected node's own **`w=`** / **`h=`**, and the
  **gap on each side** (top, bottom, left, right) between it and the parent's box.
- A small **numeric restatement** beneath: width, height, top/bottom/left/right.

### 4.2 Properties / details
A scrollable table of the node's properties: each row is **name → value**,
monospace, with values at their **default** badged and de-emphasized. DevTools
also shows render-object info (size, offset, constraints). We fold the available
subset into our **Geometry** section (§5.4) and reproduce the property table from
**parameters + modifiers** (§5.5).

## 5. Complete list of what our inspector shows

Ordered top-to-bottom in the sheet.

### 5.1 Header
- Sheet title: **"Widget Inspector"** with the ruler icon.
- The selected composable's **name** as a prominent heading (e.g. `Button`).
- A close affordance (outside-tap barrier + explicit close button), consistent
  with the comment panel's dismiss behavior.

### 5.2 Layout box diagram (headline)
A Compose **`Canvas`**-drawn diagram (the Compose analog of Flutter's
`CustomPainter`; see §7.3) showing:
- **Parent box** labelled with the nearest local parent's name.
- **Selected box** nested inside, proportionally placed, with a hatched fill for
  the surrounding gap region.
- **Selected dimensions** inside its box: `w=<width>` and `h=<height>` (pixels,
  one decimal).
- **Per-side gap labels** between the selected box and the parent box: `top`,
  `bottom`, `left`, `right`.
- A small **legend / numeric restatement** beneath the diagram.
- Graceful fallback when the parent is unavailable or geometry is empty: draw the
  selected box alone with just `w`/`h`, or show a "geometry unavailable" note
  (§9).

### 5.3 Identity (reuses existing data — no recompute)
- **Name** — `selected.name`.
- **Tag** — `selected.testTag` (omitted when null/blank).
- **Path** — `selected.ancestry` joined with ` › `.
- **File** — `selected.relativeLocation` (or the existing
  "(source location unavailable)" hint).

### 5.4 Geometry
Derived from the captured `Group.box` values (§6.3):
- **Size** — `width × height` of `selected.bounds`.
- **Global offset** — `selected.bounds.topLeft` in root/window coordinates.
- **Parent box** — the nearest local parent's bounds (when present).
- **Per-side gaps** — top/bottom/left/right between the selected box and the
  parent box (the same numbers as the diagram).
- **Constraints** — **not available** in Compose tooling data; omitted with a
  one-line note rather than faked (§6.4).

### 5.5 Modifiers & parameters (the property table)
The Compose analog of DevTools' property tree, split into two labelled groups:
- **Modifiers** — the `Modifier.*` chain from `Group.modifierInfo`, one row per
  element, recovered via `InspectableValue` (`nameFallback` + its
  `inspectableElements` name/value pairs), e.g. `padding`, `size`, `background`,
  `testTag`. Best-effort and tolerant of version drift (same approach the existing
  `CompositionInspector.testTagOf` already uses).
- **Parameters** — the composable's call parameters from `Group.parameters`
  (`ParameterInformation`): one **name → value** row each, monospace.
  - Parameters reported with **`fromDefault == true`** get a **"default" badge**
    and are visually de-emphasized; explicitly-passed parameters render normally
    (direct analog of Flutter's `DiagnosticLevel.fine` / `isDefault`).
- Long lists scroll within the sheet; long values ellipsize per row (§9).

### 5.6 Optional extras (nice-to-have)
- **Group kind** (`CallGroup` / `NodeGroup`) when useful for layout debugging.
- **Depth** — number of local ancestors walked (`ancestry.size`).
- A **copy** button to put the file location or the full geometry/property dump on
  the clipboard (handy for pasting into an agent prompt manually). Reuses the
  overlay's existing clipboard writer.

## 6. Data sources

The inspector needs slightly more than `SelectedWidget` carries today
(parameters, modifier rows, the parent box). All of it is already present on the
`Group`/path that `WidgetLocator` produces during a normal tap — we just need to
**retain a snapshot of it**. Three points, in order of preference:

### 6.1 Reuse `SelectedWidget` for identity + geometry (already captured)
`name`, `testTag`, `ancestry`, `relativeLocation`, and `bounds` are already on
[SelectedWidget.kt](../ui-commenter/src/main/kotlin/io/github/royhcj/uicommenter/model/SelectedWidget.kt)
and require no changes. They feed §5.3 and the selected box of the diagram.

### 6.2 Capture an `InspectorData` snapshot at selection time
The richer data (parent box, modifier rows, parameter rows) comes from the
`Group` and its ancestor `path`, which `WidgetLocator.locate` already holds at tap
time but currently discards after `CompositionInspector.resolve`.

**Proposed change (mirrors the Flutter "store the element" recommendation, but
snapshot instead of live):** because `CompositionData.asTree()` already returns an
**immutable snapshot**, we compute a small, immutable `InspectorData` from the hit
`Group` + nearest local parent **at selection time** and carry it alongside the
`SelectedWidget`. This:
- keeps the single tree-read (no second walk, no second selection model);
- avoids any "defunct element / rebuilt since selection" concern that the Flutter
  port has to handle — the snapshot is frozen at selection;
- does the extra parameter/modifier extraction eagerly, which is cheap (it is the
  same `modifierInfo`/`InspectableValue` reflection already used for `testTag`).

`InspectorData` is **internal** (no public API change). It is attached to the
internal selection flow; the simplest carrier is an internal field on
`WidgetComment` (the Compose analog of Flutter storing `Element?` on
`WidgetComment`) — public class, internal property, so it does not widen the
exported API.

> Alternative considered — lazy recompute at inspect time: not viable here. The
> tap point is gone by inspect time and re-reading the live view would need a new
> hit test. Snapshot-at-selection is both simpler and more correct for Compose.

### 6.3 Geometry from `Group.box`
All boxes are `IntRect` in **root/window pixels** (already how `SelectedWidget.bounds`
is produced in `CompositionInspector.boundsOf`).
- **Selected size / offset**: from `selected.bounds`.
- **Parent box**: the box of the **nearest local ancestor** in the hit `path`
  (`WidgetLocator` already filters the path to local ancestors). Skip non-local
  wrappers so the diagram shows a meaningful host-code parent, not a framework
  `Layout`.
- **Per-side gaps**: `parent.left − child.left` (left), `child.right − parent.right`
  ... i.e. the inset of the child rect within the parent rect on each side. Clamp
  negatives to 0 and note when the child is not fully contained (rare; e.g.
  overflow / different subcomposition).

### 6.4 Constraints are unavailable (honest degradation)
Flutter reads `RenderBox.constraints`; `ui-tooling-data`'s `Group` exposes
geometry (`box`) and parameters/modifiers but **not** the incoming
`BoxConstraints`. The Geometry section omits constraints with a short note rather
than inventing them. Size, offset, parent box, and per-side gaps fully cover the
box-diagram use case without them.

### 6.5 Parameters & modifiers (the property rows)
- **Parameters:** `Group.parameters` yields `ParameterInformation { name, value,
  fromDefault, static, compared, inlineClass }`. We map each to a row
  `(name, value.toString(), isDefault = fromDefault)`. Read behind the existing
  scoped `@OptIn(UiToolingDataApi::class)`, tolerant (missing → empty list, never
  throws). Present only when source information populated them.
- **Modifiers:** `Group.modifierInfo` (already read for `testTag`). For each
  `ModifierInfo.modifier`, when it is an `InspectableValue`, emit a row from
  `nameFallback` + its `inspectableElements`; otherwise fall back to the class
  simple name. Same tolerance as `CompositionInspector.testTagOf`.

## 7. UI / rendering details

### 7.1 Inspect button
- Location: top-right of the identity block in `CommentPanel` `IdentityBlock`. The
  block becomes a `Row` of `[Column(identity lines).weight(1f), inspectButton]`.
- Shape: circular `IconButton` (or `FilledTonalIconButton` for a subtle raised
  look on the accent), icon `Icons.Default.Straighten`, `contentDescription`
  "Inspect widget", test tag `uicommenter_inspect`.
- Wired through a new `onInspect: () -> Unit` callback on `CommentPanel`, supplied
  by `CommenterOverlay`.

### 7.2 The sheet
- A second sheet layered **above** the comment panel (stack, not replace),
  reusing the comment panel's `Surface` + elevation conventions and the overlay's
  own `MaterialTheme` chrome (§8).
- An **outside-tap barrier** dismisses the inspector and returns to the comment
  panel with the **same composable still selected and highlighted**.
- Body is scrollable (`Column` + `verticalScroll`, or `LazyColumn`) since
  parameters/modifiers can be long; the box diagram pinned near the top.
- Both the comment panel and inspector sheet can be open at once (inspector on
  top); closing the inspector reveals the panel underneath unchanged.

### 7.3 Box diagram (`Canvas`)
- A composable `LayoutBoxDiagram` backed by a Compose **`Canvas`** (the package's
  highlight already uses `Canvas`/`drawRect`, so this fits the existing style; no
  `CustomPainter` analog needed).
- Inputs: selected rect, parent rect (both normalized into the diagram's
  coordinate space), and theme colors.
- Draws: parent border + label, hatched gap region, selected border + label,
  `w`/`h` text inside the selected box, and the four side-gap labels in the
  gutters.
- Colors from the tool theme: accent (`config.highlightColor` /
  `colorScheme.primary`) for the selected box; muted `outline` /
  `surfaceContainerHighest` for the parent and hatching.
- Fixed diagram height (≈180–220.dp); letterbox the real aspect ratio inside it;
  never overflow. Clamp/scale gracefully for extreme aspect ratios or large
  asymmetric gaps (§9).

## 8. Theming

The inspector sheet renders inside the overlay's existing tool `MaterialTheme`
([CommenterOverlay.kt](../ui-commenter/src/main/kotlin/io/github/royhcj/uicommenter/ui/CommenterOverlay.kt),
`toolScheme` from `config.colorScheme` else `isSystemInDarkTheme()`), so it
follows the host light/dark intent with the configured override. The diagram pulls
all colors from `MaterialTheme.colorScheme` plus `config.highlightColor`, the same
pattern used by the select hint and the selection highlight, so it tracks
brightness automatically.

## 9. Edge cases & fallbacks

- **Empty / `Rect.Zero` bounds** → show identity + parameters/modifiers only; hide
  the diagram or show the lone selected box with a "geometry unavailable" note.
- **No local parent** (selected is the outermost local group) → draw the selected
  box alone, no gap labels; Geometry omits the parent box.
- **Child not fully inside parent** (negative gap; e.g. overflow or a different
  subcomposition root) → clamp gap labels to 0 and mark the side as approximate.
- **No source information** (parameters/modifiers empty; source info disabled) →
  identity still shows name/tag/path; File shows the existing degraded hint; the
  property sections show a "no parameters captured" note. Geometry (`box`) is
  independent and almost always present.
- **Constraints** → always omitted with the §6.4 note (not available in Compose).
- **Very long parameter/modifier values** (e.g. a big lambda or color list) →
  ellipsize per row with `maxLines`; never let a row blow out the sheet width.
- **Large asymmetric gaps** → place side labels in the gutter, not on the line;
  keep them legible at any scale.

## 10. Implementation sketch (suggested file layout)

New files (all in `:ui-commenter`, all `internal` — no public API change):

- `model/InspectorData.kt` — immutable snapshot: parent bounds, selected bounds,
  `List<PropertyRow>` for parameters and for modifiers, group-kind/meta. (Holds a
  small `PropertyRow(name, value, isDefault)`.)
- `ui/WidgetInspectorSheet.kt` — the sheet UI (header, diagram, identity,
  geometry, modifier/parameter sections, close + optional copy).
- `ui/LayoutBoxDiagram.kt` — the `Canvas` box diagram.

Edits:

- `capture/CompositionInspector.kt` — add `inspect(group, localAncestors)
  -> InspectorData`: parent box from the nearest local ancestor, parameter rows
  from `group.parameters`, modifier rows from `group.modifierInfo`. Reuses the
  existing scoped `@OptIn` and tolerant readers.
- `capture/WidgetLocator.kt` — `locate` returns/attaches the `InspectorData`
  alongside the `SelectedWidget` (it already holds the hit `Group` + local path).
- `model/WidgetComment.kt` — carry an `internal val inspector: InspectorData?`
  (debug-only, not part of the prompt) — analog of Flutter storing `Element?`.
- `CommenterController.kt` — add inspector-sheet visibility state
  (`inspectorVisible` + `openInspector()` / `closeInspector()`), independent of
  `panelVisible`.
- `ui/CommentPanel.kt` — add the inspect button + `onInspect` callback to
  `IdentityBlock`.
- `ui/CommenterOverlay.kt` — wire `onInspect` to `controller.openInspector()`;
  render `WidgetInspectorSheet` above the panel when `inspectorVisible`, with an
  outside-tap barrier.

`:ui-commenter-noop` needs **no change** — there is no public API addition; the
no-op `UiCommenter` stays bare `content()`.

A future `UiCommenterConfig.enableInspector` (default `true`) could gate the
button, but is **not** added in v1 to keep the public API frozen.

## 11. Open questions — resolved

1. **Property source** — **Resolved: `Group.parameters` + `Group.modifierInfo`.**
   `ParameterInformation.fromDefault` drives the "default" badge (direct analog of
   Flutter's `DiagnosticLevel.fine`). Modifiers add the layout-relevant chain.
   Both already sit behind the one scoped `@OptIn(UiToolingDataApi::class)` and the
   existing tolerant readers — no new tooling coupling.
2. **Constraints** — **Resolved: omit.** Not exposed by `ui-tooling-data`; shown
   as a one-line "not available in Compose tooling" note. Documented Compose
   difference (§6.4).
3. **Sheet vs. replace** — **Resolved: stack above.** Second sheet over the
   comment panel with an outside-tap barrier; dismissing returns to the panel with
   the selection intact.
4. **Live updates** — **Resolved: snapshot at selection time.** `asTree()` is
   already an immutable snapshot, so we freeze `InspectorData` when the composable
   is selected; no while-open refresh, no defunct-element handling.
5. **Inspect icon** — **Resolved: `Icons.Default.Straighten`** (ruler), matching
   the Flutter package and distinct from the FAB set
   (`TouchApp`/`Edit`/`Close`). The sheet header reuses the same icon.
6. **Public API** — **Resolved: none added.** Everything is internal;
   `UiCommenter`/`UiCommenterConfig` and the no-op are unchanged.

## 12. Acceptance criteria

- An **inspect button** (ruler icon) appears at the top-right of the identity
  block in the comment panel and opens the Widget Inspector sheet for the current
  selection; the comment panel state is untouched underneath.
- The sheet renders, for the selected composable: the **box diagram** (selected
  nested in its local parent with `w`/`h` and per-side gaps), the **identity**
  block, the **geometry** section (size, global offset, parent box, gaps), and the
  **modifiers + parameters** sections.
- **Parameters at their default** carry a "default" badge and are de-emphasized;
  explicitly-set parameters render normally.
- The diagram degrades gracefully: lone selected box when there is no local
  parent; "geometry unavailable" when bounds are empty.
- The inspector is **read-only**: no prompt output, no change to the comment list,
  capture, or copy pipeline.
- Theming follows the tool chrome (`config.colorScheme` / dark-mode /
  `config.highlightColor`).
- Dismissing the inspector returns to the comment panel with the same composable
  selected and highlighted.
- **No public API change**: host apps need no edits; `:ui-commenter-noop` is
  unchanged and release builds link none of the inspector code.
- Library `assembleDebug` + `lint` pass clean (the existing `@OptIn` excepted);
  the sample app demonstrates the inspector on real composables on an emulator.
