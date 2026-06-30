package io.github.royhcj.uicommenter.sample

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.ElevatedButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import io.github.royhcj.uicommenter.UiCommenter
import io.github.royhcj.uicommenter.UiCommenterConfig

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme {
                UiCommenter(
                    enabled = BuildConfig.DEBUG,
                    config = UiCommenterConfig(
                        appName = "UI Commenter Sample app",
                        colorScheme = darkColorScheme(),
                    ),
                ) {
                    SampleScreen()
                }
            }
        }
    }
}

@Composable
fun SampleScreen() {
    Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(innerPadding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("UI Commenter sample", style = MaterialTheme.typography.headlineMedium)
            HomeSummaryCard()
            Button(
                onClick = {},
                modifier = Modifier.testTag("refresh"),
            ) {
                Text("Refresh")
            }
            ButtonRow()
            ChipRow()
            ProfileListItem()
            // Rich target for the Widget Inspector: explicit + default params and
            // several modifiers (padding/size/background/testTag) make for a varied
            // property table and a clear box diagram inside its parent Column.
            InspectorDemoCard(title = "Inspect me")
        }
    }
}

@Composable
fun HomeSummaryCard() {
    Card {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Summary", style = MaterialTheme.typography.titleLarge)
            Text("Tap me with the commenter to test capture.")
        }
    }
}

@Composable
fun ButtonRow() {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = {}) { Text("Cancel") }
        ElevatedButton(onClick = {}, modifier = Modifier.testTag("save")) { Text("Save") }
    }
}

@Composable
fun ChipRow() {
    var selected by remember { mutableStateOf(false) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AssistChip(
            onClick = {},
            label = { Text("Assist") },
            leadingIcon = { Icon(Icons.Filled.Star, contentDescription = null) },
        )
        FilterChip(
            selected = selected,
            onClick = { selected = !selected },
            label = { Text("Filter") },
        )
    }
}

@Composable
fun InspectorDemoCard(
    title: String,
    subtitle: String = "default subtitle",
    highlighted: Boolean = false,
) {
    val container = if (highlighted) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(96.dp)
            .background(container, MaterialTheme.shapes.medium)
            .padding(16.dp)
            .testTag("inspector_demo_card"),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(subtitle, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun ProfileListItem() {
    ListItem(
        headlineContent = { Text("Profile") },
        supportingContent = { Text("Tap a list item to comment on it") },
        leadingContent = { Icon(Icons.Filled.Favorite, contentDescription = null) },
        modifier = Modifier.testTag("profile_item"),
    )
}
