package io.github.royhcj.uicommenter

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.AnnotatedString
import io.github.royhcj.uicommenter.capture.CompositionInspector
import io.github.royhcj.uicommenter.capture.WidgetLocator
import io.github.royhcj.uicommenter.ui.CommenterOverlay

/**
 * The single entry point of the library. Wrap your top-level content once,
 * inside your app's `MaterialTheme` if you want the tool chrome to read it.
 *
 * The overlay mounts only when `enabled && BuildConfig.DEBUG`. In a release
 * build the no-op artifact is linked instead and this reduces to calling
 * [content] directly — no overlay, no `pointerInput`, no tooling calls.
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

    val view = LocalView.current
    val clipboard = LocalClipboardManager.current
    val controller = remember { CommenterController() }
    val inspector = remember(config) { CompositionInspector(config) }
    val locator = remember(inspector) { WidgetLocator(inspector) }

    CommenterOverlay(
        config = config,
        controller = controller,
        selectAt = { point -> locator.locateAt(view, point) },
        copyToClipboard = { text -> clipboard.setText(AnnotatedString(text)) },
        content = content,
    )
}
