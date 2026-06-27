package io.github.royhcj.uicommenter.capture

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import io.github.royhcj.uicommenter.model.SourceContext

class SourceClassifierTest {

    @Test
    fun `app source file is local`() {
        val ctx = SourceContext(fileName = "HomeScreen.kt", packageHash = 123, name = "HomeScreen")
        assertThat(SourceClassifier.builtInIsLocal(ctx)).isTrue()
    }

    @Test
    fun `framework file is not local`() {
        val ctx = SourceContext(fileName = "Button.kt", name = "Button")
        assertThat(SourceClassifier.builtInIsLocal(ctx)).isFalse()
    }

    @Test
    fun `own chrome file is not local`() {
        val ctx = SourceContext(fileName = "CommenterOverlay.kt", name = "CommenterOverlay")
        assertThat(SourceClassifier.builtInIsLocal(ctx)).isFalse()
    }

    @Test
    fun `missing source file is not local`() {
        val ctx = SourceContext(fileName = null, name = "SomeGroup")
        assertThat(SourceClassifier.builtInIsLocal(ctx)).isFalse()
    }

    @Test
    fun `blank source file is not local`() {
        val ctx = SourceContext(fileName = "   ", name = "SomeGroup")
        assertThat(SourceClassifier.builtInIsLocal(ctx)).isFalse()
    }

    @Test
    fun `predicate override wins over heuristic`() {
        val frameworkCtx = SourceContext(fileName = "Button.kt", name = "Button")
        // Override forces it local even though the heuristic says framework.
        assertThat(SourceClassifier.isLocal(frameworkCtx) { true }).isTrue()

        val appCtx = SourceContext(fileName = "HomeScreen.kt", name = "HomeScreen")
        // Override forces it non-local even though the heuristic says local.
        assertThat(SourceClassifier.isLocal(appCtx) { false }).isFalse()
    }

    @Test
    fun `null predicate falls back to heuristic`() {
        val ctx = SourceContext(fileName = "HomeScreen.kt", name = "HomeScreen")
        assertThat(SourceClassifier.isLocal(ctx, predicate = null)).isTrue()
    }
}
