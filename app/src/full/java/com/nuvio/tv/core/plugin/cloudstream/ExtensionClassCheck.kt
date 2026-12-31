package com.nuvio.tv.core.plugin.cloudstream

import java.io.InputStream

// Advisory only. An optional API may never run, or the plugin may bundle a replacement.
// Scan bounded blocks for DEX descriptors without initializing or executing extension code.
private val cloudDescriptor = Regex("Lcom/lagradost/cloudstream3/[A-Za-z0-9_$/]{1,200};")

internal fun missingExtensionClass(input: InputStream, loader: ClassLoader): String? {
    val buffer = ByteArray(32 * 1024)
    val seen = hashSetOf<String>()
    var remaining = 16 * 1024 * 1024
    var tail = ""
    while (remaining > 0 && seen.size < 512) {
        val count = input.read(buffer, 0, minOf(buffer.size, remaining))
        if (count <= 0) break
        remaining -= count
        val text = tail + String(buffer, 0, count, Charsets.ISO_8859_1)
        for (match in cloudDescriptor.findAll(text)) {
            val name = match.value.drop(1).dropLast(1).replace('/', '.')
            if (!seen.add(name)) continue
            try {
                Class.forName(name, false, loader)
            } catch (_: ClassNotFoundException) {
                return name.substringAfterLast('.')
            } catch (_: LinkageError) {
                return name.substringAfterLast('.')
            }
        }
        tail = text.takeLast(240)
    }
    return null
}
