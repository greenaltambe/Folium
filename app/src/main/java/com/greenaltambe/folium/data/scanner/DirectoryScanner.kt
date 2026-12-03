package com.greenaltambe.folium.data.scanner

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile

class DirectoryScanner(private val context: Context) {
    fun scanDirectory(treeUri: Uri) : List<String> {
        val root = DocumentFile.fromTreeUri(context, treeUri)

        val files = mutableListOf<String>()
        root?.let {
            files.addAll(scanDirectory(root))
        }

        return files
    }

    fun scanDirectory(directory: DocumentFile) : List<String> {
        val files = directory.listFiles()
        val foundBooks = mutableListOf<String>()
        for (file in files) {
            if (file.isDirectory) {
                scanDirectory(file)
            } else {
                if (file.name?.endsWith(".epub") == true) {
                    foundBooks.add(file.uri.toString())
                }
            }
        }

        return foundBooks
    }
}