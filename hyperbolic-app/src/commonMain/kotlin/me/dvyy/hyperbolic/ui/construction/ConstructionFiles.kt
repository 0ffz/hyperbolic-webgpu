package me.dvyy.hyperbolic.ui.construction

import io.github.vinceglb.filekit.FileKit
import io.github.vinceglb.filekit.dialogs.FileKitType
import io.github.vinceglb.filekit.dialogs.openFilePicker
import io.github.vinceglb.filekit.readString
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.dvyy.hyperbolic.model.construction.Construction

const val CONSTRUCTION_EXTENSION = "txt"

/** Asks the user where to save [text], a native save dialog on desktop and a download in the browser. */
expect suspend fun saveTextFile(suggestedName: String, extension: String, text: String)

/** Saves every cell's text, one per line. */
fun Construction.saveToFile(scope: CoroutineScope) {
    val text = state.cells.joinToString("\n") { it.text }
    scope.launch {
        // Off the frame dispatcher so the app keeps rendering while the dialog is open
        withContext(Dispatchers.Default) { saveTextFile("construction", CONSTRUCTION_EXTENSION, text) }
    }
}

/** Replaces all cells with the lines of a file the user picks, as one undo step. */
fun Construction.loadFromFile(scope: CoroutineScope) = scope.launch {
    val text = withContext(Dispatchers.Default) {
        FileKit.openFilePicker(type = FileKitType.File(CONSTRUCTION_EXTENSION))?.readString()
    } ?: return@launch
    // Resumes on the scope's (frame) dispatcher, so state isn't modified mid-frame
    commit()
    update { replaceCells(text.lines().filter { it.isNotBlank() }) }
    deselectAll()
    commit()
}
