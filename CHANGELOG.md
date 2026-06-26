# Changelog

All notable changes to this project are documented here. The format is based on
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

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
- LeakCanary-style debug/release split: real `tw.larvata:ui-commenter` (debug) +
  `tw.larvata:ui-commenter-noop` (release) so release builds link no tooling
  classes and mount no overlay.
- `InspectorInitializer` ContentProvider enables Compose inspector info at
  process start (debug only), so capture works with no host code beyond the wrap.
- `:sample` demo app and unit/UI tests (prompt formatting, source
  classification, hit testing, controller transitions, panel/overlay behavior).
