package me.dvyy.hyperbolic.ui.construction

import io.github.vinceglb.filekit.FileKit
import io.github.vinceglb.filekit.dialogs.openFileSaver
import io.github.vinceglb.filekit.writeString

actual suspend fun saveTextFile(suggestedName: String, extension: String, text: String) {
    val file = FileKit.openFileSaver(suggestedName, defaultExtension = extension) ?: return
    file.writeString(text)
}
