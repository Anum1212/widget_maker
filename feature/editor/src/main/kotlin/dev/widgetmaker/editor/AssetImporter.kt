package dev.widgetmaker.editor

import android.net.Uri
import dev.widgetmaker.model.Asset

data class ImportedImage(val asset: Asset, val width: Int, val height: Int)

/** Copies user files into the project's asset folder. The app module provides it. */
interface AssetImporter {
    suspend fun importImage(uri: Uri): ImportedImage?
    /** Returns null if the file isn't a readable .ttf/.otf. */
    suspend fun importFont(uri: Uri): Asset?
}
