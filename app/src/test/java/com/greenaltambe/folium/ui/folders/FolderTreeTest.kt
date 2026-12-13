package com.greenaltambe.folium.ui.folders

import org.junit.Assert.assertEquals
import org.junit.Test

class FolderTreeTest {
    @Test
    fun readsSubfoldersFromDocumentIds() {
        assertEquals(emptyList<String>(), subfolders("primary:Books", "primary:Books/a.epub"))
        assertEquals(listOf("A", "B"), subfolders("primary:Books", "primary:Books/A/B/a.epub"))
        assertEquals(listOf("Books"), subfolders("primary:", "primary:Books/a.epub"))
        assertEquals(emptyList<String>(), subfolders("tree-1", "doc-99"))
    }
}
