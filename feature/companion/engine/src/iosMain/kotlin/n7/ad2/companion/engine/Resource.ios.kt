@file:OptIn(ExperimentalForeignApi::class)

package n7.ad2.companion.engine

import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSBundle
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.stringWithContentsOfFile

/** Xcode puts the files of resources/companion into the folder "companion" of the app. */
internal actual fun readResource(name: String): String {
    val path = checkNotNull(NSBundle.mainBundle.pathForResource(name, "json", "companion")) { "no file $name.json" }
    return checkNotNull(NSString.stringWithContentsOfFile(path, NSUTF8StringEncoding, null)) { "can not read $name.json" }
}
