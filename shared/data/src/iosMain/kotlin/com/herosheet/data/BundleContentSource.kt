package com.herosheet.data

import com.herosheet.data.content.ContentSource
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSBundle
import platform.Foundation.NSFileManager
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.stringWithContentsOfFile

/** Packs live in the app bundle under `content/<pack-id>/` (a folder reference in the Xcode project). */
@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
class BundleContentSource : ContentSource {
    private val root: String = NSBundle.mainBundle.resourcePath.orEmpty() + "/content"

    override suspend fun packIds(): List<String> =
        (NSFileManager.defaultManager.contentsOfDirectoryAtPath(root, null) as? List<*>)
            .orEmpty()
            .filterIsInstance<String>()
            .filter { NSFileManager.defaultManager.fileExistsAtPath("$root/$it/pack.json") }
            .sorted()

    override suspend fun read(
        packId: String,
        path: String,
    ): String =
        NSString.stringWithContentsOfFile("$root/$packId/$path", NSUTF8StringEncoding, null)
            ?: error("Missing bundled content: $packId/$path")
}
