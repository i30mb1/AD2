@file:OptIn(ExperimentalForeignApi::class)

package n7.ad2.companion.server

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.Foundation.NSBundle
import platform.Foundation.NSData
import platform.Foundation.dataWithContentsOfFile
import platform.posix.memcpy

/** Xcode puts the files of resources/companion into the folder "companion" of the app. */
internal actual fun readFile(name: String): ByteArray {
    val data = checkNotNull(NSData.dataWithContentsOfFile("${NSBundle.mainBundle.resourcePath}/companion/$name")) { "no file $name" }
    val bytes = ByteArray(data.length.toInt())
    if (bytes.isNotEmpty()) bytes.usePinned { memcpy(it.addressOf(0), data.bytes, data.length) }
    return bytes
}
