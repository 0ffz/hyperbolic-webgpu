package me.dvyy.hyperbolic.ui.construction

import io.github.vinceglb.filekit.FileKit
import io.github.vinceglb.filekit.download

// Browsers can't open a save dialog for arbitrary paths, so download the file instead
actual suspend fun saveTextFile(suggestedName: String, extension: String, text: String) {
    FileKit.download(text.encodeToByteArray(), "$suggestedName.$extension")
}
