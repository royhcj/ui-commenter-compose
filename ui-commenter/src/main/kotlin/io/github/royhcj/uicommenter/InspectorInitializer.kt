package io.github.royhcj.uicommenter

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import androidx.compose.ui.platform.isDebugInspectorInfoEnabled

/**
 * Zero-config startup hook (LeakCanary pattern). Registered in this library's
 * manifest and auto-merged into the host's **debug** APK, it runs at process
 * start — before any activity's `setContent`. That ordering is required: Compose
 * decides whether to collect composition source information when the
 * `AndroidComposeView` composition is created, so the flag must already be on
 * (see the capture-mechanism notes). The release no-op artifact ships no manifest
 * entry, so release processes are untouched.
 */
internal class InspectorInitializer : ContentProvider() {

    override fun onCreate(): Boolean {
        isDebugInspectorInfoEnabled = true
        return true
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? = null

    override fun getType(uri: Uri): String? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = 0
}
