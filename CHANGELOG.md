# Changelog

All notable changes to this project are documented here. The format is based on
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

## [Unreleased]

### Added
- **Widget Inspector**: a read-only diagnostic sheet opened from a ruler
  inspect button in the comment panel's identity block. Shows a Canvas box
  diagram (selected composable nested in its nearest local parent with `w`/`h`
  and per-side gaps), the identity + geometry sections, and the applied
  `Modifier.*` chain plus the composable's parameters, with default-valued
  parameters badged and de-emphasized. Layered above the comment panel; closing
  returns to it with the selection intact.
- Inspector data is an immutable `InspectorData` snapshot captured at selection
  time alongside the `SelectedWidget` (parent bounds/name, parameter & modifier
  `PropertyRow`s, clamped per-side gaps) — no second tree read, no staleness.

### Notes
- No public API change: all inspector code is internal to `:ui-commenter`; the
  `WidgetComment` public constructor is unchanged and `:ui-commenter-noop` /
  release builds link none of it.
- Honest Compose-vs-Flutter gaps: incoming `BoxConstraints` are not exposed by
  `ui-tooling-data` (omitted with a note); parameters depend on compiler source
  information, with a modifiers-only fallback when absent.

## [0.1.0] - 2026-06-26

Initial release. Compose port of the Flutter `ui_commenter` package.

### Added
- `UiCommenter` wrapping composable: tap any composable in a running **debug**
  build, highlight it, type a comment, and copy a structured prompt for a coding
  agent.
- Capture pipeline over `androidx.compose.ui.tooling.data`: geometric hit test
  (`WidgetLocator`) + source/name/test-tag/bounds resolution
  (`CompositionInspector`), isolated behind one `@OptIn(UiToolingDataApi)`.
- Multi-comment accumulation with prev/next navigation, trash, clear-all, and a
  single combined `Copy Prompt`.
- `UiCommenterConfig`: `appName`, `promptBuilder`, `highlightColor`,
  `localSourcePredicate`, `maxAncestors`, `colorScheme`.
- LeakCanary-style debug/release split: real `io.github.royhcj:ui-commenter` (debug) +
  `io.github.royhcj:ui-commenter-noop` (release) so release builds link no tooling
  classes and mount no overlay.
- `InspectorInitializer` ContentProvider enables Compose inspector info at
  process start (debug only), so capture works with no host code beyond the wrap.
- `:sample` demo app and unit/UI tests (prompt formatting, source
  classification, hit testing, controller transitions, panel/overlay behavior).
