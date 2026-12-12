package com.greenaltambe.folium.ui.reader.components

import android.content.Context
import android.graphics.Rect
import android.view.ActionMode
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.webkit.WebView
import org.json.JSONArray

/**
 * A WebView without the system's menu for selected text: the menu is left empty, and where the
 * selection is gets reported so the app can show a bar of its own there.
 */
internal class ReaderWebView(context: Context) : WebView(context) {
    var onHighlight: () -> Unit = {}
    var onWebSearch: () -> Unit = {}
    var onDefine: () -> Unit = {}
    var onSelectionStarted: () -> Unit = {}

    /** Where the selected text is, in this view's pixels; null when nothing is selected. */
    var onSelectionBounds: (Rect?) -> Unit = {}

    private var selectionMode: ActionMode? = null

    /** True while text is selected. */
    var isSelecting = false
        private set

    override fun startActionMode(callback: ActionMode.Callback, type: Int): ActionMode? =
        super.startActionMode(SelectionMenu(callback), type)

    fun withSelectedText(use: (String) -> Unit) {
        evaluateJavascript("window.getSelection().toString()") { result ->
            // the result is a json string
            val selected = runCatching { JSONArray("[$result]").getString(0) }.getOrDefault("")
            if (selected.isNotBlank()) use(selected.trim())
        }
    }

    /** Drops the selection, after anything still reading it has had the chance. */
    fun finishSelection() {
        postDelayed({ selectionMode?.finish() }, 100)
    }

    // the WebView's own callback still runs, but whatever it puts in the menu is taken out
    private inner class SelectionMenu(
        private val original: ActionMode.Callback,
    ) : ActionMode.Callback2() {
        override fun onCreateActionMode(mode: ActionMode, menu: Menu): Boolean {
            isSelecting = true
            selectionMode = mode
            onSelectionStarted()
            val created = original.onCreateActionMode(mode, menu)
            menu.clear()
            return created
        }

        override fun onPrepareActionMode(mode: ActionMode, menu: Menu): Boolean {
            original.onPrepareActionMode(mode, menu)
            menu.clear()
            return true
        }

        override fun onActionItemClicked(mode: ActionMode, item: MenuItem): Boolean =
            original.onActionItemClicked(mode, item)

        override fun onDestroyActionMode(mode: ActionMode) {
            isSelecting = false
            selectionMode = null
            onSelectionBounds(null)
            original.onDestroyActionMode(mode)
        }

        // asked again whenever the selection moves
        override fun onGetContentRect(mode: ActionMode, view: View, outRect: Rect) {
            if (original is ActionMode.Callback2) original.onGetContentRect(mode, view, outRect)
            else super.onGetContentRect(mode, view, outRect)
            onSelectionBounds(Rect(outRect))
        }
    }
}
