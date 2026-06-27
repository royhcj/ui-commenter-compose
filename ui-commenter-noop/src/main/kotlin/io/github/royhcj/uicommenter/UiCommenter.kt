package io.github.royhcj.uicommenter

import androidx.compose.runtime.Composable

/**
 * No-op implementation linked into release builds. Identical signature to the
 * real [UiCommenter]; the body is just [content], with no overlay, no
 * `pointerInput`, and no tooling calls (spec §11, LeakCanary-style split).
 */
@Composable
fun UiCommenter(
    enabled: Boolean = true,
    config: UiCommenterConfig = UiCommenterConfig(),
    content: @Composable () -> Unit,
) {
    content()
}
