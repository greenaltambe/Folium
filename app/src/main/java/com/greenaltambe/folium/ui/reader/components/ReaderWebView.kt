package com.greenaltambe.folium.ui.reader.components

import android.content.Context
import android.graphics.Rect
import android.view.ActionMode
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.webkit.WebView

private const val ID_HIGHLIGHT = 0x46_01
private const val ID_WEB_SEARCH = 0x46_02

/**
 * A WebView that adds Highlight and Web search to the menu shown for selected text, next to the
 * system's own Copy, Share and so on.
 */
internal class ReaderWebView(context: Context) : WebView(context) {
    var onHighlight: () -> Unit = {}
    var onWebSearch: () -> Unit = {}
    var onSelectionStarted: () -> Unit = {}

    /** True while text is selected. */
    var isSelecting = false
        private set

    override fun startActionMode(callback: ActionMode.Callback, type: Int): ActionMode? =
        super.startActionMode(SelectionMenu(callback), type)

    // wraps the WebView's own menu, passing everything on to it
    private inner class SelectionMenu(
        private val original: ActionMode.Callback,
    ) : ActionMode.Callback2() {
        override fun onCreateActionMode(mode: ActionMode, menu: Menu): Boolean {
            isSelecting = true
            onSelectionStarted()
            return original.onCreateActionMode(mode, menu)
        }

        override fun onPrepareActionMode(mode: ActionMode, menu: Menu): Boolean {
            val changed = original.onPrepareActionMode(mode, menu)
            if (menu.findItem(ID_HIGHLIGHT) != null) return changed
            // order 0 puts them first
            menu.add(Menu.NONE, ID_HIGHLIGHT, 0, "Highlight")
            menu.add(Menu.NONE, ID_WEB_SEARCH, 0, "Web search")
            return true
        }

        override fun onActionItemClicked(mode: ActionMode, item: MenuItem): Boolean {
            val action = when (item.itemId) {
                ID_HIGHLIGHT -> onHighlight
                ID_WEB_SEARCH -> onWebSearch
                else -> return original.onActionItemClicked(mode, item)
            }
            action() // reads the selection first; finishing the mode would drop it
            postDelayed({ mode.finish() }, 100)
            return true
        }

        override fun onDestroyActionMode(mode: ActionMode) {
            isSelecting = false
            original.onDestroyActionMode(mode)
        }

        // where the floating menu goes
        override fun onGetContentRect(mode: ActionMode, view: View, outRect: Rect) {
            if (original is ActionMode.Callback2) original.onGetContentRect(mode, view, outRect)
            else super.onGetContentRect(mode, view, outRect)
        }
    }
}
