package io.github.royhcj.uicommenter.capture

import android.util.Log
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.tooling.CompositionData
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.isDebugInspectorInfoEnabled
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.data.Group
import androidx.compose.ui.tooling.data.UiToolingDataApi
import androidx.compose.ui.tooling.data.asTree
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import org.junit.After
import org.junit.Before
import org.junit.Test
import io.github.royhcj.uicommenter.UiCommenterConfig

/**
 * Phase 2.5 capture spike (spec/plan §2.5): proves the experimental
 * `ui-tooling-data` read works end-to-end on a real composition.
 *
 * Finding from the spike: the Compose runtime only registers a composition's
 * slot table into an inspection set when [InspectableValue.isDebugInspectorInfoEnabled]
 * is on. With it enabled, the authoritative set of [CompositionData] is stored as
 * a view tag (`androidx.compose.ui.R.id.inspection_slot_table_set`) on the
 * `AndroidComposeView` — the same surface Layout Inspector consumes. We read that
 * set, walk the `Group` tree, and confirm a known composable's `File:line`, test
 * tag, and on-screen bounds resolve.
 */
@OptIn(UiToolingDataApi::class)
class CaptureSpikeTest {

    @Before
    fun enableInspector() {
        isDebugInspectorInfoEnabled = true
    }

    @After
    fun disableInspector() {
        isDebugInspectorInfoEnabled = false
    }

    @Test
    fun knownComposableResolvesToCorrectFileLineAndTag() {
        val scenario = ActivityScenario.launch(ComponentActivity::class.java)
        lateinit var activity: ComponentActivity
        scenario.onActivity {
            activity = it
            it.setContent { SpikeTarget() }
        }

        // Pump the main thread and poll until the slot-table set is populated.
        var groups: List<Group> = emptyList()
        repeat(40) {
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()
            val tables = readInspectionTables(activity)
            if (tables.isNotEmpty()) {
                groups = tables.flatMap { table -> table.asTree().flatten() }
                if (groups.any { g -> g.location?.sourceFile == THIS_FILE }) return@repeat
            }
            Thread.sleep(50)
        }

        assertThat(groups).isNotEmpty()

        // The call site of SpikeTarget lives in THIS file → source info should
        // point at CaptureSpikeTest.kt with a positive line number.
        val located = groups.filter { it.location?.sourceFile == THIS_FILE }
        assertThat(located).isNotEmpty()
        located.forEach { assertThat(it.location!!.lineNumber).isGreaterThan(0) }

        // Test-tag recovery via the inspector against the tagged Text's group.
        val inspector = CompositionInspector(UiCommenterConfig())
        val taggedGroup = groups.firstOrNull {
            inspector.resolve(it, emptyList()).testTag == SPIKE_TAG
        }
        assertThat(taggedGroup).isNotNull()

        val widget = inspector.resolve(taggedGroup!!, emptyList())
        assertThat(widget.testTag).isEqualTo(SPIKE_TAG)
        assertThat(widget.bounds.width).isGreaterThan(0f)

        scenario.close()
    }

    /**
     * Phase 1.5 spike (plan §3): log and assert the richer `InspectorData` snapshot
     * — `group.parameters` and `group.modifierInfo` rows — for a known composable,
     * confirming the property table has real data before the UI is built on it.
     *
     * Exit gate: the tagged `Text` yields at least a modifier list (it carries
     * `testTag`); parameters are logged so the modifiers-only fallback decision
     * (spec §6.5) can be made from the emulator output.
     */
    @Test
    fun knownComposableYieldsParameterAndModifierRows() {
        val scenario = ActivityScenario.launch(ComponentActivity::class.java)
        lateinit var activity: ComponentActivity
        scenario.onActivity {
            activity = it
            it.setContent { SpikeTarget() }
        }

        val inspector = CompositionInspector(UiCommenterConfig())
        var taggedGroup: Group? = null
        repeat(40) {
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()
            val tables = readInspectionTables(activity)
            if (tables.isNotEmpty()) {
                val groups = tables.flatMap { table -> table.asTree().flatten() }
                taggedGroup = groups.firstOrNull { g ->
                    inspector.resolve(g, emptyList()).testTag == SPIKE_TAG
                }
                if (taggedGroup != null) return@repeat
            }
            Thread.sleep(50)
        }

        assertThat(taggedGroup).isNotNull()
        val data = inspector.inspect(taggedGroup!!, emptyList())

        Log.i(TAG, "parameters (${data.parameters.size}):")
        data.parameters.forEach { Log.i(TAG, "  ${it.name} = ${it.value} (default=${it.isDefault})") }
        Log.i(TAG, "modifiers (${data.modifiers.size}):")
        data.modifiers.forEach { Log.i(TAG, "  ${it.name} [${it.value}]") }

        // Modifiers must be present — the Text carries at least Modifier.testTag.
        assertThat(data.modifiers).isNotEmpty()
        assertThat(data.modifiers.any { it.name.contains("testTag", ignoreCase = true) }).isTrue()
        assertThat(data.selectedBounds.width).isGreaterThan(0f)

        scenario.close()
    }

    /** Read the `inspection_slot_table_set` tag from the AndroidComposeView. */
    @Suppress("UNCHECKED_CAST")
    private fun readInspectionTables(activity: ComponentActivity): Set<CompositionData> {
        val tagId = androidx.compose.ui.R.id.inspection_slot_table_set
        val root = activity.window.decorView
        val composeView = findComposeView(root) ?: return emptySet()
        return (composeView.getTag(tagId) as? Set<CompositionData>) ?: emptySet()
    }

    private fun findComposeView(view: View): View? {
        if (view.javaClass.simpleName == "AndroidComposeView") return view
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                findComposeView(view.getChildAt(i))?.let { return it }
            }
        }
        return null
    }

    private fun Group.flatten(): List<Group> =
        buildList {
            add(this@flatten)
            children.forEach { addAll(it.flatten()) }
        }

    @Composable
    private fun SpikeTarget() {
        Column(modifier = Modifier.padding(8.dp)) {
            Text("spike", modifier = Modifier.testTag(SPIKE_TAG))
        }
    }

    private companion object {
        const val THIS_FILE = "CaptureSpikeTest.kt"
        const val SPIKE_TAG = "spike-tag"
        const val TAG = "CaptureSpike"
    }
}
