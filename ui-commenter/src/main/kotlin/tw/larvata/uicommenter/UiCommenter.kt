package tw.larvata.uicommenter

import androidx.compose.runtime.Composable

/**
 * The single entry point of the library. Wrap your top-level content once,
 * inside your app's `MaterialTheme` if you want the tool chrome to read it.
 *
 * The overlay mounts only when `enabled && BuildConfig.DEBUG`. In a release
 * build the [tw.larvata.uicommenter] (no-op) artifact is linked instead and this
 * reduces to calling [content] directly.
 *
 * NOTE (Phase 0): this is the scaffold stub. It currently only enforces the
 * debug/enabled gate and renders [content]; the overlay is wired in Phase 6.
 *
 * @param enabled the host app's dev flag (e.g. `BuildConfig.DEBUG` or a debug-menu toggle).
 * @param config tuning knobs; see [UiCommenterConfig].
 * @param content the app content to wrap.
 */
@Composable
fun UiCommenter(
    enabled: Boolean = true,
    config: UiCommenterConfig = UiCommenterConfig(),
    content: @Composable () -> Unit,
) {
    if (!enabled || !BuildConfig.DEBUG) {
        content()
        return
    }
    // TODO(Phase 6): provide LocalInspectionTables and mount CommenterOverlay.
    content()
}
