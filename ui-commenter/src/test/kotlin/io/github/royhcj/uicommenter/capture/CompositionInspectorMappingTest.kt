package io.github.royhcj.uicommenter.capture

import androidx.compose.ui.platform.InspectableValue
import androidx.compose.ui.platform.ValueElement
import androidx.compose.ui.tooling.data.ParameterInformation
import androidx.compose.ui.tooling.data.UiToolingDataApi
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * Pure JVM tests for the parameter/modifier → [PropertyRow] mapping (plan Phase 0).
 * The reflective read off a live `Group` is covered by the emulator spike + the
 * Robolectric render; here we pin the mapping rules on constructed fixtures.
 */
@OptIn(UiToolingDataApi::class)
class CompositionInspectorMappingTest {

    private fun param(
        name: String,
        value: Any?,
        fromDefault: Boolean = false,
    ) = ParameterInformation(
        name = name,
        value = value,
        fromDefault = fromDefault,
        static = false,
        compared = false,
        inlineClass = null,
        stable = false,
    )

    @Test
    fun `parameter maps name value and fromDefault badge`() {
        val row = toPropertyRow(param("text", "Hello", fromDefault = false))
        assertThat(row.name).isEqualTo("text")
        assertThat(row.value).isEqualTo("Hello")
        assertThat(row.isDefault).isFalse()

        val def = toPropertyRow(param("enabled", true, fromDefault = true))
        assertThat(def.isDefault).isTrue()
    }

    @Test
    fun `null parameter value renders as null literal`() {
        assertThat(toPropertyRow(param("onClick", null)).value).isEqualTo("null")
    }

    @Test
    fun `blank parameter name falls back to placeholder`() {
        assertThat(toPropertyRow(param("", 1)).name).isEqualTo("(arg)")
    }

    private class FakeInspectable(
        private val fallback: String?,
        private val elements: List<ValueElement>,
    ) : InspectableValue {
        override val nameFallback: String? get() = fallback
        override val inspectableElements: Sequence<ValueElement> get() = elements.asSequence()
    }

    @Test
    fun `inspectable modifier joins its elements as the value`() {
        val row = toModifierRow(
            FakeInspectable(
                "padding",
                listOf(ValueElement("all", "8.dp")),
            ),
        )
        assertThat(row).isNotNull()
        assertThat(row!!.name).isEqualTo("padding")
        assertThat(row.value).isEqualTo("all=8.dp")
    }

    @Test
    fun `inspectable modifier with multiple elements joins them`() {
        val row = toModifierRow(
            FakeInspectable(
                "size",
                listOf(ValueElement("width", "100.dp"), ValueElement("height", "40.dp")),
            ),
        )!!
        assertThat(row.value).isEqualTo("width=100.dp, height=40.dp")
    }

    private class PlainModifier

    @Test
    fun `non-inspectable modifier falls back to class simple name`() {
        val row = toModifierRow(PlainModifier())
        assertThat(row).isNotNull()
        assertThat(row!!.name).isEqualTo("PlainModifier")
        assertThat(row.value).isEmpty()
    }

    @Test
    fun `modifier with no resolvable simple name is dropped`() {
        assertThat(toModifierRow(object {})).isNull()
    }
}
