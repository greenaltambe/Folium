package com.greenaltambe.folium.ui.library

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.greenaltambe.folium.ui.library.components.LibraryTopBar
import com.greenaltambe.folium.ui.library.components.LibraryList
import com.greenaltambe.folium.ui.library.components.LibraryShelf
import com.greenaltambe.folium.ui.library.components.LocalBookOpening

@Composable
fun LibraryScreen(
    onBookClick: (String) -> Unit,
    onSettingsButtonClicked: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LibraryViewModel = viewModel(factory = LibraryViewModel.Factory)
) {
    val uiState = viewModel.uiState

    val opening = LocalBookOpening.current

    Scaffold(
        modifier = modifier, topBar = {
            LibraryTopBar(
                asList = viewModel.asList,
                onShowAsList = viewModel::showAsList,
                onClickHamburgerMenu = onSettingsButtonClicked
            )
        }) { paddingValues ->
        Box(
            modifier = modifier.padding(paddingValues)
        ) {
            when (uiState) {
                is LibraryUiState.Loading -> CircularProgressIndicator()
                is LibraryUiState.Error -> Text(
                    text = "Error, Failed to fetch library"
                )

                is LibraryUiState.Success -> when (viewModel.asList) {
                    true -> LibraryList(
                        items = uiState.library,
                        onBookClick = {
                            opening.forget()
                            onBookClick(it)
                        },
                    )
                    false -> LibraryShelf(items = uiState.library, onTake = opening::take)
                    null -> Unit // a frame or two, while the choice is read
                }
            }
        }
    }
}

/**
 * The below code is for testing, learning only
 */

//@Composable
//fun EpubManualOpenScreen() {
//    val context = LocalContext.current
//    val scope = rememberCoroutineScope()
//
//    var lines by remember { mutableStateOf(listOf("String")) }
//    var message by remember { mutableStateOf("") }
//
//    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
//        if (uri != null) scope.launch {
//            message = try {
//                "Saved ${importBook(context, uri.toString()).name}"
//            } catch (e: CancellationException) {
//                throw e                      // never swallow cancellation
//            } catch (e: IOException) {
//                "Could not import: ${e.message}"
//            } catch (e: SecurityException) {
//                "No permission to read that file"
//            }
//
//            lines = withContext(Dispatchers.IO) {
//                runCatching {
//                    listEntries(context.contentResolver, uri.toString())
//                }.getOrElse {
//                    listOf("Error: ${it.message}")
//                }
//            }
//        }
//    }
//
//    Column() {
//        Text(message)
//        Button(onClick = {
//            picker.launch(
//                arrayOf("application/epub+zip")
//            )
//
//        }) {
//            Text("Choose epub")
//        }
//
//        LazyColumn() {
//            items(lines) {
//                Text(it)
//            }
//        }
//    }
//}
//
//// This function takes input uri as a string, returns the list of all available files in the epub archive
//fun listEntries(contentResolver: ContentResolver, uri: String): List<String> {
//    val file = contentResolver.openInputStream(uri.toUri())
//        ?: error("Cannot open file") // the files provided by android are in form of uri
//    // content resolver allows opening the file as a input stream
//
//    // zip input stream takes input of a input stream
//    return ZipInputStream(file.buffered()).use { it ->
//        generateSequence { // generate sequence calls next entry until it returns null (better than using while loop)
//            it.nextEntry
//        }.map {
//            it.name
//        }.toList() // return as list
//    }
//}
//
//data class DocumentInfo(
//    val name: String?, val size: Long?
//)
//
//// document name, and size
//fun documentInfo(contentResolver: ContentResolver, uri: String): DocumentInfo {
//    val columns = arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)
//
//    contentResolver.query(uri.toUri(), columns, null, null, null)?.use { cursor ->
//        if (cursor.moveToFirst()) {
//            val name = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
//            val size = cursor.getColumnIndex(OpenableColumns.SIZE)
//
//            return DocumentInfo(
//                if (name >= 0 && !cursor.isNull(name)) cursor.getString(name) else null,
//                if (size >= 0 && !cursor.isNull(size)) cursor.getLong(size) else null
//            )
//        }
//    }
//
//    return DocumentInfo(null, null)
//}
//
//suspend fun importBook(context: Context, uri: String) : File = withContext(Dispatchers.IO) {
//    val folder =
//        File(context.filesDir, "books")// the folder in apps possession for storing imported books
//    if (!folder.isDirectory && !folder.mkdirs()) throw IOException("Failed to create folder")
//
//    val target = File(folder, "${UUID.randomUUID()}}.epub")
//
//    try {
//        val input = context.contentResolver.openInputStream(uri.toUri())
//            ?: throw IOException("Cannot open file")
//        input.use { inputStream ->
//            target.outputStream().use { outputStream ->
//                inputStream.copyTo(outputStream)
//            }
//        }
//    } catch (e: Throwable) {
//        target.delete() // delete if failed
//        throw e
//    }
//    target
//}